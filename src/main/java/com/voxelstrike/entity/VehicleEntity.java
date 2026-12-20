package com.voxelstrike.entity;

import com.voxelstrike.ModRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/** РСЗО «Град» и мобильная огневая группа на пикапе. Руль — WASD, огонь — клавиша R у стрелка. */
public class VehicleEntity extends Entity {
    public final VehicleType vt;
    private float hp;
    private double speed;
    public float turretYaw, turretYawO, turretPitch, turretPitchO;

    private boolean firing;
    private int cooldown, salvoLeft, reload, salvoIdx;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot, lerpXRot;

    public VehicleEntity(EntityType<?> et, Level level, VehicleType vt) {
        super(et, level);
        this.vt = vt;
        this.hp = vt.hp;
        this.blocksBuilding = true;
    }

    // ---------------------------------------------------------------- тик и езда

    @Override
    public void tick() {
        super.tick();
        tickLerp();

        turretYawO = turretYaw;
        turretPitchO = turretPitch;
        Entity g = getGunner();
        if (g != null) {
            turretYaw = Mth.wrapDegrees(g.getYRot() - getYRot());
            turretPitch = Mth.clamp(-g.getXRot(), vt.minElev, vt.maxElev);
        }

        if (isControlledByLocalInstance()) {
            drive();
            move(MoverType.SELF, getDeltaMovement());
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        if (!level().isClientSide) serverTick();
    }

    private void drive() {
        LivingEntity d = getControllingPassenger();
        float fwd = d != null ? d.zza : 0F;
        float str = d != null ? d.xxa : 0F;
        double max = vt.maxSpeed;

        if (fwd > 0) speed += vt.accel * fwd;
        else if (fwd < 0) speed += vt.accel * 1.4 * fwd;
        else speed *= 0.94;
        speed = Mth.clamp(speed, -max * 0.4, max);
        if (onGround()) speed *= 0.985;
        if (Math.abs(speed) < 0.003) speed = 0;

        float steer = str * vt.turn * (float) Math.min(1.0, Math.abs(speed) / (max * 0.35)) * (speed >= 0 ? 1F : -1F);
        setYRot(getYRot() - steer);

        double yr = Math.toRadians(getYRot());
        double dy = getDeltaMovement().y;
        if (isInWater()) {
            dy = 0.05;
            speed *= 0.92;
        } else {
            dy = onGround() ? -0.08 : Math.max(dy - 0.08, -1.5);
        }
        if (horizontalCollision) speed *= 0.6;
        setDeltaMovement(-Math.sin(yr) * speed, dy, Math.cos(yr) * speed);
    }

    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            double nx = getX() + (lerpX - getX()) / lerpSteps;
            double ny = getY() + (lerpY - getY()) / lerpSteps;
            double nz = getZ() + (lerpZ - getZ()) / lerpSteps;
            double dyaw = Mth.wrapDegrees(lerpYRot - getYRot());
            setYRot(getYRot() + (float) dyaw / lerpSteps);
            setXRot(getXRot() + (float) (lerpXRot - getXRot()) / lerpSteps);
            lerpSteps--;
            setPos(nx, ny, nz);
            setRot(getYRot(), getXRot());
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x; lerpY = y; lerpZ = z; lerpYRot = yRot; lerpXRot = xRot;
        lerpSteps = 10;
    }

    @Override public float maxUpStep() { return 1.1F; }

    // ---------------------------------------------------------------- оружие

    public void setFiring(ServerPlayer p, boolean down) {
        if (down) {
            if (p == getGunner()) firing = true;
        } else {
            firing = false;
        }
    }

    public Entity getGunner() {
        List<Entity> ps = getPassengers();
        if (ps.isEmpty()) return null;
        return ps.size() > vt.gunnerSeat ? ps.get(vt.gunnerSeat) : ps.get(0);
    }

    private void serverTick() {
        if (reload > 0) reload--;
        if (cooldown > 0) cooldown--;
        Entity g = getGunner();
        if (firing && !(g instanceof ServerPlayer)) firing = false;

        if (vt == VehicleType.MOG) {
            if (firing && g != null && cooldown <= 0) {
                fireGun(g);
                cooldown = 2;
            }
        } else {
            if (firing && g != null && salvoLeft == 0 && reload == 0) {
                salvoLeft = 20;
                firing = false;
            }
            if (salvoLeft > 0 && g != null && tickCount % 2 == 0) {
                fireRocket(g);
                if (--salvoLeft == 0) reload = 400;
            }
            if (g instanceof ServerPlayer sp && tickCount % 10 == 0) {
                sp.displayClientMessage(reload > 0
                        ? Component.translatable("msg.voxelstrike.reload", (reload + 19) / 20)
                        : Component.translatable("msg.voxelstrike.ready"), true);
            }
        }
    }

    private Vec3 aimDir() {
        return Vec3.directionFromRotation(-turretPitch, getYRot() + turretYaw);
    }

    private Vec3 modelToWorld(Vec3 m) {
        Vec3 l = m.scale(vt.scale / 16.0).yRot((float) Math.toRadians(-getYRot()));
        return position().add(l);
    }

    private Vec3 turretPoint(Vec3 p) {
        Vec3 bp = vt.barrelPivot, tp = vt.turretPivot;
        Vec3 v = p.subtract(bp).xRot((float) Math.toRadians(turretPitch)).add(bp);
        v = v.subtract(tp).yRot((float) Math.toRadians(-turretYaw)).add(tp);
        return modelToWorld(v);
    }

    private void fireGun(Entity gunner) {
        ServerLevel sl = (ServerLevel) level();
        Vec3 muzzle = turretPoint(new Vec3(0, 24.5, 17));
        Vec3 dir = aimDir().add((random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02).normalize();
        Vec3 end = muzzle.add(dir.scale(100));
        BlockHitResult bh = level().clip(new ClipContext(muzzle, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 stop = bh.getType() == HitResult.Type.MISS ? end : bh.getLocation();
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(level(), this, muzzle, stop,
                new AABB(muzzle, stop).inflate(1.0),
                e -> e.isPickable() && !e.isSpectator() && !hasPassenger(e) && !(e instanceof VehicleEntity));
        if (eh != null) {
            stop = eh.getLocation();
            DamageSource src = gunner instanceof Player p ? damageSources().playerAttack(p) : damageSources().generic();
            eh.getEntity().hurt(src, 6F);
        }
        double dist = muzzle.distanceTo(stop);
        int n = (int) Math.min(24, dist / 3);
        for (int i = 1; i <= n; i++) {
            Vec3 p = muzzle.add(dir.scale(dist * i / (n + 1)));
            sl.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        level().playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.2F, 1.7F);
    }

    private void fireRocket(Entity gunner) {
        int order = (salvoIdx++ * 7) % 40;
        int col = order % 8, row = order / 8;
        Vec3 muzzle = turretPoint(new Vec3((col - 3.5) * 2.75, 29.2 + row * 2.6, 8.5));
        Vec3 dir = aimDir().add((random.nextDouble() - 0.5) * 0.04, (random.nextDouble() - 0.5) * 0.04, (random.nextDouble() - 0.5) * 0.04).normalize();
        MissileType rt = MissileType.GRAD_ROCKET;
        MissileEntity r = new MissileEntity(ModRegistry.MISSILES.get(rt).get(), level(), rt);
        r.setPos(muzzle.x, muzzle.y - r.getBbHeight() / 2, muzzle.z);
        r.setOwner(gunner.getUUID());
        r.launchRocket(dir.scale(rt.speed));
        level().addFreshEntity(r);
        ((ServerLevel) level()).sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.1, 0.1, 0.1, 0.02);
        level().playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0F, 0.7F);
    }

    // ---------------------------------------------------------------- пассажиры

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction cb) {
        if (!hasPassenger(passenger)) return;
        int i = Math.min(getPassengers().indexOf(passenger), vt.seats.length - 1);
        Vec3 s = vt.seats[Math.max(0, i)];
        Vec3 off = s.yRot((float) Math.toRadians(-getYRot()));
        cb.accept(passenger, getX() + off.x, getY() + s.y, getZ() + off.z);
    }

    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < vt.seats.length; }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity le ? le : null;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity p) {
        for (double ox : new double[]{1.9, -1.9}) {
            Vec3 o = new Vec3(ox, 0, 0).yRot((float) Math.toRadians(-getYRot()));
            Vec3 pos = position().add(o);
            AABB box = p.getBoundingBox().move(pos.x - p.getX(), pos.y - p.getY(), pos.z - p.getZ());
            if (level().noCollision(p, box)) return pos;
        }
        return super.getDismountLocationForPassenger(p);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) {
            if (!level().isClientSide && getPassengers().isEmpty()) {
                spawnAtLocation(ModRegistry.VEHICLE_ITEMS.get(vt).get());
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!level().isClientSide) {
            if (player.startRiding(this)) {
                player.displayClientMessage(Component.translatable("msg.voxelstrike.hint"), true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- урон

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(src)) return false;
        if (src.getEntity() != null && hasPassenger(src.getEntity())) return false;
        if (src.getEntity() instanceof Player p && p.getAbilities().instabuild) {
            discard();
            return true;
        }
        if (src.is(DamageTypeTags.IS_EXPLOSION)) amount *= 0.6F;
        hp -= amount;
        if (hp <= 0) {
            level().explode(this, getX(), getY() + 0.5, getZ(), 3.0F, false, Level.ExplosionInteraction.NONE);
            discard();
        }
        return true;
    }

    // ---------------------------------------------------------------- прочее

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4.0); }
    @Override public ItemStack getPickResult() { return new ItemStack(ModRegistry.VEHICLE_ITEMS.get(vt).get()); }

    @Override protected void defineSynchedData() { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.contains("hp")) hp = tag.getFloat("hp"); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { tag.putFloat("hp", hp); }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
