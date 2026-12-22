package io.github.yanney.cobblemonmysterydoors.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Dernières portes reçues du serveur, chrono local et cris. */
final class Board {
    /** Les cris de la manche s'enchaînent, une porte après l'autre. */
    private static final int CRY_START = 60, CRY_INTERVAL = 50, CRY_GLOW = 30;

    private static BoardPayload board = BoardPayload.empty();
    private static int left;
    private static int age;
    /** Vrai dès la première manche : le combat final n'envoie plus de portes mais fait partie du jeu. */
    private static boolean played;
    private static int crying = -1, cryLeft;

    private Board() {}

    static BoardPayload get() {
        return board;
    }

    static void receive(BoardPayload payload) {
        boolean sameClues = !payload.lanes().isEmpty() && !board.lanes().isEmpty() && payload.round() == board.round()
                && payload.lanes().get(0).doors().get(0).clue().equals(board.lanes().get(0).doors().get(0).clue());
        if (!sameClues) {
            age = 0;
            ClueImages.clear();
        }
        board = payload;
        if (!payload.lanes().isEmpty()) played = true;
        left = payload.ticksLeft();
    }

    /**
     * Les rappels de Cobblemon (starter, sélection de l'équipe, CT apprises) restent en haut à droite, devant la porte 3
     * puis devant les PV adverses : on les retire pendant les manches et le combat.
     */
    private static void hideReminders() {
        CobblemonClient.INSTANCE.setCheckedStarterScreen(true);
        Minecraft.getInstance().getToasts().clear();
    }

    static void tick() {
        if (played && (!board.lanes().isEmpty() || CobblemonClient.INSTANCE.getBattle() != null)) hideReminders();
        if (board.lanes().isEmpty()) return;
        if (left > 0) left--;
        if (cryLeft > 0 && --cryLeft == 0) crying = -1;
        age++;
        if (board.thinking() && age >= CRY_START && (age - CRY_START) % CRY_INTERVAL == 0) {
            int door = (age - CRY_START) / CRY_INTERVAL;
            BoardPayload.DoorView d = mine(door);
            if (d != null && d.clue().type() == Clue.CRY) cry(door, d.clue());
        }
    }

    /** Une de mes portes, ou null (spectateur, pas de partie). */
    static BoardPayload.DoorView mine(int door) {
        for (BoardPayload.LaneView l : board.lanes()) {
            if (l.index() == board.lane() && door >= 0 && door < l.doors().size()) return l.doors().get(door);
        }
        return null;
    }

    /** Part du temps de réflexion écoulée ; 1 dès que les choix sont faits. */
    static float progress() {
        return !board.thinking() || board.ticksTotal() == 0 ? 1f : 1f - left / (float) board.ticksTotal();
    }

    static int secondsLeft() {
        return left / 20;
    }

    static boolean crying(int lane, int door) {
        return lane == board.lane() && door == crying;
    }

    static void cry(int door, ClueView clue) {
        ResourceLocation species = ResourceLocation.parse(clue.species());
        SoundEvent sound = SoundEvent.createVariableRangeEvent(species.withPath("pokemon." + species.getPath() + ".cry"));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f, 1f));
        crying = door;
        cryLeft = CRY_GLOW;
    }
}
