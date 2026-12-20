package com.voxelstrike.item;

import com.voxelstrike.ModRegistry;
import com.voxelstrike.entity.VehicleEntity;
import com.voxelstrike.entity.VehicleType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class VehicleItem extends Item {
    private final VehicleType vt;

    public VehicleItem(VehicleType vt) {
        super(new Item.Properties().stacksTo(1));
        this.vt = vt;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        VehicleEntity v = new VehicleEntity(ModRegistry.VEHICLES.get(vt).get(), level, vt);
        v.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        v.setYRot(ctx.getRotation());
        v.yRotO = v.getYRot();
        if (!level.noCollision(v, v.getBoundingBox())) return InteractionResult.FAIL;
        level.addFreshEntity(v);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
