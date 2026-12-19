package dev.lorenzoellis.phalanx.network;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class VisualNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("phalanx", "visual"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.registerMessage(0, FireVisualPacket.class, FireVisualPacket::encode, FireVisualPacket::decode,
                FireVisualPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(ServerLevel level, FireVisualPacket packet) {
        double reach = PhalanxConfig.TRACER_DISTANCE.get() + 16.0;
        var pos = packet.turret();
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(pos.getX() + .5,
                pos.getY() + 1.3, pos.getZ() + .5, reach, level.dimension())), packet);
    }

    private VisualNetwork() {}
}
