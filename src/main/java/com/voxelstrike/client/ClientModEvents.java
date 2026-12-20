package com.voxelstrike.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.voxelstrike.ModRegistry;
import com.voxelstrike.VoxelStrike;
import com.voxelstrike.entity.MissileType;
import com.voxelstrike.entity.VehicleType;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = VoxelStrike.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static final KeyMapping FIRE_KEY = new KeyMapping("key.voxelstrike.fire",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.voxelstrike");

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        for (MissileType t : MissileType.values()) {
            e.registerEntityRenderer(ModRegistry.MISSILES.get(t).get(), MissileRenderer::new);
        }
        for (VehicleType v : VehicleType.values()) {
            e.registerEntityRenderer(ModRegistry.VEHICLES.get(v).get(), VehicleRenderer::new);
        }
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(FIRE_KEY);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) rm -> VoxelModel.clear());
    }

    private ClientModEvents() {}
}
