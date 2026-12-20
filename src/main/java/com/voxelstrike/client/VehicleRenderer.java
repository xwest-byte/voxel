package com.voxelstrike.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voxelstrike.entity.VehicleEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class VehicleRenderer extends EntityRenderer<VehicleEntity> {
    public VehicleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.0F;
    }

    @Override
    public void render(VehicleEntity e, float entityYaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        VoxelModel model = VoxelModel.get(e.vt.id);
        ps.pushPose();
        float yaw = Mth.rotLerp(pt, e.yRotO, e.getYRot());
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        float ty = Mth.rotLerp(pt, e.turretYawO, e.turretYaw);
        float tp = Mth.lerp(pt, e.turretPitchO, e.turretPitch);
        model.render(ps, buf, light, 0F, ty, tp);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleEntity e) {
        return VoxelModel.WHITE;
    }
}
