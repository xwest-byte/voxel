package com.voxelstrike.net;

import com.voxelstrike.entity.VehicleEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record FirePacket(boolean down) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(down);
    }

    public static FirePacket decode(FriendlyByteBuf buf) {
        return new FirePacket(buf.readBoolean());
    }

    public static void handle(FirePacket msg, Supplier<NetworkEvent.Context> sup) {
        NetworkEvent.Context ctx = sup.get();
        ctx.enqueueWork(() -> {
            ServerPlayer p = ctx.getSender();
            if (p != null && p.getVehicle() instanceof VehicleEntity v) {
                v.setFiring(p, msg.down());
            }
        });
        ctx.setPacketHandled(true);
    }
}
