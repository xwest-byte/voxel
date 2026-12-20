package com.voxelstrike.net;

import com.voxelstrike.VoxelStrike;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final String PV = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VoxelStrike.MODID, "main"), () -> PV, PV::equals, PV::equals);

    public static void init() {
        CHANNEL.registerMessage(0, FirePacket.class, FirePacket::encode, FirePacket::decode, FirePacket::handle);
    }

    private Network() {}
}
