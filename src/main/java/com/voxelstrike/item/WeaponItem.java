package com.voxelstrike.item;

import com.voxelstrike.ModRegistry;
import com.voxelstrike.entity.MissileEntity;
import com.voxelstrike.entity.MissileType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** ПКМ — пуск. Цель берётся из планшета наведения в инвентаре, иначе — по курсу взгляда. */
public class WeaponItem extends Item {
    private final MissileType type;

    public WeaponItem(MissileType type) {
        super(new Item.Properties().stacksTo(16));
        this.type = type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(st);

        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, player.getYRot()) : flat.normalize();

        MissileEntity m = new MissileEntity(ModRegistry.MISSILES.get(type).get(), level, type);
        double up = type.kind == MissileType.Kind.BALLISTIC ? 0.0 : 1.2;
        Vec3 pos = player.position().add(flat.scale(2.0)).add(0, up, 0);
        m.setPos(pos.x, pos.y, pos.z);
        m.setOwner(player.getUUID());

        Vec3 tgt = TabletItem.findTarget(player);
        boolean locked = tgt != null;
        if (!locked) tgt = player.position().add(flat.scale(type.range));
        m.launchTo(tgt);
        level.addFreshEntity(m);

        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 4.0F, 0.6F);
        player.displayClientMessage(Component.translatable(locked
                ? "msg.voxelstrike.launched" : "msg.voxelstrike.launched_blind"), true);
        if (!player.getAbilities().instabuild) st.shrink(1);
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(st, false);
    }
}
