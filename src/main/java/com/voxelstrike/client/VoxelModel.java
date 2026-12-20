package com.voxelstrike.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.voxelstrike.VoxelStrike;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Воксельная модель из JSON: набор цветных боксов (1 единица = 1/16 блока) с группами для винта и башни. */
public final class VoxelModel {
    public static final ResourceLocation WHITE = new ResourceLocation(VoxelStrike.MODID, "textures/misc/white.png");
    private static final Map<String, VoxelModel> CACHE = new HashMap<>();
    private static final int NONE = 0, SPIN = 1, TURRET = 2, BARREL = 3;

    private record Box(float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, boolean glow) {}

    private final List<List<Box>> groups = new ArrayList<>();
    private float scale = 1F;
    private float[] turret = {0, 0, 0}, barrel = {0, 0, 0}, spin = {0, 0, 0};

    private VoxelModel() {
        for (int i = 0; i < 4; i++) groups.add(new ArrayList<>());
    }

    public static VoxelModel get(String name) {
        return CACHE.computeIfAbsent(name, VoxelModel::load);
    }

    public static void clear() {
        CACHE.clear();
    }

    private static VoxelModel load(String name) {
        VoxelModel m = new VoxelModel();
        ResourceLocation rl = new ResourceLocation(VoxelStrike.MODID, "voxel/" + name + ".json");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(rl);
        if (res.isEmpty()) return m;
        try (Reader rd = res.get().openAsReader()) {
            JsonObject o = JsonParser.parseReader(rd).getAsJsonObject();
            if (o.has("scale")) m.scale = o.get("scale").getAsFloat();
            m.turret = pivot(o, "turret_pivot");
            m.barrel = pivot(o, "barrel_pivot");
            m.spin = pivot(o, "spin_pivot");
            for (JsonElement el : o.getAsJsonArray("boxes")) {
                JsonObject b = el.getAsJsonObject();
                JsonArray f = b.getAsJsonArray("from"), t = b.getAsJsonArray("to");
                int c = Integer.parseInt(b.get("color").getAsString().substring(1), 16);
                int g = NONE;
                if (b.has("group")) {
                    switch (b.get("group").getAsString()) {
                        case "spin" -> g = SPIN;
                        case "turret" -> g = TURRET;
                        case "barrel" -> g = BARREL;
                        default -> g = NONE;
                    }
                }
                boolean glow = b.has("glow") && b.get("glow").getAsBoolean();
                m.groups.get(g).add(new Box(f.get(0).getAsFloat(), f.get(1).getAsFloat(), f.get(2).getAsFloat(),
                        t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat(),
                        (c >> 16) & 255, (c >> 8) & 255, c & 255, glow));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return m;
    }

    private static float[] pivot(JsonObject o, String key) {
        if (!o.has(key)) return new float[]{0, 0, 0};
        JsonArray a = o.getAsJsonArray(key);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    public void render(PoseStack ps, MultiBufferSource buf, int light, float spinDeg, float turretYaw, float barrelPitch) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        ps.pushPose();
        ps.scale(scale, scale, scale);

        draw(ps, vc, groups.get(NONE), light);

        if (!groups.get(SPIN).isEmpty()) {
            ps.pushPose();
            ps.translate(spin[0] / 16F, spin[1] / 16F, spin[2] / 16F);
            ps.mulPose(Axis.ZP.rotationDegrees(spinDeg));
            ps.translate(-spin[0] / 16F, -spin[1] / 16F, -spin[2] / 16F);
            draw(ps, vc, groups.get(SPIN), light);
            ps.popPose();
        }
        if (!groups.get(TURRET).isEmpty() || !groups.get(BARREL).isEmpty()) {
            ps.pushPose();
            ps.translate(turret[0] / 16F, turret[1] / 16F, turret[2] / 16F);
            ps.mulPose(Axis.YP.rotationDegrees(-turretYaw));
            ps.translate(-turret[0] / 16F, -turret[1] / 16F, -turret[2] / 16F);
            draw(ps, vc, groups.get(TURRET), light);

            ps.pushPose();
            ps.translate(barrel[0] / 16F, barrel[1] / 16F, barrel[2] / 16F);
            ps.mulPose(Axis.XP.rotationDegrees(-barrelPitch));
            ps.translate(-barrel[0] / 16F, -barrel[1] / 16F, -barrel[2] / 16F);
            draw(ps, vc, groups.get(BARREL), light);
            ps.popPose();
            ps.popPose();
        }
        ps.popPose();
    }

    private static void draw(PoseStack ps, VertexConsumer vc, List<Box> boxes, int light) {
        if (boxes.isEmpty()) return;
        PoseStack.Pose pose = ps.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        final float s = 1F / 16F;
        for (Box b : boxes) {
            int l = b.glow ? LightTexture.FULL_BRIGHT : light;
            float x1 = b.x1 * s, y1 = b.y1 * s, z1 = b.z1 * s, x2 = b.x2 * s, y2 = b.y2 * s, z2 = b.z2 * s;
            int r = b.r, g = b.g, bl = b.b;
            // +Y
            v(vc, m, n, x1, y2, z1, 0, 1, 0, r, g, bl, l); v(vc, m, n, x1, y2, z2, 0, 1, 0, r, g, bl, l);
            v(vc, m, n, x2, y2, z2, 0, 1, 0, r, g, bl, l); v(vc, m, n, x2, y2, z1, 0, 1, 0, r, g, bl, l);
            // -Y
            v(vc, m, n, x1, y1, z1, 0, -1, 0, r, g, bl, l); v(vc, m, n, x2, y1, z1, 0, -1, 0, r, g, bl, l);
            v(vc, m, n, x2, y1, z2, 0, -1, 0, r, g, bl, l); v(vc, m, n, x1, y1, z2, 0, -1, 0, r, g, bl, l);
            // -Z
            v(vc, m, n, x1, y1, z1, 0, 0, -1, r, g, bl, l); v(vc, m, n, x1, y2, z1, 0, 0, -1, r, g, bl, l);
            v(vc, m, n, x2, y2, z1, 0, 0, -1, r, g, bl, l); v(vc, m, n, x2, y1, z1, 0, 0, -1, r, g, bl, l);
            // +Z
            v(vc, m, n, x1, y1, z2, 0, 0, 1, r, g, bl, l); v(vc, m, n, x2, y1, z2, 0, 0, 1, r, g, bl, l);
            v(vc, m, n, x2, y2, z2, 0, 0, 1, r, g, bl, l); v(vc, m, n, x1, y2, z2, 0, 0, 1, r, g, bl, l);
            // -X
            v(vc, m, n, x1, y1, z1, -1, 0, 0, r, g, bl, l); v(vc, m, n, x1, y1, z2, -1, 0, 0, r, g, bl, l);
            v(vc, m, n, x1, y2, z2, -1, 0, 0, r, g, bl, l); v(vc, m, n, x1, y2, z1, -1, 0, 0, r, g, bl, l);
            // +X
            v(vc, m, n, x2, y1, z1, 1, 0, 0, r, g, bl, l); v(vc, m, n, x2, y2, z1, 1, 0, 0, r, g, bl, l);
            v(vc, m, n, x2, y2, z2, 1, 0, 0, r, g, bl, l); v(vc, m, n, x2, y1, z2, 1, 0, 0, r, g, bl, l);
        }
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                          float nx, float ny, float nz, int r, int g, int b, int light) {
        vc.vertex(m, x, y, z).color(r, g, b, 255).uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}
