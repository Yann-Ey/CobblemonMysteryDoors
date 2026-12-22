package io.github.yanney.cobblemonmysterydoors.game;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import kotlin.Unit;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Branchements sur Minecraft et Cobblemon. */
public final class GameEvents {
    private GameEvents() {}

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> GameManager.join(handler.getPlayer()));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer p && GameManager.playing(p)));
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, event -> {
            FinalBattle.onVictory(event);
            return Unit.INSTANCE;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            InteractionResult r = use(player, hand);
            return new InteractionResultHolder<>(r, stack);
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            InteractionResult r = use(player, hand);
            if (r != InteractionResult.PASS) return r;
            // Clic à main nue directement sur une porte.
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && GameManager.clickDoor(p)) return InteractionResult.FAIL;
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            InteractionResult r = use(player, hand);
            if (r != InteractionResult.PASS) return r;
            return Plateau.isDisplay(entity) ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }

    /**
     * Un outil du jeu ne fait jamais son action normale (lancer la perle…). Chez le joueur il faut répondre SUCCESS :
     * avec FAIL, Fabric n'enverrait pas le clic au serveur.
     */
    private static InteractionResult use(Player player, InteractionHand hand) {
        Tool tool = Tool.of(player.getItemInHand(hand));
        if (tool == null) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        GameManager.useTool(p, tool);
        // Le client a cru dépenser l'objet : on lui renvoie son inventaire.
        p.inventoryMenu.sendAllDataToRemote();
        return InteractionResult.FAIL;
    }
}
