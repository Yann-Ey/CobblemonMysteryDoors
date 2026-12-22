package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.Musics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : le fichier .ogg demandé avec {@link MusicRequestPayload}. */
public record MusicPayload(String token, byte[] data) implements CustomPacketPayload {
    public static final Type<MusicPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("music"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MusicPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MusicRequestPayload.MAX_TOKEN), MusicPayload::token,
            ByteBufCodecs.byteArray(Musics.MAX_BYTES), MusicPayload::data,
            MusicPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
