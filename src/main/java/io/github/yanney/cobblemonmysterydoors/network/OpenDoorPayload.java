package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : ouvre l'écran de choix pour cette porte. */
public record OpenDoorPayload(int door) implements CustomPacketPayload {
    public static final Type<OpenDoorPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("open_door"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenDoorPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenDoorPayload::door, OpenDoorPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
