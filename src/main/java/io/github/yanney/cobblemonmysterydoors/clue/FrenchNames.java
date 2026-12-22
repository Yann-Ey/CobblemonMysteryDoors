package io.github.yanney.cobblemonmysterydoors.clue;

import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Noms et descriptions français des espèces, lus dans les traductions de Cobblemon quelle que soit la langue du jeu. */
public final class FrenchNames {
    private static final String PREFIX = "cobblemon.species.";
    private static Map<String, String> names, descriptions;

    private FrenchNames() {}

    public static String of(Species species) {
        load();
        return names.getOrDefault(species.getResourceIdentifier().getPath(), species.getName());
    }

    /** Page du Pokédex avec le nom du Pokémon masqué, ou null. */
    public static String maskedDescription(Species species) {
        load();
        String text = descriptions.get(species.getResourceIdentifier().getPath());
        return text == null || text.isBlank() ? null : mask(text, of(species));
    }

    static String mask(String text, String name) {
        return text.replaceAll("(?iu)(?<!\\p{L})" + java.util.regex.Pattern.quote(name) + "(?!\\p{L})", "???");
    }

    /** Le nom tapé désigne cette espèce : en français ou en anglais, sans tenir compte des accents ni des majuscules. */
    public static boolean matches(Species species, String typed) {
        String t = simplify(typed);
        return !t.isEmpty() && (t.equals(simplify(of(species))) || t.equals(simplify(species.getName())));
    }

    /** « M. Mime » → « mmime », « Évoli » → « evoli ». Les symboles des Nidoran sont gardés. */
    public static String simplify(String name) {
        String s = Normalizer.normalize(name.replace("œ", "oe").replace("Œ", "oe"), Normalizer.Form.NFD);
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9♀♂]", "");
    }

    private static synchronized void load() {
        if (names != null) return;
        Map<String, String> n = new HashMap<>(), d = new HashMap<>();
        try {
            JsonObject fr = CobblemonFiles.json("cobblemon", "assets/cobblemon/lang/fr_fr.json");
            for (String k : fr.keySet()) {
                if (!k.startsWith(PREFIX)) continue;
                if (k.endsWith(".name")) n.put(k.substring(PREFIX.length(), k.length() - 5), fr.get(k).getAsString());
                else if (k.endsWith(".desc")) d.put(k.substring(PREFIX.length(), k.length() - 5), fr.get(k).getAsString());
            }
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.warn("Textes français de Cobblemon illisibles : noms anglais gardés", e);
        }
        descriptions = d;
        names = n;
    }
}
