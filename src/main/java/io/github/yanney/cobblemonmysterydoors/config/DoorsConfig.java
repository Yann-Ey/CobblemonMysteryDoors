package io.github.yanney.cobblemonmysterydoors.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.game.Tool;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Réglages du mod, lus depuis config/cobblemonmysterydoors.json (créé au premier lancement).
 * Tout l'équilibrage vit ici : aucun nombre magique dans le code de jeu.
 */
public class DoorsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static DoorsConfig instance = new DoorsConfig();

    public GameSettings game = new GameSettings();
    public DoorSettings doors = new DoorSettings();
    public JokerSettings jokers = new JokerSettings();
    /** Types d'indices autorisés au tirage (voir {@link io.github.yanney.cobblemonmysterydoors.clue.Clue}). */
    public Map<String, Boolean> clues = new LinkedHashMap<>();

    /** Partie : niveaux, préparation, stade. */
    public static class GameSettings {
        /** Niveau de tous les Pokémon gagnés. */
        public int level = 50;
        public int prepSeconds = 300;
        /** Objets à tenir donnés pendant la préparation. */
        public boolean giveItems = true;
        public List<String> prepItems = new ArrayList<>(List.of("cobblemon:leftovers", "cobblemon:life_orb",
                "cobblemon:choice_band", "cobblemon:choice_specs", "cobblemon:choice_scarf", "cobblemon:focus_sash",
                "cobblemon:assault_vest", "cobblemon:rocky_helmet", "cobblemon:expert_belt", "cobblemon:sitrus_berry",
                "cobblemon:lum_berry", "cobblemon:weakness_policy"));
        public boolean endRecap = true;

        // Stade final (repris du mod gambling, recollé dans le ciel au-dessus de 0,0)
        public boolean useArenaStructure = true;
        /** Nom du fichier .nbt (sans extension) dans config/cobblemonmysterydoors/arenas/ (ou celui du mod gambling). */
        public String arenaStructure = "arena";
        public int arenaStructureX = 0;
        public int arenaStructureY = -1;
        public int arenaStructureZ = 0;
        public String arenaDimension = "minecraft:overworld";
        public boolean arenaLights = true;
        /** Point d'arène manuel (/portes setarena), utilisé si aucun stade n'est disponible. */
        public boolean arenaSet = false;
        public double arenaX, arenaY, arenaZ;
    }

    /** Les manches et ce qu'il y a derrière les portes. */
    public static class DoorSettings {
        public int rounds = 6;
        public int thinkSeconds = 60;
        /** Temps pour se faire un échange forcé, une fois les deux choix faits. */
        public int swapSeconds = 8;
        /** Temps pour utiliser la seconde chance, une fois les portes ouvertes. */
        public int resultSeconds = 12;
        /** Deviner le nom avant l'ouverture : Pokémon chromatique avec des IV parfaits. */
        public boolean bet = true;
        /** La dernière manche cache des légendaires. */
        public boolean goldenDoor = true;
        /** Sol du plateau : loin du stade, dans le ciel. */
        public int plateauX = 1000;
        public int plateauY = 120;
        public int plateauZ = 0;
        /**
         * Total des statistiques de base par manche : pépite min-max, correct min-max, piège min-max.
         * La dernière ligne sert aux manches suivantes s'il y en a plus que de lignes.
         */
        public List<int[]> tiers = defaultTiers();
        public int[] goldenTier = {580, 720, 520, 579, 400, 479};
        /** Jamais proposés : leurs statistiques mentent (talent handicapant). */
        public List<String> excluded = new ArrayList<>(List.of("slaking", "regigigas"));

        private static List<int[]> defaultTiers() {
            return new ArrayList<>(List.of(
                    new int[]{510, 569, 450, 509, 175, 399}, new int[]{510, 569, 450, 509, 175, 399},
                    new int[]{530, 600, 480, 529, 250, 449}, new int[]{530, 600, 480, 529, 250, 449},
                    new int[]{550, 600, 510, 549, 400, 479}));
        }
    }

    /** Bonus et malus qui peuvent sortir : chaque joueur en reçoit un de chaque par partie. */
    public static class JokerSettings {
        // Bonus, pour soi
        public boolean secondClue = true;
        public boolean scent = true;
        public boolean secondChance = true;
        // Malus, contre l'adversaire
        public boolean swap = true;
        public boolean lock = true;
        public boolean hurry = true;
        /** Temps laissé à l'adversaire par le chrono. */
        public int hurrySeconds = 10;
    }

    public boolean jokerEnabled(Tool tool) {
        return switch (tool) {
            case SECOND_CLUE -> jokers.secondClue;
            case SCENT -> jokers.scent;
            case SECOND_CHANCE -> jokers.secondChance;
            case SWAP -> jokers.swap && doors.swapSeconds > 0;
            case LOCK -> jokers.lock;
            case HURRY -> jokers.hurry;
            case KEY, READY -> false;
        };
    }

    /** Un type d'indice absent du fichier est autorisé. */
    public boolean clueEnabled(String id) {
        return clues.getOrDefault(id, true);
    }

    private void sanitize() {
        if (game == null) game = new GameSettings();
        if (doors == null) doors = new DoorSettings();
        if (jokers == null) jokers = new JokerSettings();
        if (clues == null) clues = new LinkedHashMap<>();
        if (game.prepItems == null) game.prepItems = new ArrayList<>();
        game.level = clamp(game.level, 1, 100);
        game.prepSeconds = clamp(game.prepSeconds, 5, 3600);
        doors.rounds = clamp(doors.rounds, 1, 6);
        doors.thinkSeconds = clamp(doors.thinkSeconds, 5, 600);
        doors.swapSeconds = clamp(doors.swapSeconds, 0, 60);
        doors.resultSeconds = clamp(doors.resultSeconds, 3, 120);
        jokers.hurrySeconds = clamp(jokers.hurrySeconds, 3, 60);
        if (doors.excluded == null) doors.excluded = new ArrayList<>();
        if (doors.tiers == null) doors.tiers = new ArrayList<>();
        doors.tiers.removeIf(t -> t == null || t.length != 6);
        if (doors.tiers.isEmpty()) doors.tiers = DoorSettings.defaultTiers();
        if (doors.goldenTier == null || doors.goldenTier.length != 6) doors.goldenTier = new DoorSettings().goldenTier;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static DoorsConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(CobblemonMysteryDoors.MOD_ID + ".json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    DoorsConfig loaded = GSON.fromJson(r, DoorsConfig.class);
                    if (loaded != null) instance = loaded;
                }
            }
            instance.sanitize();
            save();
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.error("Impossible de lire {}, valeurs par défaut utilisées", p, e);
            instance = new DoorsConfig();
            instance.sanitize();
        }
    }

    /** Borne les valeurs puis enregistre (après un changement depuis le menu). */
    public static void applyAndSave() {
        instance.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            try (Writer w = Files.newBufferedWriter(path())) {
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.error("Impossible d'écrire la config", e);
        }
    }
}
