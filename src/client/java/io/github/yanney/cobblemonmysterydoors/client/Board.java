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
    /** Les cris ou les musiques du tour s'enchaînent, pour les deux joueurs, une porte après l'autre. */
    private static final int SOUND_START = 60, CRY_INTERVAL = 50, CRY_GLOW = 30, MUSIC_INTERVAL = 260, MUSIC_TICKS = 240;

    private static BoardPayload board = BoardPayload.empty();
    private static int left;
    private static int age;
    private static int crying = -1, cryLeft;
    /** Le joueur a relancé une musique lui-même : les suivantes ne partent plus toutes seules. */
    private static boolean musicByHand;

    private Board() {}

    static BoardPayload get() {
        return board;
    }

    static void receive(BoardPayload payload) {
        BoardPayload.DoorView before = door(board.turn(), 0), now = door(payload, payload.turn(), 0);
        boolean sameClues = before != null && now != null && payload.round() == board.round() && payload.turn() == board.turn()
                && (now.clue().equals(before.clue()) || !payload.thinking());
        if (!sameClues) {
            age = 0;
            ClueImages.clear();
            MusicClip.clear();
            musicByHand = false;
            crying = -1;
        }
        board = payload;
        left = payload.ticksLeft();
        for (int door = 0; played(door) != null; door++) {
            askMusic(played(door).clue());
            played(door).extra().ifPresent(Board::askMusic);
        }
        if (!payload.thinking()) silence();
    }

    /**
     * Les rappels de Cobblemon (starter, sélection de l'équipe, CT apprises) restent en haut à droite, devant la porte 3
     * puis devant les PV adverses et nos notifications : on les retire pendant toute la partie.
     */
    private static void hideReminders() {
        CobblemonClient.INSTANCE.setCheckedStarterScreen(true);
        Minecraft.getInstance().getToasts().clear();
    }

    static void tick() {
        if (GameHud.running()) hideReminders();
        if (board.lanes().isEmpty()) return;
        if (left > 0) left--;
        if (cryLeft > 0 && --cryLeft == 0) silence();
        MusicClip.tick();
        age++;
        if (!board.thinking() || age < SOUND_START || played(0) == null) return;
        Clue type = played(0).clue().type();
        int interval = type == Clue.CRY ? CRY_INTERVAL : MUSIC_INTERVAL;
        if (!type.sound() || type == Clue.MUSIC && musicByHand || (age - SOUND_START) % interval != 0) return;
        int door = (age - SOUND_START) / interval;
        if (played(door) != null) play(door, played(door).clue());
    }

    private static void askMusic(ClueView clue) {
        if (clue.type() == Clue.MUSIC) MusicClip.request(clue.keys().get(0));
    }

    private static void silence() {
        crying = -1;
        cryLeft = 0;
        MusicClip.stop();
    }

    /** Une de mes portes, ou null (spectateur, pas encore mon tour, pas de partie). */
    static BoardPayload.DoorView mine(int door) {
        return door(board.lane(), door);
    }

    /** Une porte de celui qui joue. */
    private static BoardPayload.DoorView played(int door) {
        return door(board.turn(), door);
    }

    private static BoardPayload.DoorView door(int lane, int door) {
        return door(board, lane, door);
    }

    private static BoardPayload.DoorView door(BoardPayload board, int lane, int door) {
        for (BoardPayload.LaneView l : board.lanes()) {
            if (l.index() == lane && door >= 0 && door < l.doors().size()) return l.doors().get(door);
        }
        return null;
    }

    /** Part du temps de réflexion écoulée pour cette allée ; 1 dès que son choix est fait. */
    static float progress(int lane) {
        return lane != board.turn() || !board.thinking() || board.ticksTotal() == 0 ? 1f : 1f - left / (float) board.ticksTotal();
    }

    /** Temps qu'il reste pour choisir. */
    static int secondsLeft() {
        return left / 20;
    }

    static boolean crying(int lane, int door) {
        return lane == board.turn() && door == crying;
    }

    /** Bouton « réécouter ». */
    static void replay(int door, ClueView clue) {
        musicByHand = true;
        play(door, clue);
    }

    private static void play(int door, ClueView clue) {
        silence();
        if (clue.type() == Clue.MUSIC) {
            if (!MusicClip.play(clue.keys().get(0))) return;
            crying = door;
            cryLeft = MUSIC_TICKS;
            return;
        }
        ResourceLocation species = ResourceLocation.parse(clue.species());
        SoundEvent sound = SoundEvent.createVariableRangeEvent(species.withPath("pokemon." + species.getPath() + ".cry"));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f, 1f));
        crying = door;
        cryLeft = CRY_GLOW;
    }
}
