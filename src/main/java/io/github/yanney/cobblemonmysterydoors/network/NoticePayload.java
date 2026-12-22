package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : une notification en deux ou trois mots. {@code player} ajoute la tête d'un joueur et {@code item}
 * l'icône d'un objet ; vides, ils ne s'affichent pas.
 */
public record NoticePayload(String player, String item, Component text, int ticks) implements CustomPacketPayload {
    public static final Type<NoticePayload> TYPE = new Type<>(CobblemonMysteryDoors.id("notice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NoticePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, NoticePayload::player,
            ByteBufCodecs.STRING_UTF8, NoticePayload::item,
            ComponentSerialization.STREAM_CODEC, NoticePayload::text,
            ByteBufCodecs.VAR_INT, NoticePayload::ticks,
            NoticePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
