package io.github.yanney.cobblemonmysterydoors.clue;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * Un indice prêt à afficher : espèce (vide sauf si le joueur doit dessiner ou jouer un son), clés (emojis ou objets)
 * et lignes de texte.
 */
public record ClueView(Clue type, String species, List<String> keys, List<Component> lines) {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> STRINGS =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast();

    public static final StreamCodec<RegistryFriendlyByteBuf, ClueView> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Clue.values()[i], Clue::ordinal), ClueView::type,
            ByteBufCodecs.STRING_UTF8, ClueView::species,
            STRINGS, ClueView::keys,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), ClueView::lines,
            ClueView::new);
}
