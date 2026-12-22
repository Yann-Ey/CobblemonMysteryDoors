package io.github.yanney.cobblemonmysterydoors.clue;

import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.game.Say;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Les types d'indices. La difficulté range les manches : les plus faciles d'abord. */
public enum Clue {
    EMOJI(1), EYES(1), TRAINER(1), INVERTED(1),
    DEX(2), TAIL(2), SHADOW(2), SHINY(2), MOVESET(2), LANGUAGE(2), CATEGORY(2), MUSIC(2),
    LOOT(3), CRY(3), MOVE(3), FEET(3), ABILITY(3), NUMBER(3);

    public final int difficulty;

    Clue(int difficulty) {
        this.difficulty = difficulty;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean enabled() {
        return DoorsConfig.get().clueEnabled(id());
    }

    public Component title() {
        return Say.t("clue." + id());
    }

    /** L'indice s'écoute : il est joué tout seul, et le joueur peut le relancer. */
    public boolean sound() {
        return this == CRY || this == MUSIC;
    }

    /** L'indice est une image ou un son fabriqué par le jeu du joueur : il lui faut l'espèce. */
    public boolean needsSpecies() {
        return this == EYES || this == TAIL || this == FEET || this == SHADOW || this == CRY
                || this == SHINY || this == INVERTED;
    }
}
