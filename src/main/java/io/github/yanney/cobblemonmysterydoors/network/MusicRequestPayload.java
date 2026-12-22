package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : envoie-moi la musique de cet indice. */
public record MusicRequestPayload(String token) implements CustomPacketPayload {
    static final int MAX_TOKEN = 36;
    public static final Type<MusicRequestPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("music_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MusicRequestPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_TOKEN), MusicRequestPayload::token, MusicRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
