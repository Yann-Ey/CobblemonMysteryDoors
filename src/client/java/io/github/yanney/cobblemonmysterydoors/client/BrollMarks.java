package io.github.yanney.cobblemonmysterydoors.client;

import io.github.yanney.cobblemonmysterydoors.network.NoticePayload;
import io.github.yanney.cobblemonmysterydoors.network.SignPayload;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.function.BiConsumer;

/** Annonce les grands moments de la partie au mod B-roll, qui les marque pour le montage. Sans lui, il ne se passe rien. */
final class BrollMarks {
    private BrollMarks() {}

    /** Les tours et les manches reviennent sans cesse : seuls les vrais moments se marquent. */
    static void sign(SignPayload sign) {
        switch (key(sign.title())) {
            case "game.cobblemonmysterydoors.title", "swap.cobblemonmysterydoors.done", "arena.cobblemonmysterydoors.title",
                 "end.cobblemonmysterydoors.solo" -> mark(sign.title(), true);
            // « Victoire ! » dépend de qui regarde ; le sous-titre donne le gagnant.
            case "end.cobblemonmysterydoors.victory", "end.cobblemonmysterydoors.defeat" -> mark(sign.subtitle(), true);
            case "arena.cobblemonmysterydoors.battle" -> mark(sign.subtitle(), false);
            case "round.cobblemonmysterydoors.golden" -> mark(sign.title(), false);
            default -> {}
        }
    }

    /** Une porte s'ouvre, ou un joueur sort un bonus ou un malus. */
    static void notice(NoticePayload notice) {
        switch (key(notice.text())) {
            case "open.cobblemonmysterydoors.gem", "open.cobblemonmysterydoors.bonus", "open.cobblemonmysterydoors.trap" -> markPlayer(notice, true);
            case "open.cobblemonmysterydoors.decent", "tool.cobblemonmysterydoors.second_clue", "tool.cobblemonmysterydoors.scent",
                 "tool.cobblemonmysterydoors.second_chance", "tool.cobblemonmysterydoors.lock", "tool.cobblemonmysterydoors.hurry" -> markPlayer(notice, false);
            default -> {}
        }
    }

    private static void markPlayer(NoticePayload notice, boolean big) {
        mark(notice.player() + " : " + notice.text().getString(), big);
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static void mark(Component name, boolean big) {
        mark(name.getString(), big);
    }

    @SuppressWarnings("unchecked")
    private static void mark(String name, boolean big) {
        if (FabricLoader.getInstance().getObjectShare().get("brollstudio:moment") instanceof BiConsumer<?, ?> moment) {
            ((BiConsumer<String, Boolean>) moment).accept(name, big);
        }
    }
}
