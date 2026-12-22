package io.github.yanney.cobblemonmysterydoors.network;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.Optional;

/**
 * Serveur → client : les portes de la manche, telles que ce joueur a le droit de les voir. {@code lane} est son allée
 * (-1 pour un spectateur), {@code thinking} dit que le temps de réflexion court,
 * {@code picking} dit s'il peut encore choisir. {@code myTicks} est le temps de ce joueur,
 * plus court que {@code ticksLeft} si l'adversaire l'a pressé. Une liste d'allées vide efface tout.
 */
public record BoardPayload(int round, BlockPos origin, int lane, boolean thinking, boolean picking, boolean bet, boolean secondClue,
                           int ticksLeft, int ticksTotal, int myTicks, List<LaneView> lanes) implements CustomPacketPayload {
    /** Marques d'une porte : aucune, fermée à clé par l'adversaire, piège révélé par le flair. */
    public static final int PLAIN = 0, LOCKED = 1, TRAP = 2;

    /** {@code label} : nom du Pokémon, vide tant que la porte est fermée. */
    public record DoorView(ClueView clue, Optional<ClueView> extra, boolean open, boolean chosen, int mark, Component label) {
        static final StreamCodec<RegistryFriendlyByteBuf, DoorView> CODEC = StreamCodec.composite(
                ClueView.CODEC, DoorView::clue,
                ClueView.CODEC.apply(ByteBufCodecs::optional), DoorView::extra,
                ByteBufCodecs.BOOL, DoorView::open,
                ByteBufCodecs.BOOL, DoorView::chosen,
                ByteBufCodecs.VAR_INT, DoorView::mark,
                ComponentSerialization.STREAM_CODEC, DoorView::label,
                DoorView::new);
    }

    public record LaneView(int index, List<DoorView> doors) {
        static final StreamCodec<RegistryFriendlyByteBuf, LaneView> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LaneView::index,
                DoorView.CODEC.apply(ByteBufCodecs.list()), LaneView::doors,
                LaneView::new);
    }

    public static final Type<BoardPayload> TYPE = new Type<>(CobblemonMysteryDoors.id("board"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BoardPayload> CODEC = new StreamCodec<>() {
        private final StreamCodec<RegistryFriendlyByteBuf, List<LaneView>> lanes = LaneView.CODEC.apply(ByteBufCodecs.list());

        @Override
        public BoardPayload decode(RegistryFriendlyByteBuf buf) {
            return new BoardPayload(buf.readVarInt(), buf.readBlockPos(), buf.readInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                    buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), lanes.decode(buf));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BoardPayload b) {
            buf.writeVarInt(b.round);
            buf.writeBlockPos(b.origin);
            buf.writeInt(b.lane);
            buf.writeBoolean(b.thinking);
            buf.writeBoolean(b.picking);
            buf.writeBoolean(b.bet);
            buf.writeBoolean(b.secondClue);
            buf.writeVarInt(b.ticksLeft);
            buf.writeVarInt(b.ticksTotal);
            buf.writeVarInt(b.myTicks);
            lanes.encode(buf, b.lanes);
        }
    };

    public static BoardPayload empty() {
        return new BoardPayload(0, BlockPos.ZERO, -1, false, false, false, false, 0, 0, 0, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
