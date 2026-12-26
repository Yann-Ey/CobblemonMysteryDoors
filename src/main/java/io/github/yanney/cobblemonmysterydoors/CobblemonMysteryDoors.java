package io.github.yanney.cobblemonmysterydoors;

import io.github.yanney.cobblemonmysterydoors.clue.ClueData;
import io.github.yanney.cobblemonmysterydoors.command.DoorsCommands;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.game.ArenaStructure;
import io.github.yanney.cobblemonmysterydoors.game.GameEvents;
import io.github.yanney.cobblemonmysterydoors.game.GameManager;
import io.github.yanney.cobblemonmysterydoors.network.DoorsNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Portes mystère : à chaque manche, une porte sur trois à choisir avec un seul indice. Après six portes,
 * les deux équipes s'affrontent au stade.
 */
public class CobblemonMysteryDoors implements ModInitializer {
    public static final String MOD_ID = "cobblemonmysterydoors";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        DoorsConfig.load();
        DoorsNetworking.register();
        GameEvents.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> DoorsCommands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            GameManager.tick(server);
            ArenaStructure.tickPaste(server);
            ArenaStructure.tickLights(server);
        });
        ArenaStructure.register();
        ServerLifecycleEvents.SERVER_STARTED.register(GameManager::restore);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            GameManager.shutdown(server);
            ClueData.reset();
        });
        PlayerSaves.register();
        LOGGER.info("Portes mystère chargé");
    }
}
