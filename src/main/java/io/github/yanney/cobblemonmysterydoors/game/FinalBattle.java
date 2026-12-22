package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.UUID;

/** Le 6 contre 6 du stade. Coupé par une déconnexion, il est rejoué dès que les deux joueurs sont là. */
final class FinalBattle {
    /** Pause avant le combat, pour que les joueurs se voient arriver. */
    private static final int DELAY_TICKS = 100;

    private static UUID battleId;
    private static int startIn = -1;

    private FinalBattle() {}

    static void reset() {
        battleId = null;
        startIn = -1;
    }

    static void begin() {
        battleId = null;
        startIn = DELAY_TICKS;
    }

    static void tick(MinecraftServer server) {
        if (battleId != null) {
            if (server.getTickCount() % 20 == 0 && BattleRegistry.getBattle(battleId) == null) {
                CobblemonMysteryDoors.LOGGER.info("Combat final sans vainqueur, on le relance");
                begin();
            }
            return;
        }
        if (startIn < 0 || startIn-- > 0) return;
        ServerPlayer a = GameManager.online(0), b = GameManager.online(1);
        if (a == null || b == null) {
            startIn = DELAY_TICKS;
            return;
        }
        Parties.heal(a);
        Parties.heal(b);
        var result = BattleBuilder.INSTANCE.pvp1v1(a, b, null, null, BattleFormat.Companion.getGEN_9_SINGLES(), false, true);
        if (result instanceof SuccessfulBattleStart ok) {
            battleId = ok.getBattle().getBattleId();
            Say.titleAll(server, Say.t("arena.battle").copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Say.t("arena.versus", a.getDisplayName(), b.getDisplayName()).copy().withStyle(ChatFormatting.GOLD));
            Say.soundAll(server, SoundEvents.RAID_HORN, 1.2f);
        } else {
            CobblemonMysteryDoors.LOGGER.warn("Combat final impossible : {}", result);
            startIn = DELAY_TICKS;
        }
    }

    static void onVictory(BattleVictoryEvent event) {
        if (battleId == null || !battleId.equals(event.getBattle().getBattleId())) return;
        battleId = null;
        for (BattleActor actor : event.getWinners()) {
            for (UUID id : actor.getPlayerUUIDs()) {
                GameManager.finish(id);
                return;
            }
        }
        // Personne n'a gagné (égalité) : on rejoue.
        begin();
    }
}
