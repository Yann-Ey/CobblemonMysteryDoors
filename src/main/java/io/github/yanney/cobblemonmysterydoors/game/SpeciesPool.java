package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueData;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Choix des Pokémon cachés : une pépite, un correct et un piège par joueur, de même valeur pour les deux. */
public final class SpeciesPool {
    public static final int GEM = 0, DECENT = 1, TRAP = 2;
    private static final Set<String> RARE = Set.of("legendary", "mythical", "ultra_beast", "paradox");
    /** Élargissement de la fourchette quand aucune espèce ne convient. */
    private static final int WIDEN = 25;

    private SpeciesPool() {}

    public static int total(Species s) {
        int sum = 0;
        for (int v : s.getBaseStats().values()) sum += v;
        return sum;
    }

    public static boolean rare(Species s) {
        return s.getLabels().stream().anyMatch(RARE::contains);
    }

    static int[] range(int round, boolean golden) {
        DoorsConfig.DoorSettings cfg = DoorsConfig.get().doors;
        return golden ? cfg.goldenTier : cfg.tiers.get(Math.min(round, cfg.tiers.size() - 1));
    }

    static List<Species> candidates(int round, boolean golden, int tier, Clue clue, Set<Species> used, int widen) {
        int[] r = range(round, golden);
        List<Species> out = new ArrayList<>();
        for (Species s : PokemonSpecies.getImplemented()) {
            if (used.contains(s) || rare(s) != (golden && tier == GEM)) continue;
            if (DoorsConfig.get().doors.excluded.contains(s.getResourceIdentifier().getPath())) continue;
            int total = total(s);
            if (total >= r[tier * 2] - widen && total <= r[tier * 2 + 1] + widen && ClueData.available(clue, s)) out.add(s);
        }
        return out;
    }

    /** Assez de Pokémon différents pour cet indice, à cette manche. */
    static boolean playable(int round, boolean golden, Clue clue, Set<Species> used, int players) {
        for (int tier = GEM; tier <= TRAP; tier++) {
            // Au moins le double du nécessaire, pour que les parties ne se ressemblent pas.
            if (candidates(round, golden, tier, clue, used, 0).size() < players * 2) return false;
        }
        return true;
    }

    /** Tire une espèce et la marque comme utilisée. */
    static Species draw(int round, boolean golden, int tier, Clue clue, Set<Species> used, Random random) {
        for (int widen = 0; widen <= 1000; widen += WIDEN) {
            List<Species> list = candidates(round, golden, tier, clue, used, widen);
            if (list.isEmpty()) continue;
            Species s = list.get(random.nextInt(list.size()));
            used.add(s);
            return s;
        }
        throw new IllegalStateException("Aucun Pokémon pour l'indice " + clue);
    }

    /**
     * Les types d'indices de la partie, un différent par manche, du plus facile au plus difficile.
     * Un type sans assez de Pokémon pour une manche est échangé avec un autre.
     */
    static List<Clue> drawClues(int rounds, boolean goldenLast, int players, Random random) {
        List<Clue> pool = new ArrayList<>();
        for (Clue c : Clue.values()) if (c.enabled()) pool.add(c);
        // Tout coupé dans les réglages : la silhouette marche pour tous les Pokémon.
        if (pool.isEmpty()) pool.add(Clue.SHADOW);
        java.util.Collections.shuffle(pool, random);
        List<Clue> chosen = new ArrayList<>(pool.subList(0, Math.min(rounds, pool.size())));
        while (chosen.size() < rounds) chosen.add(pool.get(random.nextInt(pool.size())));
        chosen.sort(java.util.Comparator.comparingInt(c -> c.difficulty));
        for (int r = rounds - 1; r >= 0; r--) {
            boolean golden = goldenLast && r == rounds - 1;
            if (playable(r, golden, chosen.get(r), Set.of(), players)) continue;
            for (int other = r - 1; other >= 0; other--) {
                if (!playable(r, golden, chosen.get(other), Set.of(), players)) continue;
                java.util.Collections.swap(chosen, r, other);
                break;
            }
            if (!playable(r, golden, chosen.get(r), Set.of(), players)) chosen.set(r, Clue.SHADOW);
        }
        return chosen;
    }
}
