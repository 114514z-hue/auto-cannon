package dev.lorenzoellis.phalanx.network;

import dev.lorenzoellis.phalanx.client.ClientEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Coordinates are relative to the turret block to retain precision far from world spawn. */
public record FireVisualPacket(BlockPos turret, float sx, float sy, float sz, float ex, float ey, float ez,
                               int sequence, int flags) {
    public static final int SMOKE = 1, CASING = 2, IMPACT = 4;

    public static FireVisualPacket from(BlockPos pos, Vec3 start, Vec3 end, int shot, int flags) {
        return new FireVisualPacket(pos, (float)(start.x-pos.getX()), (float)(start.y-pos.getY()), (float)(start.z-pos.getZ()),
                (float)(end.x-pos.getX()), (float)(end.y-pos.getY()), (float)(end.z-pos.getZ()), shot, flags);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(turret);
        buf.writeFloat(sx); buf.writeFloat(sy); buf.writeFloat(sz);
        buf.writeFloat(ex); buf.writeFloat(ey); buf.writeFloat(ez);
        buf.writeVarInt(sequence); buf.writeByte(flags);
    }

    public static FireVisualPacket decode(FriendlyByteBuf buf) {
        return new FireVisualPacket(buf.readBlockPos(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readUnsignedByte());
    }

    public void handle(Supplier<NetworkEvent.Context> source) {
        NetworkEvent.Context context = source.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientEffects.accept(this)));
        context.setPacketHandled(true);
    }
}
