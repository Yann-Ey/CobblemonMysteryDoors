package io.github.yanney.cobblemonmysterydoors.game;

import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.network.OpenSetupPayload;
import io.github.yanney.cobblemonmysterydoors.network.SetupOption;
import io.github.yanney.cobblemonmysterydoors.network.StartGamePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

import static io.github.yanney.cobblemonmysterydoors.network.SetupOption.BOOL;
import static io.github.yanney.cobblemonmysterydoors.network.SetupOption.NUMBER;
import static io.github.yanney.cobblemonmysterydoors.network.SetupOption.PLAYER;
import static io.github.yanney.cobblemonmysterydoors.network.SetupOption.SECONDS;

/** Menu de début de partie : chaque réglage est lu dans la config et sait s'y écrire. */
public final class GameSetup {
    /** Un réglage et la façon de l'enregistrer. */
    private record Entry(SetupOption option, IntConsumer apply) {}

    /** Joueurs proposés à la dernière ouverture du menu (« joueur 1 » et « joueur 2 » sont des places dans cette liste). */
    private static List<UUID> offered = List.of();
    /** Joueurs choisis dans le menu, dans l'ordre des allées. */
    private static final UUID[] CHOSEN = new UUID[Plateau.LANES];

    private static final Map<Clue, String> CLUE_ICONS = Map.ofEntries(
            Map.entry(Clue.EMOJI, "minecraft:sunflower"), Map.entry(Clue.EYES, "minecraft:ender_eye"),
            Map.entry(Clue.TRAINER, "cobblemon:poke_ball"), Map.entry(Clue.INVERTED, "minecraft:ender_pearl"),
            Map.entry(Clue.DEX, "minecraft:book"), Map.entry(Clue.TAIL, "minecraft:fox_spawn_egg"),
            Map.entry(Clue.SHADOW, "minecraft:black_dye"), Map.entry(Clue.SHINY, "minecraft:nether_star"),
            Map.entry(Clue.MOVESET, "minecraft:iron_sword"), Map.entry(Clue.LANGUAGE, "minecraft:globe_banner_pattern"),
            Map.entry(Clue.CATEGORY, "minecraft:name_tag"), Map.entry(Clue.MUSIC, "minecraft:music_disc_cat"),
            Map.entry(Clue.LOOT, "minecraft:chest"), Map.entry(Clue.CRY, "minecraft:note_block"),
            Map.entry(Clue.MOVE, "minecraft:blaze_powder"), Map.entry(Clue.FEET, "minecraft:leather_boots"),
            Map.entry(Clue.ABILITY, "minecraft:enchanted_book"), Map.entry(Clue.NUMBER, "minecraft:map"));

    private GameSetup() {}

    private static Entry of(String key, String cat, String icon, int kind, int value, int min, int max, int step, IntConsumer apply) {
        return new Entry(new SetupOption(key, cat, icon, kind, value, min, max, step), apply);
    }

    private static Entry on(String key, String cat, String icon, boolean value, java.util.function.Consumer<Boolean> apply) {
        return of(key, cat, icon, BOOL, value ? 1 : 0, 0, 1, 1, v -> apply.accept(v != 0));
    }

    private static Entry player(int lane, int count) {
        return of("player" + (lane + 1), "game", "minecraft:player_head", PLAYER, Math.min(lane, Math.max(0, count - 1)),
                0, Math.max(0, count - 1), 1, v -> CHOSEN[lane] = v < offered.size() ? offered.get(v) : null);
    }

    private static List<Entry> entries(int players) {
        DoorsConfig c = DoorsConfig.get();
        DoorsConfig.GameSettings g = c.game;
        DoorsConfig.DoorSettings d = c.doors;
        DoorsConfig.JokerSettings j = c.jokers;
        List<Entry> e = new ArrayList<>();
        // Partie
        e.add(player(0, players));
        e.add(player(1, players));
        e.add(of("rounds", "game", "minecraft:oak_door", NUMBER, d.rounds, 1, 6, 1, v -> d.rounds = v));
        e.add(of("think", "game", "minecraft:clock", SECONDS, d.thinkSeconds, 5, 300, 5, v -> d.thinkSeconds = v));
        e.add(on("bet", "game", "minecraft:nether_star", d.bet, v -> d.bet = v));
        e.add(on("golden", "game", "minecraft:gold_block", d.goldenDoor, v -> d.goldenDoor = v));
        // Indices
        for (Clue clue : Clue.values()) {
            e.add(on("clue_" + clue.id(), "clues", CLUE_ICONS.get(clue), clue.enabled(), v -> c.clues.put(clue.id(), v)));
        }
        // Bonus, puis malus
        e.add(on("second_clue", "jokers", "minecraft:spyglass", j.secondClue, v -> j.secondClue = v));
        e.add(on("scent", "jokers", "minecraft:bone", j.scent, v -> j.scent = v));
        e.add(on("second_chance", "jokers", "minecraft:totem_of_undying", j.secondChance, v -> j.secondChance = v));
        e.add(on("swap", "jokers", "minecraft:ender_pearl", j.swap, v -> j.swap = v));
        e.add(on("lock", "jokers", "minecraft:iron_bars", j.lock, v -> j.lock = v));
        e.add(on("hurry", "jokers", "minecraft:clock", j.hurry, v -> j.hurry = v));
        e.add(of("hurry_time", "jokers", "minecraft:clock", SECONDS, j.hurrySeconds, 3, 60, 1, v -> j.hurrySeconds = v));
        e.add(of("swap_time", "jokers", "minecraft:clock", SECONDS, d.swapSeconds, 0, 60, 1, v -> d.swapSeconds = v));
        e.add(of("result_time", "jokers", "minecraft:clock", SECONDS, d.resultSeconds, 3, 120, 1, v -> d.resultSeconds = v));
        // Final
        e.add(of("level", "final", "minecraft:experience_bottle", NUMBER, g.level, 1, 100, 5, v -> g.level = v));
        e.add(of("prep", "final", "minecraft:clock", SECONDS, g.prepSeconds, 5, 900, 30, v -> g.prepSeconds = v));
        e.add(on("items", "final", "cobblemon:leftovers", g.giveItems, v -> g.giveItems = v));
        e.add(on("arena_structure", "final", "minecraft:bricks", g.useArenaStructure, v -> g.useArenaStructure = v));
        e.add(on("recap", "final", "minecraft:writable_book", g.endRecap, v -> g.endRecap = v));
        return e;
    }

    public static void open(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        MinecraftServer server = player.getServer();
        List<String> names = new ArrayList<>();
        List<UUID> ids = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            ids.add(p.getUUID());
            names.add(p.getGameProfile().getName());
        }
        offered = ids;
        List<SetupOption> options = entries(ids.size()).stream().map(Entry::option).toList();
        ServerPlayNetworking.send(player, new OpenSetupPayload(options, names, GameManager.running(), GameManager.secondsLeft()));
    }

    /** Réception du menu : enregistre les réglages puis lance ou arrête la partie. Réservé aux opérateurs. */
    public static void receive(ServerPlayer player, StartGamePayload payload) {
        if (!player.hasPermissions(2)) return;
        List<Entry> entries = entries(offered.size());
        int n = Math.min(payload.keys().size(), payload.values().size());
        for (int i = 0; i < n; i++) {
            for (Entry e : entries) {
                // withValue borne la valeur reçue.
                if (e.option().key().equals(payload.keys().get(i))) e.apply().accept(e.option().withValue(payload.values().get(i)).value());
            }
        }
        DoorsConfig.applyAndSave();
        MinecraftServer server = player.getServer();
        switch (payload.action()) {
            case StartGamePayload.START -> start(server);
            case StartGamePayload.STOP -> {
                GameManager.stop(server);
                Say.chat(server, Say.t("game.stopped").copy().withStyle(ChatFormatting.YELLOW));
            }
            default -> {}
        }
    }

    private static void start(MinecraftServer server) {
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID id : CHOSEN) {
            ServerPlayer p = id == null ? null : server.getPlayerList().getPlayer(id);
            // Deux fois le même joueur : partie d'essai en solo.
            if (p != null && !players.contains(p)) players.add(p);
        }
        GameManager.start(server, players);
    }
}
