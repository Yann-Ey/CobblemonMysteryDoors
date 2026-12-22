package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Outils sur les équipes Cobblemon. */
public final class Parties {
    private Parties() {}

    public static PlayerPartyStore of(ServerPlayer p) {
        return Cobblemon.INSTANCE.getStorage().getParty(p);
    }

    public static List<Pokemon> list(ServerPlayer p) {
        List<Pokemon> out = new ArrayList<>();
        PlayerPartyStore party = of(p);
        for (int i = 0; i < 6; i++) if (party.get(i) != null) out.add(party.get(i));
        return out;
    }

    /** Un spectateur ou un joueur sans Pokémon ne combat pas. */
    public static boolean canFight(ServerPlayer p) {
        return !p.isSpectator() && !list(p).isEmpty();
    }

    public static boolean inBattle(ServerPlayer p) {
        return BattleRegistry.getBattleByParticipatingPlayer(p) != null;
    }

    public static void heal(ServerPlayer p) {
        of(p).heal();
    }

    /** Range l'équipe au PC, pour commencer la partie les mains vides. */
    static void storeAway(ServerPlayer p) {
        for (Pokemon pk : list(p)) {
            of(p).remove(pk);
            Cobblemon.INSTANCE.getStorage().getPC(p).add(pk);
        }
    }

    static boolean has(ServerPlayer p, Pokemon pokemon) {
        return Cobblemon.INSTANCE.getStorage().getPC(p).get(pokemon.getUuid()) != null || list(p).stream()
                .anyMatch(pk -> pk.getUuid().equals(pokemon.getUuid()));
    }

    static void stopBattle(ServerPlayer p) {
        var battle = BattleRegistry.getBattleByParticipatingPlayer(p);
        if (battle != null) battle.stop();
    }
}
