package com.voxelstrike.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** ПКМ по блоку — задать цель. Shift+ПКМ — сбросить. Цель можно задать и командой /vstarget x y z. */
public class TabletItem extends Item {
    public TabletItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(st);

        if (player.isShiftKeyDown()) {
            CompoundTag tag = st.getOrCreateTag();
            tag.remove("vsX"); tag.remove("vsY"); tag.remove("vsZ"); tag.remove("vsDim");
            player.displayClientMessage(Component.translatable("msg.voxelstrike.target_cleared"), true);
            return InteractionResultHolder.sidedSuccess(st, false);
        }
        int view = ((ServerLevel) level).getServer().getPlayerList().getViewDistance();
        double reach = Mth.clamp(view * 16 - 8, 48, 320);
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(reach));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) {
            player.displayClientMessage(Component.translatable("msg.voxelstrike.no_target"), true);
            return InteractionResultHolder.sidedSuccess(st, false);
        }
        write(st, level, Vec3.atBottomCenterOf(hit.getBlockPos().above()), player);
        return InteractionResultHolder.sidedSuccess(st, false);
    }

    private static void write(ItemStack st, Level level, Vec3 t, Player p) {
        CompoundTag tag = st.getOrCreateTag();
        tag.putDouble("vsX", t.x);
        tag.putDouble("vsY", t.y);
        tag.putDouble("vsZ", t.z);
        tag.putString("vsDim", level.dimension().location().toString());
        p.displayClientMessage(Component.translatable("msg.voxelstrike.target_set",
                String.valueOf(Mth.floor(t.x)), String.valueOf(Mth.floor(t.y)), String.valueOf(Mth.floor(t.z))), true);
    }

    private static Vec3 read(ItemStack st, Level level) {
        CompoundTag t = st.getTag();
        if (t == null || !t.contains("vsX")) return null;
        if (!t.getString("vsDim").equals(level.dimension().location().toString())) return null;
        return new Vec3(t.getDouble("vsX"), t.getDouble("vsY"), t.getDouble("vsZ"));
    }

    private static List<ItemStack> candidates(Player p) {
        List<ItemStack> list = new ArrayList<>();
        list.add(p.getOffhandItem());
        list.add(p.getMainHandItem());
        list.addAll(p.getInventory().items);
        return list;
    }

    /** Ищет планшет с целью в руках и инвентаре игрока. */
    public static Vec3 findTarget(Player p) {
        for (ItemStack s : candidates(p)) {
            if (s.getItem() instanceof TabletItem) {
                Vec3 t = read(s, p.level());
                if (t != null) return t;
            }
        }
        return null;
    }

    public static boolean setTargetOnTablet(ServerPlayer p, Vec3 v) {
        for (ItemStack s : candidates(p)) {
            if (s.getItem() instanceof TabletItem) {
                write(s, p.level(), v, p);
                return true;
            }
        }
        p.displayClientMessage(Component.translatable("msg.voxelstrike.no_tablet"), false);
        return false;
    }
}
