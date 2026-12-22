package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.clue.Musics;
import io.github.yanney.cobblemonmysterydoors.game.GameManager;
import io.github.yanney.cobblemonmysterydoors.game.GameSetup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Paquets : menu de début de partie, portes de la manche, affichage de jeu, choix d'une porte. */
public final class DoorsNetworking {
    private DoorsNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenSetupPayload.TYPE, OpenSetupPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardPayload.TYPE, BoardPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenDoorPayload.TYPE, OpenDoorPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HudPayload.TYPE, HudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NoticePayload.TYPE, NoticePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SignPayload.TYPE, SignPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MusicPayload.TYPE, MusicPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MusicRequestPayload.TYPE, MusicRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StartGamePayload.TYPE, StartGamePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PickPayload.TYPE, PickPayload.CODEC);
        // Fabric appelle ces récepteurs sur le fil du serveur.
        ServerPlayNetworking.registerGlobalReceiver(StartGamePayload.TYPE,
                (payload, context) -> GameSetup.receive(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PickPayload.TYPE, (payload, context) -> {
            if (payload.secondClue()) GameManager.useSecondClue(context.player(), payload.door());
            else GameManager.pick(context.player(), payload.door(), payload.guess());
        });
        ServerPlayNetworking.registerGlobalReceiver(MusicRequestPayload.TYPE, (payload, context) -> {
            byte[] data = Musics.bytes(payload.token());
            if (data != null) send(context.player(), new MusicPayload(payload.token(), data));
        });
    }

    public static void send(ServerPlayer p, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(p, payload.type())) ServerPlayNetworking.send(p, payload);
    }
}
