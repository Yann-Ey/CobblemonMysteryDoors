package io.github.yanney.cobblemonmysterydoors.game;

import io.github.yanney.cobblemonmysterydoors.network.DoorsNetworking;
import io.github.yanney.cobblemonmysterydoors.network.NoticePayload;
import io.github.yanney.cobblemonmysterydoors.network.SignPayload;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;

/** Enseignes, notifications, messages et sons envoyés aux joueurs. */
public final class Say {
    private static final int SIGN_TICKS = 60, NOTE_TICKS = 100;

    private Say() {}

    public static Component t(String key, Object... args) {
        return Component.translatable(key.replaceFirst("\\.", ".cobblemonmysterydoors."), args);
    }

    /** Grande annonce, sur une enseigne. */
    public static void title(ServerPlayer p, Component title, Component subtitle, int ticks) {
        DoorsNetworking.send(p, new SignPayload(title, subtitle, ticks));
    }

    public static void clearTitle(ServerPlayer p) {
        title(p, Component.empty(), Component.empty(), 0);
    }

    public static void titleAll(MinecraftServer server, Component title, Component subtitle) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) title(p, title, subtitle, SIGN_TICKS);
    }

    static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    /** Notification pour un seul joueur : une icône et deux ou trois mots. */
    public static void note(ServerPlayer p, Item icon, Component text) {
        note(p, icon, text, NOTE_TICKS);
    }

    public static void note(ServerPlayer p, Item icon, Component text, int ticks) {
        DoorsNetworking.send(p, new NoticePayload("", id(icon), text, ticks));
    }

    /** Notification pour tous : la tête du joueur concerné (vide : personne), une icône (null : aucune) et le texte. */
    public static void noteAll(MinecraftServer server, String who, Item icon, Component text) {
        NoticePayload note = new NoticePayload(who, icon == null ? "" : id(icon), text, NOTE_TICKS);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) DoorsNetworking.send(p, note);
    }

    public static void chat(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    public static void sound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.playNotifySound(sound, SoundSource.MASTER, 1f, pitch);
    }

    public static void soundAll(MinecraftServer server, SoundEvent sound, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sound(p, sound, pitch);
    }

    public static void soundAll(MinecraftServer server, Holder<SoundEvent> sound, float pitch) {
        soundAll(server, sound.value(), pitch);
    }
}
