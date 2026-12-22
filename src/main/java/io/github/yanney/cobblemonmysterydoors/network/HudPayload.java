package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Serveur → client : où en est la partie. {@code round} est la manche en cours (0 pour la première, {@code rounds} une fois
 * toutes jouées), {@code ticksLeft} le temps restant de l'étape (-1 : pas de chrono). Le client compte ensuite tout seul.
 */
public record HudPayload(boolean running, int round, int rounds, boolean golden, int ticksLeft, List<Player> players)
        implements CustomPacketPayload {
    /** {@code jokers} : objets du bonus et du malus encore disponibles. */
    public record Player(String name, List<String> jokers) {
        static final StreamCodec<RegistryFriendlyByteBuf, Player> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Player::name,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Player::jokers,
                Player::new);
    }

    public static final Type<HudPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HudPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HudPayload::running,
            ByteBufCodecs.VAR_INT, HudPayload::round,
            ByteBufCodecs.VAR_INT, HudPayload::rounds,
            ByteBufCodecs.BOOL, HudPayload::golden,
            ByteBufCodecs.VAR_INT, HudPayload::ticksLeft,
            Player.CODEC.apply(ByteBufCodecs.list()), HudPayload::players,
            HudPayload::new);

    public static HudPayload none() {
        return new HudPayload(false, 0, 0, false, -1, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
