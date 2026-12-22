package io.github.yanney.cobblemonmysterydoors.clue;

import com.cobblemon.mod.common.api.drop.DropEntry;
import com.cobblemon.mod.common.api.drop.ItemDropEntry;
import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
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

    private static Map<Clue, Set<String>> parts;
    private static Map<String, List<String>> emojis, trainers;
    private static Set<String> cries;
    private static Map<String, Integer> moveCounts;

    private ClueData() {}

    private static String id(Species s) {
        return s.getResourceIdentifier().getPath();
    }

    public static boolean available(Clue clue, Species s) {
        load();
        return switch (clue) {
            case EMOJI -> emojis.containsKey(id(s));
            case TRAINER -> trainers.containsKey(id(s));
            case EYES, TAIL, FEET -> parts.get(clue).contains(id(s));
            case SHADOW -> true;
            case CRY -> cries.contains(id(s));
            case DEX -> FrenchNames.maskedDescription(s) != null;
            case LOOT -> loot(s).size() >= 2;
            case MOVE -> signatureMove(s) != null;
        };
    }

    public static ClueView view(Clue clue, Species s) {
        load();
        List<String> keys = switch (clue) {
            case EMOJI -> emojis.get(id(s));
            case LOOT -> loot(s);
            default -> List.of();
        };
        List<Component> lines = switch (clue) {
            case TRAINER -> trainers.get(id(s)).stream().map(t -> (Component) Component.literal(t)).toList();
            case DEX -> List.of(Component.literal(FrenchNames.maskedDescription(s)));
            case MOVE -> {
                MoveTemplate m = signatureMove(s);
                yield List.of(m.getDisplayName(), m.getElementalType().getDisplayName());
            }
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
        if (moveCounts == null) {
            Map<String, Integer> counts = new HashMap<>();
            for (Species other : PokemonSpecies.getImplemented()) {
                Set<String> known = new HashSet<>();
                other.getMoves().getLevelUpMoves().values().forEach(l -> l.forEach(m -> known.add(m.getName())));
                for (String m : known) counts.merge(m, 1, Integer::sum);
            }
            moveCounts = counts;
        }
        MoveTemplate best = null;
        int bestCount = COMMON_MOVE + 1, bestLevel = 0;
        for (Map.Entry<Integer, List<MoveTemplate>> e : s.getMoves().getLevelUpMoves().entrySet()) {
            for (MoveTemplate m : e.getValue()) {
                int count = moveCounts.getOrDefault(m.getName(), Integer.MAX_VALUE);
                if (count < bestCount || count == bestCount && best != null && e.getKey() > bestLevel) {
                    best = m;
                    bestCount = count;
                    bestLevel = e.getKey();
                }
            }
        }
        return best;
    }

    /** Les espèces dépendent des données du monde : à oublier quand un serveur s'arrête. */
    public static void reset() {
        moveCounts = null;
    }

    private static synchronized void load() {
        if (parts != null) return;
        emojis = lists("emojis.json");
        trainers = lists("trainers.json");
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
