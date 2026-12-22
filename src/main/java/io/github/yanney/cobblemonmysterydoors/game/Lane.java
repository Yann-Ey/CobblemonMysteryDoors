package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Un joueur et ses trois portes. */
public final class Lane {
    /** Ce qu'il y a derrière une porte. */
    public static final class Door {
        public final Species species;
        public final int tier;
        public final ClueView clue;
        /** Deuxième indice, payé avec un joker : visible par ce joueur seulement. */
        public ClueView extra;
        /** Créé au moment de l'ouverture. */
        public Pokemon pokemon;
        /** Nom deviné : chromatique et IV parfaits. */
        boolean bonus;
        public boolean open;

        Door(Species species, int tier, ClueView clue) {
            this.species = species;
            this.tier = tier;
            this.clue = clue;
        }
    }

    public final int index;
    public final UUID player;
    public final String name;
    final Set<Tool> jokers = EnumSet.noneOf(Tool.class);
    final List<Pokemon> team = new ArrayList<>();
    /** Les plus belles portes refusées, une par manche au plus, pour le récapitulatif. */
    final List<Species> missed = new ArrayList<>();
    int goodGuesses;

    public final Door[] doors = new Door[Plateau.DOORS];
    int pick = -1;
    boolean wantsSwap;
    boolean ready;

    Lane(int index, UUID player, String name) {
        this.index = index;
        this.player = player;
        this.name = name;
        DoorsConfig.JokerSettings cfg = DoorsConfig.get().jokers;
        if (cfg.secondClue) jokers.add(Tool.SECOND_CLUE);
        if (cfg.swap) jokers.add(Tool.SWAP);
        if (cfg.secondChance) jokers.add(Tool.SECOND_CHANCE);
    }

    void newRound() {
        pick = -1;
        wantsSwap = false;
    }

    public int pick() {
        return pick;
    }

    public List<Pokemon> team() {
        return List.copyOf(team);
    }

    public Set<Tool> jokers() {
        return Set.copyOf(jokers);
    }
}
