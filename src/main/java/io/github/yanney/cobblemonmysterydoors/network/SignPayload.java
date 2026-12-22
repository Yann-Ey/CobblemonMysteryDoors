package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : grande annonce sur une enseigne en bois qui descend du ciel. Zéro tick : l'enseigne remonte. */
public record SignPayload(Component title, Component subtitle, int ticks) implements CustomPacketPayload {
    public static final Type<SignPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("sign"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SignPayload> CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC, SignPayload::title,
            ComponentSerialization.STREAM_CODEC, SignPayload::subtitle,
            ByteBufCodecs.VAR_INT, SignPayload::ticks,
            SignPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
