package com.voxelstrike.entity;

import com.voxelstrike.ModRegistry;
import com.voxelstrike.VSConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/** БПЛА, крылатые и баллистические ракеты, боевые блоки и ракеты РСЗО — одна сущность, разные профили полёта. */
public class MissileEntity extends Entity {
    public static final TicketType<Integer> TICKET = TicketType.create("voxelstrike_missile", Integer::compare, 30);

    public final MissileType type;
    private Vec3 target;
    private Vec3 vel = Vec3.ZERO;
    private Vec3 pathStart = Vec3.ZERO;
    private Vec3 pathEnd = Vec3.ZERO;
    private double pathApex;
    private int pathTicks = 1, pathAge;
    private boolean done, released;
    private float health;
    private UUID owner;

    public MissileEntity(EntityType<?> et, Level level, MissileType type) {
        super(et, level);
        this.type = type;
        this.health = type.hp;
    }

    public void setOwner(UUID owner) { this.owner = owner; }

    // ---------------------------------------------------------------- запуск

    public void launchTo(Vec3 tgt) {
        Vec3 p = position();
        double max = VSConfig.MAX_RANGE.get();
        Vec3 flat = new Vec3(tgt.x - p.x, 0, tgt.z - p.z);
        if (flat.length() > max) {
            flat = flat.normalize().scale(max);
            tgt = new Vec3(p.x + flat.x, tgt.y, p.z + flat.z);
        }
        this.target = tgt;
        Vec3 d = tgt.subtract(p);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        if (type.kind == MissileType.Kind.BALLISTIC) {
            startPath(p, tgt, -1);
            setRot(yaw, -85F);
        } else {
            setRot(yaw, -15F);
        }
        this.yRotO = getYRot();
        this.xRotO = getXRot();
    }

    public void launchRocket(Vec3 velocity) {
        this.vel = velocity;
        faceAlong(velocity);
        this.yRotO = getYRot();
        this.xRotO = getXRot();
    }

    public void startPath(Vec3 s, Vec3 e, double apexOverride) {
        pathStart = s;
        pathEnd = e;
        double dx = e.x - s.x, dz = e.z - s.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double apex = apexOverride >= 0 ? apexOverride : Mth.clamp(type.apex * d, 40.0, 260.0);
        double ceiling = level().getMaxBuildHeight() - 8 - Math.max(s.y, e.y);
        pathApex = Math.min(apex, Math.max(0, ceiling));
        double len = Math.sqrt(d * d + Math.pow(Math.abs(e.y - s.y) + 2 * pathApex, 2)) * 1.1;
        pathTicks = Math.max(20, (int) (len / type.speed));
        pathAge = 0;
        target = e;
    }

    private Vec3 pathPos(double u) {
        double f = 0.55 * u * u * (3 - 2 * u) + 0.45 * u;
        double x = Mth.lerp(f, pathStart.x, pathEnd.x);
        double z = Mth.lerp(f, pathStart.z, pathEnd.z);
        double y = Mth.lerp(f, pathStart.y, pathEnd.y) + 4 * pathApex * u * (1 - u);
        return new Vec3(x, y, z);
    }

    private void faceAlong(Vec3 d) {
        if (d.lengthSqr() < 1.0E-6) return;
        setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
        setXRot((float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    // ---------------------------------------------------------------- тик

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        if (done) return;
        serverTick();
    }

    private void serverTick() {
        ServerLevel sl = (ServerLevel) level();
        if (tickCount % 8 == 1) {
            sl.getChunkSource().addRegionTicket(TICKET, chunkPosition(), 3, getId());
        }
        if (tickCount > type.maxLife()) {
            detonate(position(), 1F);
            return;
        }
        Vec3 from = position();
        Vec3 to;
        switch (type.kind) {
            case DRONE, CRUISE -> to = target == null ? null : guideCruise(from);
            case BALLISTIC, WARHEAD -> to = guideBallistic();
            default -> to = guideRocket(from);
        }
        if (to == null || done) return;

        int grace = type.kind == MissileType.Kind.BALLISTIC ? 14 : 8;
        if (tickCount > grace) {
            BlockHitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                detonate(hit.getLocation(), 1F);
                return;
            }
        }
        faceAlong(to.subtract(from));
        setPos(to);

        if (tickCount > 8 && hitsSomething()) {
            detonate(to, 1F);
            return;
        }
        if (tickCount % 10 == 0) playEngineSound();
    }

    private boolean hitsSomething() {
        AABB box = getBoundingBox().inflate(0.4);
        boolean living = !level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator() && (tickCount > 40 || owner == null || !e.getUUID().equals(owner))).isEmpty();
        if (living) return true;
        return !level().getEntitiesOfClass(VehicleEntity.class, box, v -> tickCount > 12).isEmpty();
    }

    private void playEngineSound() {
        switch (type.kind) {
            case DRONE -> level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.NEUTRAL, 3.0F, 0.5F);
            case CRUISE -> level().playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.NEUTRAL, 4.0F, 0.5F);
            case BALLISTIC, WARHEAD -> level().playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 6.0F, 0.5F);
            default -> { }
        }
    }

    // ---------------------------------------------------------------- наведение

    private Vec3 guideCruise(Vec3 p) {
        double speed = type.speed;
        Vec3 aim = target.subtract(p);
        if (tickCount > 10 && aim.length() <= speed + 0.6) {
            detonate(p.add(aim), 1F);
            return null;
        }
        Vec3 flat = new Vec3(aim.x, 0, aim.z);
        double dist = flat.length();
        double diveDist = Math.max(30.0, type.alt * 2.2);
        if (dist <= diveDist) {
            return p.add(aim.normalize().scale(Math.min(speed, aim.length())));
        }
        Vec3 dir = flat.scale(1.0 / dist);
        double ground = terrain(p, dir);
        double desired = Math.min(ground + type.alt, level().getMaxBuildHeight() - 3);
        double vy = Mth.clamp((desired - p.y) * 0.2, -speed * 0.35, speed * 0.55);
        double h = Math.sqrt(Math.max(0, speed * speed - vy * vy));
        return p.add(dir.x * h, vy, dir.z * h);
    }

    private double terrain(Vec3 p, Vec3 dir) {
        double max = Double.NEGATIVE_INFINITY;
        double step = 4 + type.speed * 3;
        for (int k = 0; k <= 5; k++) {
            int bx = Mth.floor(p.x + dir.x * step * k);
            int bz = Mth.floor(p.z + dir.z * step * k);
            if (!level().hasChunk(bx >> 4, bz >> 4)) continue;
            max = Math.max(max, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz));
        }
        return max == Double.NEGATIVE_INFINITY ? p.y - type.alt : max;
    }

    private Vec3 guideBallistic() {
        pathAge++;
        double u = Math.min(1.0, pathAge / (double) pathTicks);
        Vec3 to = pathPos(u);
        if (type.warheads > 0 && !released && u >= 0.78) {
            release(to);
            return null;
        }
        if (u >= 1.0) {
            detonate(to, 1F);
            return null;
        }
        return to;
    }

    private Vec3 guideRocket(Vec3 p) {
        vel = vel.scale(0.998).add(0, -0.045, 0);
        return p.add(vel);
    }

    // ---------------------------------------------------------------- боевая часть

    private void release(Vec3 at) {
        if (released) return;
        released = true;
        done = true;
        ServerLevel sl = (ServerLevel) level();
        MissileType wt = MissileType.WARHEAD;
        Vec3 c = target != null ? target : at;
        for (int i = 0; i < type.warheads; i++) {
            MissileEntity w = new MissileEntity(ModRegistry.MISSILES.get(wt).get(), level(), wt);
            w.setPos(at.x + (random.nextDouble() - 0.5) * 2.0, at.y + (random.nextDouble() - 0.5) * 2.0, at.z + (random.nextDouble() - 0.5) * 2.0);
            double ang = Math.PI * 2 * i / type.warheads + random.nextDouble() * 0.4;
            double rad = 6 + random.nextDouble() * 22;
            double ex = c.x + Math.cos(ang) * rad;
            double ez = c.z + Math.sin(ang) * rad;
            double ey = level().hasChunk(Mth.floor(ex) >> 4, Mth.floor(ez) >> 4)
                    ? level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(ex), Mth.floor(ez)) : c.y;
            w.owner = owner;
            w.startPath(w.position(), new Vec3(ex, ey, ez), 0);
            level().addFreshEntity(w);
        }
        sl.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 80, 2.5, 2.5, 2.5, 0.25);
        level().playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 8.0F, 0.5F);
        discard();
    }

    private void detonate(Vec3 at, float scale) {
        if (done) return;
        if (type.warheads > 0 && !released && scale >= 1F) {
            release(at);
            return;
        }
        done = true;
        float p = type.power * scale * VSConfig.POWER_MULT.get().floatValue();
        Level.ExplosionInteraction mode = VSConfig.BLOCK_DAMAGE.get()
                ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
        if (p > 0.1F) {
            level().explode(this, at.x, at.y, at.z, p, type.fire, mode);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || done || type.hp <= 0) return false;
        if (src.is(DamageTypeTags.IS_EXPLOSION)) return false;
        health -= amount;
        if (health <= 0) detonate(position(), 0.4F);   // сбит: падает и взрывается слабее
        return true;
    }

    // ---------------------------------------------------------------- клиент

    private void clientTick() {
        Vec3 cur = position();
        Vec3 prev = new Vec3(xo, yo, zo);
        double dist = prev.distanceTo(cur);
        if (dist > 64 || dist < 0.01) return;
        Vec3 dir = Vec3.directionFromRotation(getXRot(), getYRot());
        int n = (int) Math.min(10, Math.max(1, dist / 1.6));
        for (int i = 0; i < n; i++) {
            Vec3 p = prev.lerp(cur, (i + 0.5) / n).add(0, getBbHeight() / 2, 0).subtract(dir.scale(type.length * 0.5));
            switch (type.kind) {
                case DRONE -> {
                    if (type.speed > 1.5) level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
                    if (i == 0) level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0, 0.01, 0);
                }
                case CRUISE -> {
                    level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
                    level().addParticle(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 0, 0.01, 0);
                }
                case BALLISTIC -> {
                    level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
                    level().addParticle(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 0, 0.02, 0);
                    level().addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, 0.01, 0);
                }
                case WARHEAD -> {
                    level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
                    level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0, 0.01, 0);
                }
                case ROCKET -> {
                    level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
                    if (i % 2 == 0) level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0, 0.01, 0);
                }
            }
        }
    }

    // ---------------------------------------------------------------- прочее

    @Override public boolean isPickable() { return type.hp > 0 && !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(type.length); }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        double r = 96 + type.length * 24;
        return distSq < r * r;
    }

    @Override protected void defineSynchedData() { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
