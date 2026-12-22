package io.github.yanney.cobblemonmysterydoors.game;

import net.minecraft.core.RegistryAccess;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Un joueur et ses trois portes. */
public final class Lane {
    /** Ce qu'il y a derrière une porte. */
    public static final class Door {
        public final Species species;
        public final int tier;
        public final ClueView clue;
        /** Deuxième indice, donné par un bonus : visible par ce joueur seulement. */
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
    /** Le bonus et le malus pas encore joués. */
    final Set<Tool> jokers = EnumSet.noneOf(Tool.class);
    final List<Pokemon> team = new ArrayList<>();
    /** Les plus belles portes refusées, une par manche au plus, pour le récapitulatif. */
    final List<Species> missed = new ArrayList<>();
    int goodGuesses;

    public final Door[] doors = new Door[Plateau.DOORS];
    int pick = -1;
    boolean wantsSwap;
    /** Porte fermée à clé par l'adversaire et porte piège révélée par le flair, -1 si aucune. */
    int locked = -1, trap = -1;
    /** Temps qu'il reste à ce joueur quand l'adversaire l'a pressé, 0 sinon. */
    int hurry;
    boolean ready;

    Lane(int index, UUID player, String name) {
        this.index = index;
        this.player = player;
        this.name = name;
    }

    /** Tire un bonus, et un malus s'il y a un adversaire, parmi ceux autorisés dans le menu. */
    void drawJokers(boolean duel, Random random) {
        draw(Tool.BONUSES, random);
        if (duel) draw(Tool.MALUSES, random);
    }

    private void draw(List<Tool> kind, Random random) {
        List<Tool> allowed = kind.stream().filter(DoorsConfig.get()::jokerEnabled).toList();
        if (!allowed.isEmpty()) jokers.add(allowed.get(random.nextInt(allowed.size())));
    }

    JsonObject save(RegistryAccess registries) {
        JsonObject o = new JsonObject();
        o.addProperty("player", player.toString());
        o.addProperty("name", name);
        o.add("jokers", new Gson().toJsonTree(jokers));
        JsonArray pokemon = new JsonArray();
        for (Pokemon p : team) pokemon.add(p.saveToJSON(registries, new JsonObject()));
        o.add("team", pokemon);
        o.add("missed", GameManager.ids(missed));
        o.addProperty("goodGuesses", goodGuesses);
        return o;
    }

    static Lane load(int index, JsonObject o, RegistryAccess registries) {
        Lane lane = new Lane(index, UUID.fromString(o.get("player").getAsString()), o.get("name").getAsString());
        lane.jokers.clear();
        lane.jokers.addAll(List.of(new Gson().fromJson(o.get("jokers"), Tool[].class)));
        for (JsonElement p : o.getAsJsonArray("team")) {
            lane.team.add(Pokemon.Companion.loadFromJSON(registries, p.getAsJsonObject()));
        }
        lane.missed.addAll(GameManager.species(o.getAsJsonArray("missed")));
        lane.goodGuesses = o.get("goodGuesses").getAsInt();
        return lane;
    }

    void newRound() {
        pick = -1;
        wantsSwap = false;
        locked = trap = -1;
        hurry = 0;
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
