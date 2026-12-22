package io.github.yanney.cobblemonmysterydoors.client;

import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import io.github.yanney.cobblemonmysterydoors.network.OpenDoorPayload;
import io.github.yanney.cobblemonmysterydoors.network.OpenSetupPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class CobblemonMysteryDoorsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Fabric appelle ces récepteurs sur le fil de rendu.
        ClientPlayNetworking.registerGlobalReceiver(OpenSetupPayload.TYPE,
                (payload, context) -> context.client().setScreen(new SetupScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(BoardPayload.TYPE, (payload, context) -> Board.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenDoorPayload.TYPE, (payload, context) -> {
            if (Board.mine(payload.door()) != null) context.client().setScreen(new DoorScreen(payload.door()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> Board.tick());
        WorldRenderEvents.AFTER_ENTITIES.register(PanelRenderer::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> Board.receive(BoardPayload.empty())));
    }
}
