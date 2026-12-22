package io.github.yanney.cobblemonmysterydoors.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Images des indices : photos de modèles faites une fois par manche, silhouettes et emojis. */
final class ClueImages {
    record Image(ResourceLocation texture, int width, int height) {}

    /** Largeur en pixels de la silhouette à chaque étape : de quelques gros carrés à une forme nette. */
    private static final int[] SHADOW_STEPS = {3, 4, 5, 7, 9, 12, 16, 24, 40, 96};
    private static final int SHADOW_COLOR = 0xFF140A10;

    private static final Map<String, List<Image>> CACHE = new HashMap<>();
    private static int nextId;

    private ClueImages() {}

    static ResourceLocation emoji(String text) {
        String name = text.codePoints().filter(c -> c != 0xFE0F).mapToObj(Integer::toHexString).collect(Collectors.joining("-"));
        return CobblemonMysteryDoors.id("textures/emoji/" + name + ".png");
    }

    /** L'image de cet indice, ou null si le modèle n'a pas pu être photographié. */
    static Image of(ClueView clue, float progress) {
        List<Image> images = CACHE.computeIfAbsent(clue.type() + "/" + clue.species(), k -> shoot(clue));
        if (images.isEmpty()) return null;
        return images.get(Math.min(images.size() - 1, (int) (progress * images.size())));
    }

    private static List<Image> shoot(ClueView clue) {
        PartImages.Part part = switch (clue.type()) {
            case EYES -> PartImages.Part.EYE;
            case TAIL -> PartImages.Part.TAIL;
            case FEET -> PartImages.Part.FEET;
            default -> PartImages.Part.WHOLE;
        };
        NativeImage photo;
        try {
            photo = PartImages.take(ResourceLocation.parse(clue.species()), Set.of(), part);
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.error("Photo impossible : {} de {}", part, clue.species(), e);
            return List.of();
        }
        if (photo == null) return List.of();
        if (clue.type() != Clue.SHADOW) return List.of(upload(photo));
        List<Image> steps = java.util.Arrays.stream(SHADOW_STEPS).mapToObj(w -> upload(shadow(photo, w))).toList();
        photo.close();
        return steps;
    }

    /** Silhouette réduite à {@code width} pixels de large : un pixel est plein si le modèle en couvre au moins la moitié. */
    private static NativeImage shadow(NativeImage photo, int width) {
        int longest = Math.max(photo.getWidth(), photo.getHeight());
        float cell = longest / (float) width;
        int w = Math.max(1, Math.round(photo.getWidth() / cell)), h = Math.max(1, Math.round(photo.getHeight() / cell));
        NativeImage out = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int filled = 0, seen = 0;
                for (int py = y * photo.getHeight() / h; py < (y + 1) * photo.getHeight() / h; py++) {
                    for (int px = x * photo.getWidth() / w; px < (x + 1) * photo.getWidth() / w; px++) {
                        seen++;
                        if ((photo.getPixelRGBA(px, py) >>> 24) > 127) filled++;
                    }
                }
                if (filled * 2 >= seen) out.setPixelRGBA(x, y, SHADOW_COLOR);
            }
        }
        return out;
    }

    private static Image upload(NativeImage image) {
        ResourceLocation id = CobblemonMysteryDoors.id("clue/" + nextId++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return new Image(id, image.getWidth(), image.getHeight());
    }

    static void clear() {
        for (List<Image> list : CACHE.values()) for (Image i : list) Minecraft.getInstance().getTextureManager().release(i.texture());
        CACHE.clear();
    }
}
