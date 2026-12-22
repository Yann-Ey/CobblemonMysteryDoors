package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur, depuis l'écran d'une porte : la choisir (avec un nom deviné, ou vide), ou payer un deuxième indice. */
public record PickPayload(int door, boolean secondClue, String guess) implements CustomPacketPayload {
    public static final int MAX_GUESS = 40;
    public static final Type<PickPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("pick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PickPayload::door,
            ByteBufCodecs.BOOL, PickPayload::secondClue,
            ByteBufCodecs.stringUtf8(MAX_GUESS), PickPayload::guess,
            PickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
