package io.github.yanney.cobblemonmysterydoors.gametest;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.ShowdownActionRequest;
import com.cobblemon.mod.common.battles.ai.RandomBattleAI;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.authlib.GameProfile;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueData;
import io.github.yanney.cobblemonmysterydoors.clue.FrenchNames;
import io.github.yanney.cobblemonmysterydoors.clue.Musics;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.game.GameManager;
import io.github.yanney.cobblemonmysterydoors.game.GameManager.Phase;
import io.github.yanney.cobblemonmysterydoors.game.Lane;
import io.github.yanney.cobblemonmysterydoors.game.Parties;
import io.github.yanney.cobblemonmysterydoors.game.Plateau;
import io.github.yanney.cobblemonmysterydoors.game.SpeciesPool;
import io.github.yanney.cobblemonmysterydoors.game.Tool;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Des parties entières avec des joueurs simulés, qui jouent le combat final au hasard jusqu'au bout. */
public class FullGameTest implements FabricGameTest {
    private static final List<Tool> MALUSES = List.of(Tool.SWAP, Tool.LOCK, Tool.HURRY);
    private static final int MAX_TICKS = 300000;

    /** Le monde se ferme pendant la deuxième manche : au retour elle est rejouée, sans rien perdre de la première. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "reprise", timeoutTicks = 6000)
    public void gameSurvivesRestart(GameTestHelper helper) {
        setup();
        DoorsConfig.get().doors.rounds = 2;
        // Un seul bonus possible : les deux joueurs l'ont forcément.
        DoorsConfig.get().jokers.scent = DoorsConfig.get().jokers.secondChance = false;
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer red = join(helper, "Rouge"), blue = join(helper, "Bleu");
        Vec3 home = red.position();
        helper.assertTrue(GameManager.start(server, List.of(red, blue)), "la partie doit démarrer");
        int[] step = new int[1];
        Pokemon[] won = new Pokemon[1];
        helper.onEachTick(() -> {
            for (ServerPlayer p : List.of(red, blue)) p.serverLevel().getChunkSource().move(p);
            if (step[0] == 0 && GameManager.phase() == Phase.THINK && GameManager.round() == 0) {
                step[0] = 1;
                helper.assertTrue(GameManager.useSecondClue(red, 1), "bonus dépensé");
            } else if (step[0] == 1 && GameManager.phase() == Phase.THINK && GameManager.round() == 1) {
                step[0] = 2;
                helper.assertTrue(GameManager.active() == GameManager.lane(blue), "le premier à jouer change à chaque manche");
                won[0] = GameManager.lane(red).team().get(0);
                helper.assertTrue(GameManager.useSecondClue(blue, 1), "bonus dépensé dans la manche coupée");
                GameManager.shutdown(server);
                helper.assertFalse(GameManager.running(), "rien ne tourne une fois le monde fermé");
                helper.assertTrue(red.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "mode de jeu rendu");
                // Un plantage peut aussi faire perdre le Pokémon : il est redonné.
                Parties.of(red).remove(won[0]);
                GameManager.restore(server);
                helper.assertTrue(GameManager.phase() == Phase.BUILD, "en pause");
                helper.assertTrue(GameManager.resume(server), "reprise");
            } else if (step[0] == 2 && GameManager.phase() == Phase.THINK) {
                step[0] = 3;
                helper.assertTrue(GameManager.round() == 1, "la manche coupée est rejouée");
                helper.assertFalse(GameManager.lane(red).jokers().contains(Tool.SECOND_CLUE), "bonus de la première manche dépensé");
                helper.assertTrue(GameManager.lane(blue).jokers().contains(Tool.SECOND_CLUE), "bonus de la manche coupée rendu");
                helper.assertTrue(Parties.list(red).stream().anyMatch(p -> p.getUuid().equals(won[0].getUuid())), "Pokémon gagné retrouvé");
            } else if (step[0] == 3 && GameManager.phase() == Phase.PREP) {
                step[0] = 4;
                GameManager.shutdown(server);
                GameManager.restore(server);
                GameManager.resume(server);
            } else if (step[0] == 4 && GameManager.phase() == Phase.PREP) {
                step[0] = 5;
                helper.assertTrue(Parties.list(red).size() == 2, "deux Pokémon, sans doublon");
                GameManager.stop(server);
                helper.assertTrue(red.position().distanceTo(home) < 2, "retour au point de départ");
                GameManager.restore(server);
                helper.assertFalse(GameManager.running(), "une partie arrêtée ne revient pas");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(step[0] == 5, "étape " + step[0]);
            leave(server, red, blue);
        });
    }

    /** Six manches à deux, avec tous les bonus et malus et un nom deviné, puis le combat final. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "duel", timeoutTicks = MAX_TICKS)
    public void sixDoorsThenTheFinalBattle(GameTestHelper helper) {
        setup();
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer red = join(helper, "Rouge"), blue = join(helper, "Bleu");
        Parties.of(red).add(PokemonSpecies.getByName("magikarp").create(5));
        Vec3 home = red.position();
        helper.assertTrue(GameManager.start(server, List.of(red, blue)), "la partie doit démarrer");
        helper.assertTrue(Parties.list(red).isEmpty(), "l'ancienne équipe va au PC");
        for (Lane l : GameManager.lanes()) {
            helper.assertTrue(l.jokers().size() == 2 && l.jokers().stream().filter(MALUSES::contains).count() == 1, "un bonus et un malus chacun");
        }
        for (Tool t : List.of(Tool.SECOND_CLUE, Tool.SCENT, Tool.SECOND_CHANCE)) helper.assertTrue(GameManager.giveJoker(red, t), "bonus donné");
        for (Tool t : MALUSES) helper.assertTrue(GameManager.giveJoker(blue, t), "malus donné");
        int[] seenRound = {-1}, seenTurn = {-1};
        int[] hurried = new int[1];
        boolean[] swapped = new boolean[1], chance = new boolean[1];
        Species[] expected = new Species[2];
        Set<Species> all = new HashSet<>();
        helper.onEachTick(() -> {
            for (ServerPlayer p : List.of(red, blue)) {
                p.serverLevel().getChunkSource().move(p);
                playRandomly(p);
            }
            Lane r = GameManager.lane(red), b = GameManager.lane(blue);
            if (GameManager.phase() == Phase.THINK && GameManager.round() > seenRound[0]) {
                int round = seenRound[0] = GameManager.round();
                for (Lane l : GameManager.lanes()) {
                    int tiers = 0;
                    for (Lane.Door d : l.doors) {
                        helper.assertTrue(all.add(d.species), "Pokémon déjà vu : " + d.species.getName());
                        helper.assertTrue(d.clue.type() == r.doors[0].clue.type(), "même type d'indice partout");
                        helper.assertTrue(ClueData.available(d.clue.type(), d.species), "indice introuvable pour " + d.species.getName());
                        helper.assertTrue(SpeciesPool.rare(d.species) == (round == 5 && d.tier == SpeciesPool.GEM), "légendaire hors porte dorée");
                        tiers |= 1 << d.tier;
                    }
                    helper.assertTrue(tiers == 7, "une pépite, un correct et un piège");
                }
                for (int i = 0; i < 2 && round > 0; i++) {
                    Lane l = GameManager.lanes().get(i);
                    helper.assertTrue(l.team().size() == round && l.team().get(round - 1).getSpecies() == expected[i], "manche " + round + " : mauvais Pokémon");
                }
            }
            if (GameManager.phase() == Phase.THINK && GameManager.round() * 2 + turn(b, r) > seenTurn[0]) {
                int round = GameManager.round();
                seenTurn[0] = round * 2 + turn(b, r);
                ServerPlayer active = GameManager.active() == r ? red : blue, watcher = active == red ? blue : red;
                helper.assertTrue(turn(b, r) == 1 || (active == red) == (round % 2 == 0), "chacun commence une manche sur deux");
                helper.assertFalse(GameManager.pick(watcher, 0, ""), "on ne choisit pas pendant le tour de l'autre");
                helper.assertTrue(GameManager.board(active).picking() && !GameManager.board(watcher).picking(), "un seul joueur choisit");
                helper.assertTrue(GameManager.board(watcher).lanes().size() == turn(b, r) + 1, "les portes du suivant restent cachées");
                helper.assertTrue(active.position().distanceTo(watcher.position()) < 6, "ils sont côte à côte");
                helper.assertFalse(GameManager.useSwap(red), "pas d'échange pendant la réflexion");
                helper.assertFalse(GameManager.useSecondChance(red, 0), "pas de seconde chance avant l'ouverture");
                if (active == blue) {
                    helper.assertFalse(GameManager.useLock(blue, 0), "pas de malus pendant son propre tour");
                    helper.assertTrue(GameManager.pick(blue, 0, ""), "choix bleu");
                    expected[1] = b.doors[0].species;
                    return;
                }
                if (round == 0) {
                    helper.assertTrue(GameManager.useSecondClue(red, 1), "deuxième indice");
                    helper.assertFalse(GameManager.useSecondClue(red, 2), "un seul deuxième indice par partie");
                    helper.assertTrue(door(red, 0, 1).extra().isPresent(), "le joueur voit son deuxième indice");
                    helper.assertTrue(door(blue, 0, 1).extra().isEmpty(), "l'adversaire ne le voit pas");
                }
                if (round == 3) {
                    helper.assertTrue(GameManager.useLock(blue, 1), "cadenas");
                    helper.assertFalse(GameManager.useLock(blue, 0), "un seul cadenas par partie");
                    helper.assertTrue(door(red, 0, 1).mark() == BoardPayload.LOCKED, "le joueur voit sa porte fermée");
                    helper.assertFalse(GameManager.pick(red, 1, ""), "porte fermée à clé");
                    helper.assertTrue(GameManager.pick(red, 2, ""), "une autre porte reste possible");
                    expected[0] = r.doors[2].species;
                    return;
                }
                if (round == 4) {
                    helper.assertTrue(GameManager.useHurry(blue), "chrono");
                    helper.assertTrue(GameManager.board(red).ticksLeft() <= 20, "le joueur est pressé");
                    return;
                }
                if (round == 5) {
                    helper.assertTrue(GameManager.useScent(red), "flair");
                    for (int d = 0; d < 3; d++) {
                        helper.assertTrue(door(red, 0, d).mark() == (r.doors[d].tier == SpeciesPool.TRAP ? BoardPayload.TRAP : BoardPayload.PLAIN), "le flair montre le piège");
                        helper.assertTrue(door(blue, 0, d).mark() == BoardPayload.PLAIN, "l'adversaire ne voit pas le flair");
                    }
                }
                helper.assertTrue(GameManager.pick(red, 1, round == 0 ? FrenchNames.of(r.doors[1].species) : "Magicarpe"), "choix rouge");
                helper.assertFalse(GameManager.pick(red, 2, ""), "le choix est définitif");
                helper.assertFalse(door(blue, 0, 1).chosen(), "le choix adverse reste secret");
                helper.assertTrue(door(blue, 0, 1).label().getString().isEmpty(), "le nom reste secret");
                helper.assertFalse(GameManager.useLock(blue, 0), "trop tard pour un malus");
                expected[0] = r.doors[1].species;
            }
            if (GameManager.round() == 4 && GameManager.phase() == Phase.THINK && GameManager.active() == r) hurried[0]++;
            if (GameManager.round() == 4 && r != null && r.pick() >= 0 && GameManager.phase() == Phase.OPEN) {
                expected[0] = r.doors[r.pick()].species;
            }
            if (GameManager.phase() == Phase.SWAP && GameManager.round() == 1 && !swapped[0]) {
                swapped[0] = GameManager.useSwap(blue);
                Species kept = expected[0];
                expected[0] = expected[1];
                expected[1] = kept;
            }
            if (GameManager.phase() == Phase.RESULT && GameManager.round() == 2 && GameManager.active() == r && !chance[0]) {
                helper.assertFalse(GameManager.useSecondChance(red, 1), "pas la même porte");
                chance[0] = GameManager.useSecondChance(red, 2);
                expected[0] = r.doors[2].species;
            }
            if (GameManager.phase() == Phase.RESULT) {
                helper.assertTrue(Plateau.displays(server.overworld()).size() == 3 * (turn(b, r) + 1), "trois Pokémon visibles par joueur passé");
            }
            if (GameManager.phase() == Phase.PREP) {
                List<Pokemon> team = Parties.list(red);
                helper.assertTrue(team.size() == 6 && Parties.list(blue).size() == 6, "six Pokémon chacun");
                helper.assertTrue(team.get(5).getSpecies() == expected[0], "dernière manche : mauvais Pokémon");
                helper.assertTrue(team.get(0).getShiny() && team.get(0).getIvs().getOrDefault(Stats.SPEED) == 31, "nom deviné : chromatique");
                helper.assertFalse(team.get(1).getShiny(), "nom raté : normal");
                for (Pokemon p : team) {
                    helper.assertTrue(p.getLevel() == 50 && !p.getMoveSet().getMoves().isEmpty(), "Pokémon prêt : " + p.getSpecies().getName());
                }
                helper.assertTrue(b.jokers().stream().noneMatch(MALUSES::contains), "malus dépensés");
                helper.assertTrue(hurried[0] <= 22, "le chrono a écourté la manche : " + hurried[0]);
                GameManager.ready(red);
                GameManager.ready(blue);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(swapped[0] && chance[0], "bonus et malus pas encore joués");
            helper.assertTrue(GameManager.lastFinished() && !GameManager.running(), "la partie doit être finie");
            helper.assertTrue(red.getUUID().equals(GameManager.lastWinner()) || blue.getUUID().equals(GameManager.lastWinner()), "il faut un vainqueur");
            helper.assertTrue(red.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "mode de jeu rendu");
            for (int i = 0; i < red.getInventory().getContainerSize(); i++) {
                helper.assertTrue(Tool.of(red.getInventory().getItem(i)) == null, "outils repris");
            }
            helper.assertTrue(red.position().distanceTo(home) > 1, "les joueurs restent au stade");
            leave(server, red, blue);
        });
    }

    /** Seul et sans rien toucher : le hasard choisit, un départ en cours de route ne casse rien, puis retour au point de départ. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "solo", timeoutTicks = 6000)
    public void idleSoloGameStillFinishes(GameTestHelper helper) {
        setup();
        DoorsConfig.get().doors.rounds = 2;
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer p = join(helper, "Seul");
        Vec3 home = p.position();
        helper.assertTrue(GameManager.start(server, List.of(p)), "la partie doit démarrer");
        helper.onEachTick(() -> p.serverLevel().getChunkSource().move(p));
        helper.succeedWhen(() -> {
            helper.assertTrue(GameManager.lastFinished(), "la partie doit finir seule");
            helper.assertTrue(Parties.list(p).size() == 2, "deux Pokémon gagnés");
            helper.assertTrue(p.position().distanceTo(home) < 2, "retour au point de départ");
            helper.assertTrue(Plateau.displays(server.overworld()).isEmpty(), "plus de Pokémon exposés");
            leave(server, p);
        });
    }

    /** Chaque type d'indice donne quelque chose à montrer pour toutes les espèces annoncées. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "indices")
    public void everyClueHasContent(GameTestHelper helper) {
        for (Clue c : Clue.values()) {
            // Aucune musique n'est livrée avec le mod : voir hostMusicsBecomeClues.
            if (c == Clue.MUSIC) continue;
            int count = 0;
            for (Species s : PokemonSpecies.getImplemented()) {
                if (!ClueData.available(c, s)) continue;
                count++;
                var v = ClueData.view(c, s);
                helper.assertTrue(!v.species().isEmpty() || !v.keys().isEmpty() || !v.lines().isEmpty(), c + " vide pour " + s.getName());
                if (c == Clue.DEX) {
                    helper.assertFalse(FrenchNames.simplify(v.lines().get(0).getString()).isEmpty(), "description vide");
                }
            }
            CobblemonMysteryDoors.LOGGER.info("Indice {} : {} espèces", c.id(), count);
            helper.assertTrue(count >= 40, c + " : seulement " + count + " espèces");
        }
        helper.succeed();
    }

    /** Les fichiers déposés par l'hôte deviennent des indices ; les autres sont signalés. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "musiques")
    public void hostMusicsBecomeClues(GameTestHelper helper) throws IOException {
        List<String> good = List.of("lavanville.ogg", "Mont Selenite.ogg", "eevee.ogg", "Ectoplasma.ogg"), bad = List.of("pikachu.mp3", "personne.ogg", "Mew.ogg");
        try (InputStream in = getClass().getResourceAsStream("/musiques/note.ogg")) {
            byte[] note = in.readAllBytes();
            Files.createDirectories(Musics.folder());
            for (String f : good) Files.write(Musics.folder().resolve(f), note);
            for (String f : bad) Files.write(Musics.folder().resolve(f), f.startsWith("Mew") ? new byte[100] : note);
            Musics.reload();
            Species eevee = PokemonSpecies.getByName("eevee");
            helper.assertTrue(Musics.count() == good.size(), "musiques reconnues : " + Musics.count());
            helper.assertTrue(Musics.refused().size() == bad.size(), "fichiers refusés : " + Musics.refused());
            helper.assertTrue(ClueData.available(Clue.MUSIC, eevee), "Évoli a une musique");
            helper.assertFalse(ClueData.available(Clue.MUSIC, PokemonSpecies.getByName("mew")), "faux fichier refusé");
            helper.assertTrue(ClueData.available(Clue.MUSIC, PokemonSpecies.getByName("haunter")), "Spectrum vit à Lavanville");
            helper.assertTrue(Musics.sharing(PokemonSpecies.getByName("gastly")).contains(PokemonSpecies.getByName("marowak")), "même lieu, même musique");
            helper.assertTrue(Musics.sharing(PokemonSpecies.getByName("gengar")).size() == 1, "le fichier du Pokémon passe avant celui du lieu");
            String token = ClueData.view(Clue.MUSIC, eevee).keys().get(0);
            helper.assertTrue(Arrays.equals(note, Musics.bytes(token)), "fichier envoyé tel quel");
        } finally {
            for (String f : good) Files.deleteIfExists(Musics.folder().resolve(f));
            for (String f : bad) Files.deleteIfExists(Musics.folder().resolve(f));
            Musics.reload();
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- outils

    private static BoardPayload.DoorView door(ServerPlayer viewer, int lane, int door) {
        return GameManager.board(viewer).lanes().stream().filter(l -> l.index() == lane).findFirst().orElseThrow().doors().get(door);
    }

    /** 0 pendant le premier tour de la manche, 1 pendant le second. */
    private static int turn(Lane a, Lane b) {
        Lane other = GameManager.active() == a ? b : a;
        return other.pick() >= 0 ? 1 : 0;
    }

    private static void setup() {
        DoorsConfig cfg = DoorsConfig.get();
        cfg.doors = new DoorsConfig.DoorSettings();
        cfg.game = new DoorsConfig.GameSettings();
        cfg.jokers = new DoorsConfig.JokerSettings();
        cfg.jokers.hurrySeconds = 1;
        cfg.doors.thinkSeconds = 5;
        cfg.doors.swapSeconds = 1;
        cfg.doors.resultSeconds = 3;
        cfg.game.prepSeconds = 5;
    }

    private static void leave(MinecraftServer server, ServerPlayer... players) {
        for (ServerPlayer p : players) server.getPlayerList().remove(p);
    }

    /** Joue un coup au hasard dès que Cobblemon attend le choix de ce joueur. */
    private static void playRandomly(ServerPlayer player) {
        PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
        if (battle == null || battle.getEnded()) return;
        BattleActor actor = battle.getActor(player);
        if (actor == null || !actor.getMustChoose()) return;
        ShowdownActionRequest request = actor.getRequest();
        if (request == null || request.getWait()) return;
        RandomBattleAI ai = new RandomBattleAI();
        // Cette IA marque les Pokémon qu'elle envoie, et Cobblemon n'efface ces marques que pour ses PNJ. Sans ça, un Pokémon
        // rappelé ne peut plus être renvoyé : l'IA passe son tour et le combat se bloque.
        actor.getPokemonList().forEach(p -> p.setWillBeSwitchedIn(false));
        actor.setActionResponses(request.iterate(actor.getActivePokemon(),
                (active, moves, force) -> ai.choose(active, battle, actor.getSide(), moves, force)));
    }

    private static ServerPlayer join(GameTestHelper helper, String name) {
        MinecraftServer server = helper.getLevel().getServer();
        // Zéro sur un serveur de test : un Pokémon envoyé un peu loin resterait figé, et le combat avec lui.
        server.getPlayerList().setSimulationDistance(10);
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 2)));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0f, 0f);
        player.setGameMode(GameType.SURVIVAL);
        player.setInvulnerable(true);
        return player;
    }
}
