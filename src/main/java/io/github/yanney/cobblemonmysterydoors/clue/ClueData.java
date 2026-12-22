package io.github.yanney.cobblemonmysterydoors.clue;

import com.cobblemon.mod.common.api.abilities.AbilityTemplate;
import com.cobblemon.mod.common.api.abilities.PotentialAbility;
import com.cobblemon.mod.common.api.drop.DropEntry;
import com.cobblemon.mod.common.api.drop.ItemDropEntry;
import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.pokemon.abilities.HiddenAbility;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.game.Say;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pour chaque espèce, quels indices existent et ce qu'ils montrent. */
public final class ClueData {
    private static final String FOLDER = "data/cobblemonmysterydoors/clues/";
    private static final int MAX_LOOT = 4;
    /** Une capacité connue par plus d'espèces que ça n'aide personne. */
    private static final int COMMON_MOVE = 60;
    /** De même pour un talent caché. */
    private static final int COMMON_ABILITY = 20;
    private static final int MOVESET = 4;
    /** Dernier numéro du Pokédex national de chaque région. */
    private static final int[] REGION_ENDS = {151, 251, 386, 493, 649, 721, 809, 905, 1025};
    private static final String[] REGIONS = {"Kanto", "Johto", "Hoenn", "Sinnoh", "Unys", "Kalos", "Alola", "Galar et Hisui", "Paldea"};

    private static Map<Clue, Set<String>> parts;
    private static Map<String, List<String>> emojis, trainers, foreignNames, categories;
    private static Set<String> cries;
    private static Map<String, Integer> moveCounts, abilityCounts;

    private ClueData() {}

    private static String id(Species s) {
        return s.getResourceIdentifier().getPath();
    }

    private static String number(Species s) {
        return String.valueOf(s.getNationalPokedexNumber());
    }

    public static boolean available(Clue clue, Species s) {
        load();
        return switch (clue) {
            case EMOJI -> emojis.containsKey(id(s));
            case TRAINER -> trainers.containsKey(id(s));
            case EYES, TAIL, FEET -> parts.get(clue).contains(id(s));
            case SHADOW, SHINY, INVERTED -> true;
            case CRY -> cries.contains(id(s));
            case DEX -> FrenchNames.maskedDescription(s) != null;
            case LOOT -> loot(s).size() >= 2;
            case MOVE -> signatureMove(s) != null;
            case MOVESET -> moveset(s).size() == MOVESET;
            case ABILITY -> hiddenAbility(s) != null && abilityCounts().get(hiddenAbility(s).getName()) <= COMMON_ABILITY;
            case MUSIC -> Musics.token(id(s)) != null;
            case LANGUAGE -> foreignNames.containsKey(number(s));
            case CATEGORY -> categories.containsKey(number(s));
            case NUMBER -> region(s) != null;
        };
    }

    public static ClueView view(Clue clue, Species s) {
        load();
        List<String> keys = switch (clue) {
            case EMOJI -> emojis.get(id(s));
            case LOOT -> loot(s);
            case MUSIC -> List.of(Musics.token(id(s)));
            default -> List.of();
        };
        List<Component> lines = switch (clue) {
            case TRAINER -> trainers.get(id(s)).stream().map(t -> (Component) Component.literal(t)).toList();
            case DEX -> List.of(Component.literal(FrenchNames.maskedDescription(s)));
            case MOVE -> {
                MoveTemplate m = signatureMove(s);
                yield List.of(m.getDisplayName(), m.getElementalType().getDisplayName());
            }
            case MOVESET -> moveset(s).stream()
                    .map(m -> (Component) m.getDisplayName().withStyle(style -> style.withColor(m.getElementalType().getHue()))).toList();
            case ABILITY -> List.of(Component.translatable(hiddenAbility(s).getDisplayName()),
                    Component.translatable(hiddenAbility(s).getDescription()));
            case LANGUAGE -> foreignName(s);
            case CATEGORY -> List.of(Component.literal(categories.get(number(s)).get(0)));
            case NUMBER -> List.of(Component.literal(String.format("N° %03d", s.getNationalPokedexNumber())), Say.t("clue.region", region(s)));
            default -> List.of();
        };
        return new ClueView(clue, clue.needsSpecies() ? s.getResourceIdentifier().toString() : "", keys, lines);
    }

    private static List<String> loot(Species s) {
        Set<String> out = new LinkedHashSet<>();
        for (DropEntry e : s.getDrops().getEntries()) {
            if (out.size() < MAX_LOOT && e instanceof ItemDropEntry item && BuiltInRegistries.ITEM.containsKey(item.getItem())) {
                out.add(item.getItem().toString());
            }
        }
        return new ArrayList<>(out);
    }

    /** La capacité apprise par niveau que le moins d'espèces partagent (la plus tardive en cas d'égalité). */
    private static MoveTemplate signatureMove(Species s) {
        MoveTemplate best = null;
        int bestCount = COMMON_MOVE + 1, bestLevel = 0;
        for (Map.Entry<Integer, List<MoveTemplate>> e : s.getMoves().getLevelUpMoves().entrySet()) {
            for (MoveTemplate m : e.getValue()) {
                int count = moveCounts().getOrDefault(m.getName(), Integer.MAX_VALUE);
                if (count < bestCount || count == bestCount && best != null && e.getKey() > bestLevel) {
                    best = m;
                    bestCount = count;
                    bestLevel = e.getKey();
                }
            }
        }
        return best;
    }

    /** Combien d'espèces apprennent chaque capacité par niveau. */
    private static Map<String, Integer> moveCounts() {
        if (moveCounts == null) {
            Map<String, Integer> counts = new HashMap<>();
            for (Species s : PokemonSpecies.getImplemented()) for (String m : levelUpMoves(s).keySet()) counts.merge(m, 1, Integer::sum);
            moveCounts = counts;
        }
        return moveCounts;
    }

    private static Map<String, MoveTemplate> levelUpMoves(Species s) {
        Map<String, MoveTemplate> out = new HashMap<>();
        s.getMoves().getLevelUpMoves().values().forEach(l -> l.forEach(m -> out.put(m.getName(), m)));
        return out;
    }

    /** Les quatre capacités qui le résument : rares, puissantes et de son type d'abord. */
    private static List<MoveTemplate> moveset(Species s) {
        return levelUpMoves(s).values().stream()
                .sorted(Comparator.comparingDouble((MoveTemplate m) -> commonness(m, s)).thenComparing(MoveTemplate::getName))
                .limit(MOVESET).toList();
    }

    private static double commonness(MoveTemplate m, Species s) {
        boolean own = m.getElementalType() == s.getPrimaryType() || m.getElementalType() == s.getSecondaryType();
        return moveCounts().get(m.getName()) / ((own ? 3 : 1) * (1 + m.getPower() / 50));
    }

    private static AbilityTemplate hiddenAbility(Species s) {
        for (PotentialAbility a : s.getAbilities()) if (a instanceof HiddenAbility) return a.getTemplate();
        return null;
    }

    private static Map<String, Integer> abilityCounts() {
        if (abilityCounts == null) {
            Map<String, Integer> counts = new HashMap<>();
            for (Species s : PokemonSpecies.getImplemented()) {
                AbilityTemplate a = hiddenAbility(s);
                if (a != null) counts.merge(a.getName(), 1, Integer::sum);
            }
            abilityCounts = counts;
        }
        return abilityCounts;
    }

    /** Un des noms étrangers, toujours le même pour une espèce : langue, nom, écriture d'origine (ou vide). */
    private static List<Component> foreignName(Species s) {
        List<String> all = foreignNames.get(number(s));
        int i = Math.floorMod(id(s).hashCode(), all.size() / 3) * 3;
        Component language = Say.t("clue.language." + all.get(i));
        String original = all.get(i + 2);
        return List.of(Component.literal(all.get(i + 1)), original.isEmpty() ? language : language.copy().append(" : " + original));
    }

    private static String region(Species s) {
        int n = s.getNationalPokedexNumber();
        for (int i = 0; n > 0 && i < REGIONS.length; i++) if (n <= REGION_ENDS[i]) return REGIONS[i];
        return null;
    }

    /** Les espèces dépendent des données du monde : à oublier quand un serveur s'arrête. */
    public static void reset() {
        moveCounts = null;
        abilityCounts = null;
    }

    private static synchronized void load() {
        if (parts != null) return;
        emojis = lists("emojis.json");
        trainers = lists("trainers.json");
        foreignNames = lists("names.json");
        categories = lists("categories.json");
        cries = new HashSet<>();
        try {
            for (String k : CobblemonFiles.json("cobblemon", "assets/cobblemon/sounds.json").keySet()) {
                if (k.startsWith("pokemon.") && k.endsWith(".cry")) cries.add(k.substring(8, k.length() - 4));
            }
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.warn("Sons de Cobblemon illisibles : pas d'indice « cri »", e);
        }
        Map<String, List<String>> p = lists("parts.json");
        parts = Map.of(Clue.EYES, new HashSet<>(p.getOrDefault("eye", List.of())),
                Clue.TAIL, new HashSet<>(p.getOrDefault("tail", List.of())),
                Clue.FEET, new HashSet<>(p.getOrDefault("feet", List.of())));
    }

    private static Map<String, List<String>> lists(String file) {
        Map<String, List<String>> out = new HashMap<>();
        try {
            JsonObject json = CobblemonFiles.json(CobblemonMysteryDoors.MOD_ID, FOLDER + file);
            for (String k : json.keySet()) {
                List<String> values = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray(k)) values.add(e.getAsString());
                out.put(k, values);
            }
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.error("Indices illisibles : {}", file, e);
        }
        return out;
    }
}
