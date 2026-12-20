package com.voxelstrike.client;

import com.voxelstrike.VoxelStrike;
import com.voxelstrike.entity.VehicleEntity;
import com.voxelstrike.net.FirePacket;
import com.voxelstrike.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VoxelStrike.MODID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private static boolean last;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        boolean down = mc.player != null && mc.screen == null
                && mc.player.getVehicle() instanceof VehicleEntity
                && ClientModEvents.FIRE_KEY.isDown();
        if (down != last) {
            last = down;
            Network.CHANNEL.sendToServer(new FirePacket(down));
        }
    }

    private ClientForgeEvents() {}
}
