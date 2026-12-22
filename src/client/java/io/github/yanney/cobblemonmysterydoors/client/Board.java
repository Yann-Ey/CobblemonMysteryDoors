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
    /** Les cris ou les musiques de la manche s'enchaînent, une porte après l'autre. */
    private static final int SOUND_START = 60, CRY_INTERVAL = 50, CRY_GLOW = 30, MUSIC_INTERVAL = 260, MUSIC_TICKS = 240;

    private static BoardPayload board = BoardPayload.empty();
    private static int left, mine;
    private static int age;
    private static int crying = -1, cryLeft;
    /** Le joueur a relancé une musique lui-même : les suivantes ne partent plus toutes seules. */
    private static boolean musicByHand;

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
            MusicClip.clear();
            musicByHand = false;
            crying = -1;
        }
        board = payload;
        left = payload.ticksLeft();
        mine = payload.myTicks();
        for (int door = 0; mine(door) != null; door++) {
            askMusic(mine(door).clue());
            mine(door).extra().ifPresent(Board::askMusic);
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
        if (mine > 0) mine--;
        if (cryLeft > 0 && --cryLeft == 0) silence();
        MusicClip.tick();
        age++;
        if (!board.thinking() || age < SOUND_START || mine(0) == null) return;
        Clue type = mine(0).clue().type();
        int interval = type == Clue.CRY ? CRY_INTERVAL : MUSIC_INTERVAL;
        if (!type.sound() || type == Clue.MUSIC && musicByHand || (age - SOUND_START) % interval != 0) return;
        int door = (age - SOUND_START) / interval;
        if (mine(door) != null) play(door, mine(door).clue());
    }

    private static void askMusic(ClueView clue) {
        if (clue.type() == Clue.MUSIC) MusicClip.request(clue.keys().get(0));
    }

    private static void silence() {
        crying = -1;
        cryLeft = 0;
        MusicClip.stop();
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

    /** Temps qu'il me reste pour choisir. */
    static int secondsLeft() {
        return mine / 20;
    }

    static boolean crying(int lane, int door) {
        return lane == board.lane() && door == crying;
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
