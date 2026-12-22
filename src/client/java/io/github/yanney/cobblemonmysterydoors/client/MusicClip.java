package io.github.yanney.cobblemonmysterydoors.client;

import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.network.MusicPayload;
import io.github.yanney.cobblemonmysterydoors.network.MusicRequestPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Une musique reçue de l'hôte, jouée depuis la mémoire. */
final class MusicClip extends AbstractSoundInstance {
    private static final Map<String, byte[]> RECEIVED = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();
    private static MusicClip playing;

    private final byte[] data;

    private MusicClip(byte[] data) {
        super(CobblemonMysteryDoors.id("music_clue"), SoundSource.MASTER, SoundInstance.createUnseededRandom());
        this.data = data;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
    }

    @Override
    public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, ResourceLocation id, boolean repeat) {
        try {
            return CompletableFuture.completedFuture(new JOrbisAudioStream(new ByteArrayInputStream(data)));
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    static void request(String token) {
        if (ASKED.add(token)) ClientPlayNetworking.send(new MusicRequestPayload(token));
    }

    static void receive(MusicPayload payload) {
        if (ASKED.contains(payload.token())) RECEIVED.put(payload.token(), payload.data());
    }

    /** Faux tant que le fichier n'est pas arrivé. */
    static boolean play(String token) {
        stop();
        byte[] data = RECEIVED.get(token);
        if (data == null) return false;
        playing = new MusicClip(data);
        Minecraft.getInstance().getSoundManager().play(playing);
        return true;
    }

    /** La musique du jeu ne doit pas se mélanger à l'indice. */
    static void tick() {
        if (playing != null) Minecraft.getInstance().getMusicManager().stopPlaying();
    }

    static void stop() {
        if (playing != null) Minecraft.getInstance().getSoundManager().stop(playing);
        playing = null;
    }

    static void clear() {
        stop();
        RECEIVED.clear();
        ASKED.clear();
    }
}
