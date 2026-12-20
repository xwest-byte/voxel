package com.voxelstrike.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voxelstrike.entity.MissileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class MissileRenderer extends EntityRenderer<MissileEntity> {
    public MissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0F;
    }

    @Override
    public void render(MissileEntity e, float entityYaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        VoxelModel model = VoxelModel.get(e.type.id);
        ps.pushPose();
        ps.translate(0, e.getBbHeight() / 2.0, 0);
        float yaw = Mth.rotLerp(pt, e.yRotO, e.getYRot());
        float pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        model.render(ps, buf, light, (e.tickCount + pt) * 70F, 0F, 0F);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(MissileEntity e) {
        return VoxelModel.WHITE;
    }
}
