package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.api.moves.BenchedMove;
import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.moves.categories.DamageCategories;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Fabrique les Pokémon gagnés, prêts à combattre : bonnes attaques en place, toutes les autres en réserve. */
public final class Rewards {
    private static final List<Stats> PERMANENT = List.of(Stats.HP, Stats.ATTACK, Stats.DEFENCE,
            Stats.SPECIAL_ATTACK, Stats.SPECIAL_DEFENCE, Stats.SPEED);
    private static final int PERFECT_IV = 31;
    /** Une attaque du type du Pokémon frappe 1,5 fois plus fort. */
    private static final double SAME_TYPE = 1.5;
    /** Attaques puissantes mais injouables : le Pokémon meurt, dort, se fige ou attend un tour. */
    private static final Set<String> CLUMSY = Set.of("explosion", "selfdestruct", "mistyexplosion", "memento", "finalgambit",
            "dreameater", "focuspunch", "lastresort", "belch", "synchronoise", "steelroller", "spitup", "futuresight", "doomdesire",
            "hyperbeam", "gigaimpact", "blastburn", "hydrocannon", "frenzyplant", "rockwrecker", "roaroftime", "prismaticlaser",
            "eternabeam", "meteorassault", "solarbeam", "solarblade", "skyattack", "skullbash", "razorwind", "dig", "fly", "dive",
            "bounce", "freezeshock", "iceburn", "geomancy", "shadowforce", "phantomforce", "skydrop", "fakeout", "firstimpression",
            "snore", "mindblown", "steelbeam", "chloroblast", "burnup", "doubleshock", "naturalgift", "fling");

    private Rewards() {}

    public static Pokemon create(Species species, boolean bonus) {
        Pokemon p = species.create(DoorsConfig.get().game.level);
        p.setShiny(bonus);
        if (bonus) for (Stats s : PERMANENT) p.setIV(s, PERFECT_IV);
        chooseMoves(p);
        p.heal();
        return p;
    }

    private static void chooseMoves(Pokemon p) {
        Map<String, MoveTemplate> known = new LinkedHashMap<>();
        var learnset = p.getForm().getMoves();
        for (MoveTemplate m : learnset.getLevelUpMovesUpTo(p.getLevel())) known.put(m.getName(), m);
        for (MoveTemplate m : learnset.getTmMoves()) known.put(m.getName(), m);
        for (MoveTemplate m : learnset.getTutorMoves()) known.put(m.getName(), m);

        List<MoveTemplate> attacks = new ArrayList<>(known.values());
        attacks.removeIf(m -> m.getPower() < 40 || CLUMSY.contains(m.getName()));
        attacks.sort(java.util.Comparator.comparingDouble((MoveTemplate m) -> value(p, m)).reversed());
        List<MoveTemplate> chosen = new ArrayList<>();
        Set<ElementalType> types = new HashSet<>();
        // Quatre types différents : le plus de couverture possible.
        for (MoveTemplate m : attacks) if (chosen.size() < 4 && types.add(m.getElementalType())) chosen.add(m);
        for (MoveTemplate m : attacks) if (chosen.size() < 4 && !chosen.contains(m)) chosen.add(m);
        // Trop peu d'attaques (Chrysacier, Métamorph) : on garde aussi celles données par Cobblemon.
        for (var m : p.getMoveSet().getMoves()) if (chosen.size() < 4 && !chosen.contains(m.getTemplate())) chosen.add(m.getTemplate());
        if (chosen.isEmpty()) return;

        p.getMoveSet().clear();
        for (int i = 0; i < chosen.size(); i++) p.getMoveSet().setMove(i, chosen.get(i).create());
        p.getBenchedMoves().clear();
        for (MoveTemplate m : known.values()) if (!chosen.contains(m)) p.getBenchedMoves().add(new BenchedMove(m, 0));
    }

    private static double value(Pokemon p, MoveTemplate m) {
        boolean physical = m.getDamageCategory() == DamageCategories.INSTANCE.getPHYSICAL();
        double v = m.getPower() * p.getStat(physical ? Stats.ATTACK : Stats.SPECIAL_ATTACK);
        // Cobblemon note -1 la précision des attaques qui ne ratent jamais.
        if (m.getAccuracy() > 0) v *= m.getAccuracy() / 100;
        for (ElementalType t : p.getTypes()) if (t == m.getElementalType()) return v * SAME_TYPE;
        return v;
    }
}
