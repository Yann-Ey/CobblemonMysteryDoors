package io.github.yanney.cobblemonmysterydoors.clue;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Musiques associées à des Pokémon : des fichiers .ogg au nom du Pokémon, déposés par l'hôte dans la config. Le mod n'en
 * contient aucune (droits d'auteur). Chacune part vers les joueurs sous un code tiré au sort, qui ne dit pas le nom.
 */
public final class Musics {
    /** Un paquet du serveur ne peut pas dépasser 1 Mio. */
    public static final int MAX_BYTES = 1_000_000;
    private static final String EXTENSION = ".ogg";
    private static final byte[] VORBIS = "\u0001vorbis".getBytes(StandardCharsets.US_ASCII);
    private static final String README = """
            Mets ici les musiques de l'indice « La musique ».

            - Un fichier .ogg (Vorbis) par Pokémon, avec son nom français ou anglais : Ectoplasma.ogg, mewtwo.ogg...
            - 1 Mo au maximum. Le jeu en joue 12 secondes : coupe le fichier au bon moment.
            - Seul celui qui héberge la partie en a besoin.
            - Il en faut au moins 6 pour une manche normale. La manche dorée demande 6 musiques de légendaires.
            - /portes musiques montre les fichiers reconnus.
            """;

    private static Map<String, String> tokens;
    private static final Map<String, Path> FILES = new HashMap<>();
    private static final List<String> REFUSED = new ArrayList<>();

    private Musics() {}

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve(CobblemonMysteryDoors.MOD_ID).resolve("musiques");
    }

    /** Relit le dossier : au lancement d'une partie, ou à la demande de l'hôte. */
    public static void reload() {
        tokens = new HashMap<>();
        FILES.clear();
        REFUSED.clear();
        try {
            Files.createDirectories(folder());
            Path readme = folder().resolve("LISEZMOI.txt");
            if (!Files.exists(readme)) Files.writeString(readme, README);
            try (Stream<Path> files = Files.list(folder())) {
                for (Path f : files.sorted().toList()) if (!f.equals(readme) && Files.isRegularFile(f)) add(f);
            }
        } catch (IOException e) {
            CobblemonMysteryDoors.LOGGER.warn("Dossier des musiques illisible : pas d'indice « musique »", e);
        }
    }

    private static void add(Path file) throws IOException {
        String name = file.getFileName().toString();
        Species species = name.toLowerCase(Locale.ROOT).endsWith(EXTENSION) && playable(file)
                ? named(name.substring(0, name.length() - EXTENSION.length())) : null;
        if (species == null) {
            REFUSED.add(name);
            return;
        }
        String token = UUID.randomUUID().toString();
        if (tokens.putIfAbsent(species.getResourceIdentifier().getPath(), token) == null) FILES.put(token, file);
    }

    private static Species named(String name) {
        for (Species s : PokemonSpecies.getImplemented()) if (FrenchNames.matches(s, name)) return s;
        return null;
    }

    /** Le jeu ne lit que le Vorbis : un MP3 renommé ou de l'Opus resterait muet. */
    private static boolean playable(Path file) throws IOException {
        if (Files.size(file) > MAX_BYTES) return false;
        byte[] start;
        try (var in = Files.newInputStream(file)) {
            start = in.readNBytes(64);
        }
        for (int i = 0; i + VORBIS.length <= start.length; i++) {
            if (Arrays.equals(start, i, i + VORBIS.length, VORBIS, 0, VORBIS.length)) return true;
        }
        return false;
    }

    /** Code de la musique de cette espèce, ou null. */
    static String token(String species) {
        if (tokens == null) reload();
        return tokens.get(species);
    }

    /** Contenu du fichier, ou null si ce code n'existe pas (ou plus). */
    public static byte[] bytes(String token) {
        Path file = FILES.get(token);
        if (file == null) return null;
        try {
            byte[] data = Files.readAllBytes(file);
            return data.length <= MAX_BYTES ? data : null;
        } catch (IOException e) {
            CobblemonMysteryDoors.LOGGER.warn("Musique illisible : {}", file, e);
            return null;
        }
    }

    public static int count() {
        return FILES.size();
    }

    public static List<String> refused() {
        return List.copyOf(REFUSED);
    }
}
