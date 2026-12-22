package io.github.yanney.cobblemonmysterydoors.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.Musics;
import io.github.yanney.cobblemonmysterydoors.config.DoorsConfig;
import io.github.yanney.cobblemonmysterydoors.game.ArenaStructure;
import io.github.yanney.cobblemonmysterydoors.game.GameManager;
import io.github.yanney.cobblemonmysterydoors.game.GameSetup;
import io.github.yanney.cobblemonmysterydoors.game.Plateau;
import io.github.yanney.cobblemonmysterydoors.game.Say;
import io.github.yanney.cobblemonmysterydoors.game.Tool;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.stream.Stream;

/**
 * /portes menu | start [joueur1] [joueur2] | stop | passer | musiques
 * /portes arena build | save &lt;coin1&gt; &lt;coin2&gt; ; /portes setarena
 * /portes debug indice &lt;type&gt; | joker &lt;type&gt; | seed &lt;graine&gt;   (tests rapides et plan B en tournage)
 * /pret : fin de la préparation, pour tous les joueurs.
 */
public final class DoorsCommands {
    private DoorsCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pret").executes(ctx ->
                GameManager.ready(ctx.getSource().getPlayerOrException()) ? 1 : 0));
        LiteralArgumentBuilder<CommandSourceStack> clue = Commands.literal("indice");
        for (Clue c : Clue.values()) {
            clue.then(Commands.literal(c.id()).executes(ctx -> GameManager.redeal(c) ? 1 : 0));
        }
        LiteralArgumentBuilder<CommandSourceStack> joker = Commands.literal("joker");
        for (Tool t : Tool.values()) {
            if (t == Tool.KEY || t == Tool.READY) continue;
            joker.then(Commands.literal(t.id()).executes(ctx -> GameManager.giveJoker(ctx.getSource().getPlayerOrException(), t) ? 1 : 0));
        }
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("portes")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("menu").executes(ctx -> {
                    GameSetup.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("start")
                        .executes(ctx -> start(ctx.getSource(), ctx.getSource().getServer().getPlayerList().getPlayers().stream()
                                .filter(p -> !p.isSpectator()).limit(Plateau.LANES).toList()))
                        .then(Commands.argument("joueur1", EntityArgument.player())
                                .executes(ctx -> start(ctx.getSource(), List.of(EntityArgument.getPlayer(ctx, "joueur1"))))
                                .then(Commands.argument("joueur2", EntityArgument.player()).executes(ctx -> start(ctx.getSource(),
                                        Stream.of(EntityArgument.getPlayer(ctx, "joueur1"), EntityArgument.getPlayer(ctx, "joueur2"))
                                                .distinct().toList())))))
                .then(Commands.literal("resume").executes(ctx -> {
                    if (GameManager.resume(ctx.getSource().getServer())) return 1;
                    ctx.getSource().sendFailure(Component.translatable("game.cobblemonmysterydoors.not_paused"));
                    return 0;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    GameManager.stop(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Say.t("game.stopped"), true);
                    return 1;
                }))
                .then(Commands.literal("passer").executes(ctx -> GameManager.skip() ? 1 : 0))
                .then(Commands.literal("musiques").executes(ctx -> {
                    Musics.reload();
                    ctx.getSource().sendSuccess(() -> Say.t("music.found", Musics.count(), Musics.folder().toAbsolutePath().normalize().toString()), false);
                    if (!Musics.refused().isEmpty()) {
                        ctx.getSource().sendFailure(Say.t("music.refused", String.join(", ", Musics.refused())));
                    }
                    return Musics.count();
                }))
                .then(Commands.literal("arena")
                        .then(Commands.literal("save")
                                .then(Commands.argument("from", BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                                            CommandSourceStack src = ctx.getSource();
                                            BlockPos from = BlockPosArgument.getLoadedBlockPos(ctx, "from");
                                            BlockPos to = BlockPosArgument.getLoadedBlockPos(ctx, "to");
                                            try {
                                                String size = ArenaStructure.save(src.getLevel(), from, to, src.getPosition());
                                                DoorsConfig.get().game.arenaDimension = src.getLevel().dimension().location().toString();
                                                DoorsConfig.save();
                                                src.sendSuccess(() -> Component.translatable("arena.cobblemonmysterydoors.structure_saved",
                                                        size, ArenaStructure.file().getFileName().toString()), true);
                                                return 1;
                                            } catch (ArenaStructure.TooBigException e) {
                                                src.sendFailure(Component.translatable("arena.cobblemonmysterydoors.too_big",
                                                        e.volume, ArenaStructure.MAX_VOLUME));
                                                return 0;
                                            } catch (Exception e) {
                                                src.sendFailure(Component.literal(String.valueOf(e.getMessage())));
                                                return 0;
                                            }
                                        }))))
                        .then(Commands.literal("build").executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            if (!ArenaStructure.prepare(src.getServer())) {
                                src.sendFailure(Component.translatable("arena.cobblemonmysterydoors.no_structure",
                                        ArenaStructure.file().toAbsolutePath().normalize() + " / "
                                                + ArenaStructure.gambleFile().toAbsolutePath().normalize()));
                                return 0;
                            }
                            ServerPlayer p = src.getPlayer();
                            if (p != null) {
                                var spawn = ArenaStructure.preparedSpawn();
                                p.teleportTo(ArenaStructure.preparedLevel(), spawn.x, spawn.y, spawn.z, p.getYRot(), p.getXRot());
                            }
                            ArenaStructure.reset();
                            src.sendSuccess(() -> Component.translatable("arena.cobblemonmysterydoors.built"), true);
                            return 1;
                        })))
                .then(Commands.literal("setarena").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    DoorsConfig.GameSettings c = DoorsConfig.get().game;
                    c.arenaDimension = p.level().dimension().location().toString();
                    c.arenaX = p.getX();
                    c.arenaY = p.getY();
                    c.arenaZ = p.getZ();
                    c.arenaSet = true;
                    DoorsConfig.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("arena.cobblemonmysterydoors.saved",
                            String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", c.arenaX, c.arenaY, c.arenaZ)), true);
                    return 1;
                }))
                .then(Commands.literal("debug")
                        .then(clue)
                        .then(joker)
                        .then(Commands.literal("seed")
                                .then(Commands.argument("graine", LongArgumentType.longArg()).executes(ctx -> {
                                    long seed = LongArgumentType.getLong(ctx, "graine");
                                    GameManager.forceSeed(seed);
                                    ctx.getSource().sendSuccess(() -> Say.t("debug.seed", seed), true);
                                    return 1;
                                }))));
        dispatcher.register(root);
    }

    private static int start(CommandSourceStack src, List<ServerPlayer> players) {
        if (GameManager.start(src.getServer(), players)) return 1;
        src.sendFailure(Say.t("game.need_players"));
        return 0;
    }
}
