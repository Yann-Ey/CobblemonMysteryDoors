package io.github.yanney.cobblemonmysterydoors.clue;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.game.SpeciesPool;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Musiques des lieux emblématiques où l'on rencontre les Pokémon : des fichiers .ogg au nom du lieu (ou d'un Pokémon),
 * déposés par l'hôte dans la config. Le mod n'en contient aucune (droits d'auteur). Chacune part vers les joueurs sous un
 * code tiré au sort, qui ne dit pas le nom.
 */
public final class Musics {
    /** Un paquet du serveur ne peut pas dépasser 1 Mio. */
    public static final int MAX_BYTES = 1_000_000;
    private static final String EXTENSION = ".ogg";
    /** En dessous, un morceau de nom désignerait n'importe quel lieu. */
    private static final int MIN_PLACE = 5;
    private static final byte[] VORBIS = "\u0001vorbis".getBytes(StandardCharsets.US_ASCII);
    private static final String README = """
            Mets ici les musiques de l'indice « La musique ».

            - Un fichier .ogg (Vorbis) par lieu, avec le nom du lieu : Tour Lavanville.ogg
              Quand elle passe, un Pokémon de ce lieu est derrière la porte.
            - 1 Mo au maximum. Le jeu en joue 12 secondes : coupe le fichier au bon moment.
            - Seul celui qui héberge la partie en a besoin.
            - Il en faut au moins 6, de lieux différents.
            - Manche dorée : il faut au moins 2 lieux de légendaires (marqués d'une étoile), en plus de 4 autres lieux.
            - Un fichier au nom d'un Pokémon (Ectoplasma.ogg) marche aussi, pour lui seul.
            - /portes musiques montre les fichiers reconnus.

            LIEUX RECONNUS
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
            Map<String, List<Species>> places = places();
            Files.writeString(readme, README + describe(places));
            try (Stream<Path> files = Files.list(folder())) {
                for (Path f : files.sorted().toList()) if (!f.equals(readme) && Files.isRegularFile(f)) add(f, places);
            }
        } catch (IOException e) {
            CobblemonMysteryDoors.LOGGER.warn("Dossier des musiques illisible : pas d'indice « musique »", e);
        }
    }

    private static void add(Path file, Map<String, List<Species>> places) throws IOException {
        String name = file.getFileName().toString();
        List<Species> species = name.toLowerCase(Locale.ROOT).endsWith(EXTENSION) && playable(file)
                ? meant(name.substring(0, name.length() - EXTENSION.length()), places) : List.of();
        if (species.isEmpty()) {
            REFUSED.add(name);
            return;
        }
        String token = UUID.randomUUID().toString();
        FILES.put(token, file);
        // Un fichier au nom du Pokémon passe avant celui de son lieu.
        for (Species s : species) {
            String id = s.getResourceIdentifier().getPath();
            if (species.size() == 1) tokens.put(id, token);
            else tokens.putIfAbsent(id, token);
        }
    }

    /** Les Pokémon désignés par un nom de fichier : ceux d'un lieu, ou un seul. */
    private static List<Species> meant(String name, Map<String, List<Species>> places) {
        Species species = named(name);
        if (species != null) return List.of(species);
        String typed = FrenchNames.simplify(name);
        List<Species> found = List.of();
        for (Map.Entry<String, List<Species>> e : places.entrySet()) {
            String place = FrenchNames.simplify(e.getKey());
            if (place.equals(typed)) return e.getValue();
            // « Lavanville.ogg » suffit pour « Tour Lavanville ».
            if (typed.length() >= MIN_PLACE && place.contains(typed)) found = e.getValue();
        }
        return found;
    }

    /** Lieux et Pokémon qu'on y rencontre, limités aux espèces présentes dans le jeu. */
    private static Map<String, List<Species>> places() throws IOException {
        Map<Integer, List<Species>> byNumber = new HashMap<>();
        for (Species s : PokemonSpecies.getImplemented()) {
            byNumber.computeIfAbsent(s.getNationalPokedexNumber(), n -> new ArrayList<>()).add(s);
        }
        JsonObject json = CobblemonFiles.json(CobblemonMysteryDoors.MOD_ID, "data/cobblemonmysterydoors/clues/places.json");
        Map<String, List<Species>> out = new LinkedHashMap<>();
        for (String place : json.keySet()) {
            List<Species> here = new ArrayList<>();
            for (JsonElement n : json.getAsJsonArray(place)) here.addAll(byNumber.getOrDefault(n.getAsInt(), List.of()));
            if (!here.isEmpty()) out.put(place, here);
        }
        return out;
    }

    private static String describe(Map<String, List<Species>> places) {
        StringBuilder out = new StringBuilder();
        places.forEach((place, species) -> out.append(place).append(" : ")
                .append(species.stream().map(s -> FrenchNames.of(s) + (SpeciesPool.rare(s) ? " *" : "")).collect(Collectors.joining(", ")))
                .append('\n'));
        return out.toString();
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

    /** Les espèces qui ont la même musique que celle-ci, elle comprise. */
    public static Set<Species> sharing(Species species) {
        String token = token(species.getResourceIdentifier().getPath());
        Set<Species> out = new HashSet<>();
        for (Species s : PokemonSpecies.getImplemented()) {
            if (token != null && token.equals(token(s.getResourceIdentifier().getPath()))) out.add(s);
        }
        return out;
    }

    /** Nombre de musiques différentes pour ces espèces. */
    public static int different(List<Species> species) {
        return (int) species.stream().map(s -> token(s.getResourceIdentifier().getPath())).distinct().count();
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
