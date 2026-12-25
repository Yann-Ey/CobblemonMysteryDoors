package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.CobblemonItems;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueData;
import io.github.yanney.cobblemonmysterydoors.clue.Musics;
import io.github.yanney.cobblemonmysterydoors.clue.FrenchNames;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import io.github.yanney.cobblemonmysterydoors.network.DoorsNetworking;
import io.github.yanney.cobblemonmysterydoors.network.HudPayload;
import io.github.yanney.cobblemonmysterydoors.network.OpenDoorPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Une partie : construction du plateau, manches, préparation, stade.
 * Dans une manche on joue l'un après l'autre : réflexion, ouverture, résultat, pendant que l'autre regarde. Une fois les deux
 * tours finis vient la fenêtre d'échange. Le premier à jouer change à chaque manche.
 * À un seul joueur, la partie s'arrête après la préparation : c'est le mode d'essai.
 */
public final class GameManager {
    public enum Phase { NONE, BUILD, INTRO, THINK, OPEN, RESULT, SWAP, SWAPPED, PREP, STADIUM }

    private static final int INTRO_TICKS = 120;
    /** Les notifications d'aide restent plus longtemps que les autres. */
    private static final int HELP_TICKS = 300;
    /** Une porte s'ouvre toutes les 2,5 s : les deux refusées, puis la choisie. */
    private static final int OPEN_INTERVAL = 50;
    private static final int STEP_TICKS = 5;
    /** Résultat plus court quand plus personne ne peut utiliser de seconde chance. */
    private static final int SHORT_RESULT_TICKS = 100;
    private static final Gson GSON = new Gson();

    /** D'où vient un joueur, pour l'y ramener. */
    private record Origin(ResourceKey<Level> level, Vec3 at, GameType mode) {}

    private static MinecraftServer server;
    private static Phase phase = Phase.NONE;
    private static int left, total;
    private static int round;
    /** Tour en cours dans la manche : 0 pour le premier joueur, 1 pour le second. */
    private static int turn;
    private static List<Clue> clues = List.of();
    private static final List<Lane> LANES = new ArrayList<>();
    private static final Set<Species> USED = new HashSet<>();
    private static final Map<UUID, Origin> ORIGINS = new HashMap<>();
    private static Random random = new Random();
    private static Long forcedSeed;
    private static UUID lastWinner;
    private static boolean lastFinished;
    private static boolean arenaPrepared;
    /** Partie coupée puis reprise : true si elle en était à la préparation ou au stade, null si ce n'est pas une reprise. */
    private static Boolean resumedAtPrep;

    private GameManager() {}

    // ---------------------------------------------------------------- état

    public static Phase phase() {
        return phase;
    }

    public static boolean running() {
        return phase != Phase.NONE;
    }

    public static int round() {
        return round;
    }

    public static int secondsLeft() {
        return Math.max(0, left / 20);
    }

    /** Temps restant, au plus, avant l'entrée au stade. */
    static int secondsToStadium() {
        return secondsLeft() + (phase == Phase.PREP ? 0 : DoorsConfig.get().game.prepSeconds);
    }

    public static List<Lane> lanes() {
        return List.copyOf(LANES);
    }

    /** Vainqueur de la dernière partie finie, null si elle s'est jouée seul. */
    public static UUID lastWinner() {
        return lastWinner;
    }

    public static boolean lastFinished() {
        return lastFinished;
    }

    public static Lane lane(ServerPlayer p) {
        for (Lane l : LANES) if (l.player.equals(p.getUUID())) return l;
        return null;
    }

    /** Le joueur dont c'est le tour. */
    public static Lane active() {
        return LANES.get((Math.max(0, round) + turn) % LANES.size());
    }

    private static boolean myTurn(Lane l) {
        return l != null && l == active();
    }

    public static boolean playing(ServerPlayer p) {
        return running() && lane(p) != null;
    }

    static ServerPlayer online(int lane) {
        return lane < LANES.size() ? server.getPlayerList().getPlayer(LANES.get(lane).player) : null;
    }

    private static ServerLevel level() {
        return server.overworld();
    }

    private static DoorsConfig.DoorSettings cfg() {
        return DoorsConfig.get().doors;
    }

    private static boolean golden() {
        return cfg().goldenDoor && round == clues.size() - 1;
    }

    /** La prochaine partie utilisera cette graine (indices et Pokémon identiques). */
    public static void forceSeed(Long seed) {
        forcedSeed = seed;
    }

    // ---------------------------------------------------------------- début

    /** Lance une partie avec un ou deux joueurs. */
    public static boolean start(MinecraftServer srv, List<ServerPlayer> players) {
        stop(srv);
        if (players.isEmpty() || players.size() > Plateau.LANES) return false;
        server = srv;
        long seed = forcedSeed != null ? forcedSeed : new Random().nextLong();
        random = new Random(seed);
        USED.clear();
        lastWinner = null;
        lastFinished = false;
        round = -1;
        turn = 0;
        Musics.reload();
        clues = SpeciesPool.drawClues(cfg().rounds, cfg().goldenDoor, players.size(), random);
        for (ServerPlayer p : players) {
            Lane lane = new Lane(LANES.size(), p.getUUID(), p.getGameProfile().getName());
            lane.drawJokers(players.size() > 1, random);
            LANES.add(lane);
            ORIGINS.put(p.getUUID(), new Origin(p.level().dimension(), p.position(), p.gameMode.getGameModeForPlayer()));
            Parties.stopBattle(p);
            Parties.storeAway(p);
        }
        Plateau.startBuilding(level());
        enter(Phase.BUILD, 0);
        SavedGame.remember(srv);
        save(false);
        CobblemonMysteryDoors.LOGGER.info("Partie lancée : graine {}, indices {}", seed, clues);
        warnIfArenaMissing();
        return true;
    }

    private static void warnIfArenaMissing() {
        if (LANES.size() < 2 || !ArenaStructure.missing(server) || DoorsConfig.get().game.arenaSet) return;
        Component msg = Say.t("arena.missing", ArenaStructure.file().getParent().toAbsolutePath().normalize().toString())
                .copy().withStyle(ChatFormatting.RED);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.hasPermissions(2)) p.sendSystemMessage(msg);
    }

    private static void enter(Phase next, int ticks) {
        phase = next;
        left = total = ticks;
        sendHud();
        sendBoards();
    }

    /** Met un joueur à sa place : face aux portes en jeu, celui qui regarde un peu en retrait. */
    private static void seat(ServerPlayer p, Lane lane) {
        Vec3 at = Plateau.stand(active().index, myTurn(lane));
        p.stopRiding();
        p.teleportTo(level(), at.x, at.y, at.z, 0f, -9f);
        p.setGameMode(GameType.ADVENTURE);
        p.getFoodData().eat(20, 1f);
        p.setHealth(p.getMaxHealth());
        tools(p, lane);
    }

    private static void tools(ServerPlayer p, Lane lane) {
        Set<Tool> tools = EnumSet.noneOf(Tool.class);
        if (phase == Phase.PREP) {
            if (!lane.ready) tools.add(Tool.READY);
        } else if (phase != Phase.STADIUM) {
            tools.add(Tool.KEY);
            tools.addAll(lane.jokers);
        }
        Tool.give(p, tools);
    }

    private static void refreshTools() {
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p != null) tools(p, l);
        }
    }

    // ---------------------------------------------------------------- déroulement

    public static void tick(MinecraftServer srv) {
        if (phase == Phase.NONE) return;
        if (SavedGame.paused()) {
            if (SavedGame.everyoneBack(srv)) resume(srv);
            return;
        }
        if (phase == Phase.BUILD) {
            Plateau.tickBuilding(level());
            if (Plateau.building()) return;
            if (resumedAtPrep == null) intro();
            else continueGame();
            return;
        }
        if (phase == Phase.STADIUM) {
            FinalBattle.tick(srv);
            return;
        }
        // Dès la dernière manche : si les deux joueurs sont prêts tout de suite, le stade est déjà posé.
        if (!arenaPrepared && LANES.size() == 2 && (phase == Phase.PREP || round >= clues.size() - 1)) {
            arenaPrepared = ArenaStructure.startWhenLoaded(server);
        }
        if (phase == Phase.OPEN) tickOpening(total - left);
        if (phase == Phase.THINK && left <= 100 && left % 20 == 0) Say.soundAll(srv, SoundEvents.NOTE_BLOCK_HAT, 1.5f);
        if (left-- > 0) return;
        switch (phase) {
            case INTRO -> newRound();
            case THINK -> endThinking();
            case OPEN -> result();
            case RESULT -> endTurn();
            case SWAP -> endSwap();
            case SWAPPED -> endRound();
            case PREP -> endPreparation();
            default -> {}
        }
    }

    /** Passe tout de suite à l'étape suivante. */
    public static boolean skip() {
        if (phase == Phase.NONE || phase == Phase.BUILD || phase == Phase.OPEN || phase == Phase.STADIUM) return false;
        left = 0;
        return true;
    }

    private static void intro() {
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p != null) seat(p, l);
        }
        Say.titleAll(server, Say.t("game.title").copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Say.t("game.subtitle", clues.size()));
        Say.soundAll(server, SoundEvents.RAID_HORN, 1.3f);
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p == null) continue;
            Say.note(p, Tool.KEY.item(), Say.t("game.rules", Component.keybind("key.use")), HELP_TICKS);
            if (cfg().bet) Say.note(p, Items.NETHER_STAR, Say.t("game.rules_bet"), HELP_TICKS);
            for (Tool joker : l.jokers) {
                Say.note(p, joker.item(), Say.t(Tool.BONUSES.contains(joker) ? "game.your_bonus" : "game.your_malus", joker.title())
                        .copy().withStyle(joker.color()), HELP_TICKS);
            }
        }
        enter(Phase.INTRO, INTRO_TICKS);
    }

    private static void newRound() {
        save(false);
        round++;
        turn = 0;
        deal(clues.get(round));
    }

    private static void deal(Clue wanted) {
        boolean golden = golden();
        Clue clue = SpeciesPool.playable(round, golden, wanted, USED, LANES.size()) ? wanted : Clue.SHADOW;
        Set<Species> heard = new HashSet<>();
        for (Lane l : LANES) {
            l.newRound();
            List<Integer> tiers = new ArrayList<>(List.of(SpeciesPool.GEM, SpeciesPool.DECENT, SpeciesPool.TRAP));
            Collections.shuffle(tiers, random);
            for (int d = 0; d < Plateau.DOORS; d++) {
                Species s = clue == Clue.MUSIC ? SpeciesPool.drawMusic(round, golden, tiers.get(d), USED, heard, random)
                        : SpeciesPool.draw(round, golden, tiers.get(d), clue, USED, random);
                l.doors[d] = new Lane.Door(s, tiers.get(d), ClueData.view(clue, s));
            }
        }
        Plateau.close(level(), golden);
        Say.soundAll(server, golden ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, 1f);
        beginTurn();
    }

    /** Tout le monde devant les portes de celui qui joue. */
    private static void beginTurn() {
        Lane active = active();
        Component clue = Say.t("round.clue", active.doors[0].clue.type().title());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Lane l = lane(p);
            Component who = LANES.size() == 1 ? clue : l == active ? Say.t("turn.mine") : Say.t("turn.other", active.name);
            if (turn > 0) {
                Say.title(p, who.copy().withStyle(l == active ? ChatFormatting.GREEN : ChatFormatting.YELLOW, ChatFormatting.BOLD), clue, 60);
            } else {
                boolean golden = golden();
                Say.title(p, Say.t(golden ? "round.golden" : "round.title", round + 1, clues.size()).copy()
                        .withStyle(golden ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD), who, 60);
            }
        }
        enter(Phase.THINK, cfg().thinkSeconds * 20);
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p != null) seat(p, l);
        }
    }

    /** Rejoue la manche en cours avec cet indice (essais en jeu). */
    public static boolean redeal(Clue clue) {
        if (round < 0 || phase == Phase.PREP || phase == Phase.STADIUM || phase == Phase.NONE) return false;
        turn = 0;
        deal(clue);
        return true;
    }

    /** Trop tard : une porte au hasard, jamais celle fermée à clé. */
    private static void tooLate(Lane l) {
        do l.pick = random.nextInt(Plateau.DOORS);
        while (l.pick == l.locked);
        Say.noteAll(server, l.name, null, Say.t("pick.too_late"));
    }

    private static void endThinking() {
        Lane l = active();
        if (l.pick < 0) tooLate(l);
        for (Lane.Door d : l.doors) d.pokemon = Rewards.create(d.species, d.bonus);
        if (l.locked >= 0) Plateau.bars(level(), l.index, l.locked, false);
        enter(Phase.OPEN, OPEN_INTERVAL * Plateau.DOORS);
    }

    private static void endTurn() {
        if (++turn < LANES.size()) {
            beginTurn();
            return;
        }
        // Les deux ont joué : on reste devant les portes du dernier.
        turn--;
        boolean canSwap = LANES.size() == 2 && LANES.stream().anyMatch(l -> l.jokers.contains(Tool.SWAP));
        if (!canSwap || cfg().swapSeconds == 0) {
            endRound();
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Lane l = lane(p);
            boolean holder = l != null && l.jokers.contains(Tool.SWAP);
            Say.title(p, Say.t("swap.title").copy().withStyle(ChatFormatting.LIGHT_PURPLE), Say.t(holder ? "swap.subtitle" : "swap.threat"), 60);
        }
        Say.soundAll(server, SoundEvents.NOTE_BLOCK_BELL, 0.8f);
        enter(Phase.SWAP, cfg().swapSeconds * 20);
    }

    private static void endSwap() {
        Lane a = LANES.get(0), b = LANES.get(1);
        if (a.wantsSwap == b.wantsSwap) {
            if (a.wantsSwap) Say.noteAll(server, "", Tool.SWAP.item(), Say.t("swap.cancelled"));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) Say.clearTitle(p);
            endRound();
            return;
        }
        Lane.Door kept = a.doors[a.pick];
        a.doors[a.pick] = b.doors[b.pick];
        b.doors[b.pick] = kept;
        for (Lane l : LANES) Plateau.show(level(), l.index, l.pick, l.doors[l.pick].pokemon);
        Say.titleAll(server, Say.t("swap.done").copy().withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                Say.t("swap.by", (a.wantsSwap ? a : b).name));
        Say.soundAll(server, SoundEvents.ENDERMAN_TELEPORT, 1f);
        enter(Phase.SWAPPED, SHORT_RESULT_TICKS);
    }

    /** Porte ouverte à cette étape : les refusées de gauche à droite, puis la choisie. */
    private static int opening(Lane l, int stage) {
        if (stage == Plateau.DOORS - 1) return l.pick;
        for (int d = 0, seen = 0; d < Plateau.DOORS; d++) {
            if (d != l.pick && seen++ == stage) return d;
        }
        throw new IllegalStateException();
    }

    private static void tickOpening(int elapsed) {
        int stage = elapsed / OPEN_INTERVAL, t = elapsed % OPEN_INTERVAL;
        if (stage >= Plateau.DOORS) return;
        Lane l = active();
        int d = opening(l, stage);
        Lane.Door door = l.doors[d];
        if (t == 0) Plateau.show(level(), l.index, d, door.pokemon);
        if (t % STEP_TICKS == 0 && t / STEP_TICKS < Plateau.OPEN_STEPS) Plateau.openStep(level(), l.index, d, t / STEP_TICKS);
        if (t != STEP_TICKS * Plateau.OPEN_STEPS) return;
        door.open = true;
        Plateau.cry(level(), l.index, d);
        if (stage == Plateau.DOORS - 1) reveal(l, door);
        sendBoards();
    }

    private static void reveal(Lane l, Lane.Door door) {
        ServerPlayer p = online(l.index);
        ChatFormatting color = door.bonus ? ChatFormatting.GOLD : door.tier == SpeciesPool.GEM ? ChatFormatting.GREEN
                : door.tier == SpeciesPool.DECENT ? ChatFormatting.YELLOW : ChatFormatting.RED;
        String key = door.bonus ? "open.bonus" : door.tier == SpeciesPool.GEM ? "open.gem"
                : door.tier == SpeciesPool.DECENT ? "open.decent" : "open.trap";
        Say.noteAll(server, l.name, door.bonus ? Items.NETHER_STAR : null,
                Say.t(key, FrenchNames.of(door.species)).copy().withStyle(color));
        if (p == null) return;
        Say.sound(p, door.bonus || door.tier == SpeciesPool.GEM ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE
                : door.tier == SpeciesPool.DECENT ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO, 1f);
    }

    private static void result() {
        Lane l = active();
        boolean chance = l.jokers.contains(Tool.SECOND_CHANCE);
        ServerPlayer p = online(l.index);
        if (chance && p != null) Say.note(p, Tool.SECOND_CHANCE.item(), Say.t("chance.offer"));
        enter(Phase.RESULT, chance ? cfg().resultSeconds * 20 : Math.min(SHORT_RESULT_TICKS, cfg().resultSeconds * 20));
    }

    private static void endRound() {
        for (Lane l : LANES) {
            Lane.Door chosen = l.doors[l.pick];
            l.team.add(chosen.pokemon);
            Species best = null;
            for (Lane.Door d : l.doors) if (best == null || SpeciesPool.total(d.species) > SpeciesPool.total(best)) best = d.species;
            if (best != chosen.species) l.missed.add(best);
            deliver(l);
        }
        if (round + 1 < clues.size()) newRound();
        else prepare(false);
    }

    /** Remet au joueur les Pokémon gagnés qu'il n'a pas encore (il a pu être déconnecté à l'ouverture). */
    private static void deliver(Lane l) {
        ServerPlayer p = online(l.index);
        if (p == null) return;
        for (Pokemon pk : l.team) if (!Parties.has(p, pk)) Parties.of(p).add(pk);
    }

    // ---------------------------------------------------------------- actions des joueurs

    /** Le joueur utilise un outil du jeu (clic droit). */
    static void useTool(ServerPlayer p, Tool tool) {
        Lane l = lane(p);
        if (!running() || l == null) return;
        int door = Plateau.aimed(p, l.index);
        switch (tool) {
            case KEY -> {
                if (phase == Phase.THINK && !myTurn(l)) Say.note(p, tool.item(), Say.t("turn.other", active().name));
                else clickDoor(p);
            }
            case SECOND_CLUE -> {
                if (door < 0) Say.note(p, tool.item(), Say.t("tool.aim"));
                else useSecondClue(p, door);
            }
            case SCENT -> useScent(p);
            case SWAP -> useSwap(p);
            case LOCK -> {
                int target = Plateau.aimed(p, 1 - l.index);
                if (target < 0) Say.note(p, tool.item(), Say.t("tool.aim_opponent"));
                else useLock(p, target);
            }
            case HURRY -> useHurry(p);
            case SECOND_CHANCE -> {
                if (door < 0) Say.note(p, tool.item(), Say.t("tool.aim"));
                else useSecondChance(p, door);
            }
            case READY -> ready(p);
        }
    }

    /** Ouvre l'écran de choix de la porte regardée. */
    static boolean clickDoor(ServerPlayer p) {
        Lane l = lane(p);
        if (phase != Phase.THINK || !myTurn(l) || l.pick >= 0) return false;
        int door = Plateau.aimed(p, l.index);
        if (door < 0) return false;
        if (door == l.locked) {
            Say.note(p, Tool.LOCK.item(), Say.t("lock.closed").copy().withStyle(ChatFormatting.RED));
            return true;
        }
        DoorsNetworking.send(p, new OpenDoorPayload(door));
        return true;
    }

    /** Choix définitif d'une porte, avec un nom deviné (vide = pas de pari). */
    public static boolean pick(ServerPlayer p, int door, String guess) {
        Lane l = lane(p);
        if (phase != Phase.THINK || !myTurn(l) || l.pick >= 0 || door < 0 || door >= Plateau.DOORS || door == l.locked) return false;
        l.pick = door;
        l.doors[door].bonus = cfg().bet && FrenchNames.matches(l.doors[door].species, guess);
        // Compté ici : après un échange forcé, le Pokémon deviné part chez l'adversaire, pas le mérite.
        if (l.doors[door].bonus) l.goodGuesses++;
        Say.noteAll(server, l.name, null, Say.t(guess.isBlank() || !cfg().bet ? "pick.done" : "pick.done_bet"));
        Say.soundAll(server, SoundEvents.UI_BUTTON_CLICK.value(), 0.8f);
        left = 0;
        sendBoards();
        return true;
    }

    /** Montre à ce joueur laquelle de ses trois portes est le piège. */
    public static boolean useScent(ServerPlayer p) {
        Lane l = lane(p);
        if (phase != Phase.THINK || !myTurn(l) || l.pick >= 0 || !l.jokers.contains(Tool.SCENT)) return refuse(p, Tool.SCENT);
        for (int d = 0; d < Plateau.DOORS; d++) if (l.doors[d].tier == SpeciesPool.TRAP) l.trap = d;
        spend(p, l, Tool.SCENT);
        Say.note(p, Tool.SCENT.item(), Say.t("scent.done", l.trap + 1).copy().withStyle(ChatFormatting.GREEN));
        sendBoards();
        return true;
    }

    /** L'adversaire, pendant son tour et avant son choix : la seule cible possible d'un malus de réflexion. */
    private static Lane target(ServerPlayer p, Tool malus) {
        Lane l = lane(p);
        if (phase != Phase.THINK || l == null || myTurn(l) || !l.jokers.contains(malus)) return null;
        return active().pick < 0 ? active() : null;
    }

    /** Ferme à clé une porte de l'adversaire pour la manche. */
    public static boolean useLock(ServerPlayer p, int door) {
        Lane other = target(p, Tool.LOCK);
        if (other == null || door < 0 || door >= Plateau.DOORS) return refuse(p, Tool.LOCK);
        other.locked = door;
        Plateau.bars(level(), other.index, door, true);
        spend(p, lane(p), Tool.LOCK);
        Say.soundAll(server, SoundEvents.IRON_DOOR_CLOSE, 0.7f);
        warn(other, Say.t("lock.title", door + 1), Say.t("malus.by", lane(p).name));
        sendBoards();
        return true;
    }

    /** Ne laisse que quelques secondes à l'adversaire pour choisir. */
    public static boolean useHurry(ServerPlayer p) {
        Lane other = target(p, Tool.HURRY);
        int seconds = DoorsConfig.get().jokers.hurrySeconds;
        if (other == null || left <= seconds * 20) return refuse(p, Tool.HURRY);
        // Les indices qui se précisent avec le temps continuent d'où ils en étaient.
        total = (int) ((long) total * seconds * 20 / left);
        left = seconds * 20;
        spend(p, lane(p), Tool.HURRY);
        warn(other, Say.t("hurry.title", seconds), Say.t("malus.by", lane(p).name));
        sendBoards();
        return true;
    }

    private static void warn(Lane victim, Component title, Component subtitle) {
        ServerPlayer p = online(victim.index);
        if (p == null) return;
        Say.title(p, title.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD), subtitle, 40);
    }

    /** Donne un bonus ou un malus à ce joueur (essais en jeu). */
    public static boolean giveJoker(ServerPlayer p, Tool joker) {
        Lane l = lane(p);
        if (!running() || l == null || !Tool.BONUSES.contains(joker) && !Tool.MALUSES.contains(joker)) return false;
        l.jokers.add(joker);
        if (phase != Phase.BUILD) tools(p, l);
        sendHud();
        sendBoards();
        return true;
    }

    public static boolean useSecondClue(ServerPlayer p, int door) {
        Lane l = lane(p);
        if (phase != Phase.THINK || !myTurn(l) || l.pick >= 0 || door < 0 || door >= Plateau.DOORS
                || !l.jokers.contains(Tool.SECOND_CLUE)) return refuse(p, Tool.SECOND_CLUE);
        Lane.Door d = l.doors[door];
        List<Clue> others = new ArrayList<>();
        for (Clue c : Clue.values()) if (c != d.clue.type() && c.enabled() && ClueData.available(c, d.species)) others.add(c);
        if (others.isEmpty()) others.add(d.clue.type() == Clue.SHADOW ? Clue.DEX : Clue.SHADOW);
        Clue extra = others.get(random.nextInt(others.size()));
        if (!ClueData.available(extra, d.species)) return refuse(p, Tool.SECOND_CLUE);
        d.extra = ClueData.view(extra, d.species);
        spend(p, l, Tool.SECOND_CLUE);
        sendBoards();
        return true;
    }

    public static boolean useSwap(ServerPlayer p) {
        Lane l = lane(p);
        if (phase != Phase.SWAP || l == null || !l.jokers.contains(Tool.SWAP)) return refuse(p, Tool.SWAP);
        l.wantsSwap = true;
        spend(p, l, Tool.SWAP);
        return true;
    }

    /** Remplace le Pokémon choisi par celui d'une autre porte ouverte. */
    public static boolean useSecondChance(ServerPlayer p, int door) {
        Lane l = lane(p);
        if (phase != Phase.RESULT || !myTurn(l) || door < 0 || door >= Plateau.DOORS || door == l.pick
                || !l.jokers.contains(Tool.SECOND_CHANCE)) return refuse(p, Tool.SECOND_CHANCE);
        l.pick = door;
        spend(p, l, Tool.SECOND_CHANCE);
        Plateau.cry(level(), l.index, door);
        Say.noteAll(server, l.name, null, Say.t("chance.done", FrenchNames.of(l.doors[door].species)));
        sendBoards();
        return true;
    }

    private static boolean refuse(ServerPlayer p, Tool tool) {
        Say.note(p, tool.item(), Say.t("tool." + tool.id() + ".when").copy().withStyle(ChatFormatting.RED));
        return false;
    }

    private static void spend(ServerPlayer p, Lane l, Tool joker) {
        l.jokers.remove(joker);
        tools(p, l);
        Say.noteAll(server, l.name, joker.item(), joker.title());
        sendHud();
        Say.soundAll(server, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2f);
    }

    public static boolean ready(ServerPlayer p) {
        Lane l = lane(p);
        if (phase != Phase.PREP || l == null || l.ready) return false;
        l.ready = true;
        tools(p, l);
        Say.noteAll(server, l.name, Tool.READY.item(), Say.t("prep.ready"));
        if (LANES.stream().allMatch(x -> x.ready)) left = Math.min(left, 0);
        return true;
    }

    // ---------------------------------------------------------------- préparation et stade

    private static void prepare(boolean resumed) {
        if (!resumed) save(true);
        enter(Phase.PREP, DoorsConfig.get().game.prepSeconds * 20);
        refreshTools();
        Say.titleAll(server, Say.t("prep.title").copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Say.t("prep.subtitle"));
        prepHelp();
        Say.soundAll(server, SoundEvents.PLAYER_LEVELUP, 0.8f);
        if (!resumed && DoorsConfig.get().game.giveItems) {
            for (Lane l : LANES) {
                ServerPlayer p = online(l.index);
                if (p != null) giveItems(p);
            }
        }
    }

    /** Les touches utiles, telles que chaque joueur les a réglées. */
    private static void prepHelp() {
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p == null) continue;
            Say.note(p, Items.WRITABLE_BOOK, Say.t("prep.moves", Component.keybind("key.cobblemon.summary")), HELP_TICKS);
            Say.note(p, CobblemonItems.POKE_BALL, Say.t("prep.send_out", Component.keybind("key.cobblemon.throwpartypokemon")), HELP_TICKS);
            Say.note(p, CobblemonItems.LEFTOVERS, Say.t("prep.give", Component.keybind("key.sneak"), Component.keybind("key.use")), HELP_TICKS);
            Say.note(p, Tool.READY.item(), Say.t("prep.done", Component.keybind("key.use")), HELP_TICKS);
        }
    }

    private static void giveItems(ServerPlayer p) {
        for (String name : DoorsConfig.get().game.prepItems) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> p.getInventory().placeItemBackInInventory(new ItemStack(i)));
        }
    }

    private static void endPreparation() {
        if (LANES.size() < 2) {
            finish(null);
            return;
        }
        // Un joueur déconnecté : on l'attend, le combat ne peut pas se faire sans lui.
        if (online(0) == null || online(1) == null) {
            left = 20;
            return;
        }
        if (arenaPrepared) ArenaStructure.finishNow();
        else ArenaStructure.prepare(server);
        DoorsConfig.GameSettings cfg = DoorsConfig.get().game;
        ServerLevel level = level();
        Vec3 center = Vec3.atBottomCenterOf(Plateau.origin().above()).add(0, 0, -5);
        if (ArenaStructure.preparedLevel() != null) {
            level = ArenaStructure.preparedLevel();
            center = ArenaStructure.preparedSpawn();
        } else if (cfg.arenaSet) {
            ResourceLocation dim = ResourceLocation.tryParse(cfg.arenaDimension);
            ServerLevel manual = dim == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
            if (manual != null) {
                level = manual;
                center = new Vec3(cfg.arenaX, cfg.arenaY, cfg.arenaZ);
            }
        }
        ArenaStructure.reset();
        arenaPrepared = false;
        enter(Phase.STADIUM, 0);
        refreshTools();
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            deliver(l);
            Parties.stopBattle(p);
            float yaw = l.index == 0 ? -90f : 90f;
            p.stopRiding();
            p.teleportTo(level, center.x + (l.index == 0 ? -4 : 4), center.y, center.z, yaw, 0f);
            p.setYHeadRot(yaw);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() && lane(p) == null) p.teleportTo(level, center.x, center.y + 4, center.z, p.getYRot(), p.getXRot());
        }
        Plateau.clearDisplays(level());
        Say.titleAll(server, Say.t("arena.title").copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD), Say.t("arena.subtitle", cfg.level));
        Say.soundAll(server, SoundEvents.RAID_HORN, 1f);
        FinalBattle.begin();
    }

    // ---------------------------------------------------------------- fin

    /** Fin de partie normale ; null quand on jouait seul. */
    static void finish(UUID winner) {
        lastWinner = winner;
        lastFinished = true;
        if (winner != null) {
            String name = "?";
            for (Lane l : LANES) if (l.player.equals(winner)) name = l.name;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                boolean lost = lane(p) != null && !p.getUUID().equals(winner);
                Say.title(p, Say.t(lost ? "end.defeat" : "end.victory").copy()
                                .withStyle(lost ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Say.t("end.winner", name), 160);
                Say.sound(p, lost ? SoundEvents.WITHER_DEATH : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
            }
            Say.chat(server, Say.t("end.winner", name).copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else {
            Say.titleAll(server, Say.t("end.solo").copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty());
        }
        if (DoorsConfig.get().game.endRecap) recap();
        stop(server);
    }

    private static void recap() {
        for (Lane l : LANES) {
            Say.chat(server, Say.t("recap.player", l.name, l.goodGuesses).copy().withStyle(ChatFormatting.YELLOW));
            Say.chat(server, Say.t("recap.team", names(l.team.stream().map(Pokemon::getSpecies).toList())));
            Say.chat(server, l.missed.isEmpty() ? Say.t("recap.perfect") : Say.t("recap.missed", names(l.missed)));
        }
    }

    private static Component names(List<Species> list) {
        MutableComponent out = Component.empty();
        List<Species> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingInt(SpeciesPool::total).reversed());
        for (int i = 0; i < sorted.size(); i++) out.append(i == 0 ? "" : ", ").append(FrenchNames.of(sorted.get(i)));
        return out.withStyle(ChatFormatting.WHITE);
    }

    /** Arrête tout sans annonce ; la partie ne reviendra pas au prochain lancement du monde. */
    public static void stop(MinecraftServer srv) {
        if (phase == Phase.NONE) return;
        reset(srv);
        SavedGame.delete(srv);
    }

    /** Le monde se ferme : la partie, écrite au début de chaque manche, est gardée pour le prochain lancement. */
    public static void shutdown(MinecraftServer srv) {
        if (phase != Phase.NONE) reset(srv);
    }

    /** Note la partie telle qu'elle est entre deux manches : une manche coupée est rejouée avec d'autres portes. */
    private static void save(boolean prep) {
        JsonObject state = new JsonObject();
        state.addProperty("prep", prep);
        state.addProperty("round", round);
        state.add("clues", GSON.toJsonTree(clues));
        state.add("used", ids(USED));
        JsonArray lanes = new JsonArray();
        for (Lane l : LANES) lanes.add(l.save(server.registryAccess()));
        state.add("lanes", lanes);
        JsonObject origins = new JsonObject();
        ORIGINS.forEach((id, o) -> {
            JsonObject at = new JsonObject();
            at.addProperty("level", o.level.location().toString());
            at.addProperty("x", o.at.x);
            at.addProperty("y", o.at.y);
            at.addProperty("z", o.at.z);
            at.addProperty("mode", o.mode.getName());
            origins.add(id.toString(), at);
        });
        state.add("origins", origins);
        SavedGame.write(server, state);
    }

    static JsonArray ids(Collection<Species> species) {
        JsonArray list = new JsonArray();
        for (Species s : species) list.add(s.getResourceIdentifier().toString());
        return list;
    }

    static List<Species> species(JsonArray ids) {
        List<Species> list = new ArrayList<>();
        for (JsonElement id : ids) {
            Species s = PokemonSpecies.getByIdentifier(ResourceLocation.parse(id.getAsString()));
            if (s != null) list.add(s);
        }
        return list;
    }

    /** Au lancement du monde : retrouve la partie coupée, en pause jusqu'au retour des joueurs. */
    public static void restore(MinecraftServer srv) {
        JsonObject state = SavedGame.read(srv);
        if (state == null) return;
        server = srv;
        random = new Random();
        lastWinner = null;
        lastFinished = false;
        Musics.reload();
        resumedAtPrep = state.get("prep").getAsBoolean();
        round = state.get("round").getAsInt();
        turn = 0;
        clues = List.of(GSON.fromJson(state.get("clues"), Clue[].class));
        USED.clear();
        USED.addAll(species(state.getAsJsonArray("used")));
        for (JsonElement l : state.getAsJsonArray("lanes")) LANES.add(Lane.load(LANES.size(), l.getAsJsonObject(), srv.registryAccess()));
        ORIGINS.clear();
        state.getAsJsonObject("origins").entrySet().forEach(e -> {
            JsonObject at = e.getValue().getAsJsonObject();
            ORIGINS.put(UUID.fromString(e.getKey()), new Origin(
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(at.get("level").getAsString())),
                    new Vec3(at.get("x").getAsDouble(), at.get("y").getAsDouble(), at.get("z").getAsDouble()),
                    GameType.byName(at.get("mode").getAsString())));
        });
        phase = Phase.BUILD;
        CobblemonMysteryDoors.LOGGER.info("Partie en cours retrouvée, manche {}, en attente des joueurs", round + 2);
    }

    /** Repart sans attendre les absents ; false si aucune partie n'est en pause. */
    public static boolean resume(MinecraftServer srv) {
        if (!running() || !SavedGame.unpause(srv)) return false;
        Plateau.startBuilding(level());
        return true;
    }

    /** Le plateau est prêt : rejoue la manche coupée, ou revient à la préparation. */
    private static void continueGame() {
        boolean prep = resumedAtPrep;
        resumedAtPrep = null;
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            if (p == null) continue;
            seat(p, l);
            deliver(l);
        }
        if (prep) prepare(true);
        else newRound();
    }

    /** Vide la partie et rend aux joueurs leur mode de jeu (et leur place, s'ils étaient sur le plateau). */
    private static void reset(MinecraftServer srv) {
        boolean onPlateau = phase != Phase.STADIUM && phase != Phase.BUILD;
        phase = Phase.NONE;
        SavedGame.clear();
        resumedAtPrep = null;
        arenaPrepared = false;
        ArenaStructure.cancelLoading();
        Plateau.stopBuilding();
        Plateau.clearDisplays(level());
        FinalBattle.reset();
        for (Lane l : LANES) {
            ServerPlayer p = online(l.index);
            // Un joueur absent est remis en place à son retour (voir join).
            if (p != null) restore(p, onPlateau);
        }
        LANES.clear();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            DoorsNetworking.send(p, BoardPayload.empty());
            DoorsNetworking.send(p, HudPayload.none());
        }
    }

    private static void restore(ServerPlayer p, boolean goBack) {
        Tool.give(p, EnumSet.noneOf(Tool.class));
        Origin o = ORIGINS.remove(p.getUUID());
        if (o == null) return;
        p.setGameMode(o.mode);
        ServerLevel level = p.getServer().getLevel(o.level);
        if (goBack && level != null) {
            p.stopRiding();
            p.teleportTo(level, o.at.x, o.at.y, o.at.z, p.getYRot(), 0f);
        }
    }

    // ---------------------------------------------------------------- connexions et affichage

    static void join(ServerPlayer p) {
        if (!running()) {
            restore(p, true);
            return;
        }
        Lane l = lane(p);
        if (l != null && phase != Phase.BUILD && phase != Phase.STADIUM) {
            seat(p, l);
            deliver(l);
        } else if (l == null && ORIGINS.containsKey(p.getUUID())) {
            restore(p, true);
        }
        DoorsNetworking.send(p, hud());
        DoorsNetworking.send(p, board(p));
    }

    private static void sendHud() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) DoorsNetworking.send(p, hud());
    }

    private static HudPayload hud() {
        boolean timed = phase == Phase.THINK || phase == Phase.SWAP || phase == Phase.RESULT || phase == Phase.PREP;
        List<HudPayload.Player> players = new ArrayList<>();
        for (Lane l : LANES) {
            // Plus rien à jouer pendant la préparation et le combat.
            List<String> jokers = phase == Phase.PREP || phase == Phase.STADIUM ? List.of()
                    : l.jokers.stream().sorted().map(t -> Say.id(t.item())).toList();
            players.add(new HudPayload.Player(l.name, jokers));
        }
        int current = phase == Phase.PREP || phase == Phase.STADIUM ? clues.size() : Math.max(0, round);
        return new HudPayload(true, current, clues.size(), cfg().goldenDoor, timed ? Math.max(0, left) : -1, players);
    }

    private static void sendBoards() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) DoorsNetworking.send(p, board(p));
    }

    /** Ce que ce joueur a le droit de voir : les portes de celui qui n'a pas encore joué, le choix adverse, les deuxièmes indices et le flair restent secrets. */
    public static BoardPayload board(ServerPlayer p) {
        if (round < 0 || phase.ordinal() < Phase.THINK.ordinal() || phase.ordinal() > Phase.SWAPPED.ordinal()) return BoardPayload.empty();
        Lane mine = lane(p);
        List<BoardPayload.LaneView> lanes = new ArrayList<>();
        for (Lane l : LANES) {
            if (turn == 0 && !myTurn(l)) continue;
            List<BoardPayload.DoorView> doors = new ArrayList<>();
            for (int d = 0; d < Plateau.DOORS; d++) {
                Lane.Door door = l.doors[d];
                boolean chosen = l.pick == d && (l == mine || !myTurn(l) || phase != Phase.THINK);
                doors.add(new BoardPayload.DoorView(door.clue, Optional.ofNullable(l == mine ? door.extra : null), door.open, chosen,
                        door.open ? BoardPayload.PLAIN : l.locked == d ? BoardPayload.LOCKED : l == mine && l.trap == d ? BoardPayload.TRAP : BoardPayload.PLAIN,
                        door.open ? Component.literal((door.bonus ? "★ " : "") + FrenchNames.of(door.species)) : Component.empty()));
            }
            lanes.add(new BoardPayload.LaneView(l.index, doors));
        }
        boolean picking = phase == Phase.THINK && myTurn(mine) && mine.pick < 0;
        return new BoardPayload(round, Plateau.origin(), mine == null ? -1 : mine.index, active().index, phase == Phase.THINK, picking, cfg().bet,
                mine != null && mine.jokers.contains(Tool.SECOND_CLUE), Math.max(0, left), total, lanes);
    }
}
