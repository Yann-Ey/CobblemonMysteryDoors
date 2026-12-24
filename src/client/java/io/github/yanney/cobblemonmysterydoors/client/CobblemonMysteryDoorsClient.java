package io.github.yanney.cobblemonmysterydoors.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import io.github.yanney.cobblemonmysterydoors.network.HudPayload;
import io.github.yanney.cobblemonmysterydoors.network.MusicPayload;
import io.github.yanney.cobblemonmysterydoors.network.NoticePayload;
import io.github.yanney.cobblemonmysterydoors.network.OpenDoorPayload;
import io.github.yanney.cobblemonmysterydoors.network.OpenSetupPayload;
import io.github.yanney.cobblemonmysterydoors.network.SignPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class CobblemonMysteryDoorsClient implements ClientModInitializer {
    private static final KeyMapping HUD_KEY = new KeyMapping("key.cobblemonmysterydoors.hud", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H, "key.categories.cobblemonmysterydoors");

    @Override
    public void onInitializeClient() {
        BattleKey.register();
        // Fabric appelle ces récepteurs sur le fil de rendu.
        ClientPlayNetworking.registerGlobalReceiver(OpenSetupPayload.TYPE,
                (payload, context) -> context.client().setScreen(new SetupScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(BoardPayload.TYPE, (payload, context) -> Board.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenDoorPayload.TYPE, (payload, context) -> {
            if (Board.mine(payload.door()) != null) context.client().setScreen(new DoorScreen(payload.door()));
        });
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.TYPE, (payload, context) -> GameHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(NoticePayload.TYPE, (payload, context) -> {
            GameHud.receive(payload);
            BrollMarks.notice(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(SignPayload.TYPE, (payload, context) -> {
            GameHud.receive(payload);
            BrollMarks.sign(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(MusicPayload.TYPE, (payload, context) -> MusicClip.receive(payload));
        KeyBindingHelper.registerKeyBinding(HUD_KEY);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Board.tick();
            GameHud.tick();
            while (HUD_KEY.consumeClick()) GameHud.toggle();
        });
        HudRenderCallback.EVENT.register(GameHud::render);
        WorldRenderEvents.AFTER_ENTITIES.register(PanelRenderer::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            Board.receive(BoardPayload.empty());
            GameHud.disconnect();
        }));
    }
}
