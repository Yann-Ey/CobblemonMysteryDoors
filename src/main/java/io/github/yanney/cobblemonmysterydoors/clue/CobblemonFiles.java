package io.github.yanney.cobblemonmysterydoors.clue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lecture directe de fichiers JSON dans un mod : le serveur ne charge ni les traductions ni les sons. */
final class CobblemonFiles {
    private CobblemonFiles() {}

    static JsonObject json(String mod, String file) throws IOException {
        Path path = FabricLoader.getInstance().getModContainer(mod).flatMap(m -> m.findPath(file))
                .orElseThrow(() -> new IOException(file + " absent de " + mod));
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
