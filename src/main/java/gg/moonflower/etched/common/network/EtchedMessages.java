package gg.moonflower.etched.common.network;

import gg.moonflower.etched.common.network.play.*;
import gg.moonflower.etched.common.network.play.handler.EtchedServerPlayPacketHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class EtchedMessages {

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(ClientboundInvalidEtchUrlPacket.TYPE, ClientboundInvalidEtchUrlPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClientboundPlayBlockMusicPacket.TYPE, ClientboundPlayBlockMusicPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ClientboundPlayEntityMusicPacket.TYPE, ClientboundPlayEntityMusicPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SetAlbumJukeboxTrackPacket.TYPE, SetAlbumJukeboxTrackPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SetUrlPacket.TYPE, SetUrlPacket.CODEC);

        PayloadTypeRegistry.serverboundPlay().register(ServerboundEditMusicLabelPacket.TYPE, ServerboundEditMusicLabelPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetAlbumJukeboxTrackPacket.TYPE, SetAlbumJukeboxTrackPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetUrlPacket.TYPE, SetUrlPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ServerboundEditMusicLabelPacket.TYPE, EtchedServerPlayPacketHandler::handleEditMusicLabel);
        ServerPlayNetworking.registerGlobalReceiver(SetAlbumJukeboxTrackPacket.TYPE, EtchedServerPlayPacketHandler::handleSetAlbumJukeboxTrack);
        ServerPlayNetworking.registerGlobalReceiver(SetUrlPacket.TYPE, EtchedServerPlayPacketHandler::handleSetUrl);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    public static void sendToPlayersNear(ServerLevel level, @Nullable ServerPlayer excluded, double x, double y, double z, double radius, CustomPacketPayload payload) {
        for (ServerPlayer player : PlayerLookup.around(level, new Vec3(x, y, z), radius)) {
            if (player != excluded) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        for (ServerPlayer player : PlayerLookup.tracking(entity)) {
            if (player != entity) {
                ServerPlayNetworking.send(player, payload);
            }
        }
        if (entity instanceof ServerPlayer player) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos pos, CustomPacketPayload payload) {
        for (ServerPlayer player : PlayerLookup.tracking(level, pos)) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
