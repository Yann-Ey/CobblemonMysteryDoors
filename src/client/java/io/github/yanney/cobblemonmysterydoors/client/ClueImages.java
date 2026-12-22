package io.github.yanney.cobblemonmysterydoors.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.yanney.cobblemonmysterydoors.CobblemonMysteryDoors;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Images des indices : photos de modèles faites une fois par manche, silhouettes et emojis. */
final class ClueImages {
    record Image(ResourceLocation texture, int width, int height) {}

    /** Largeur en pixels de la silhouette à chaque étape : de quelques gros carrés à une forme encore floue. */
    private static final int[] SHADOW_STEPS = {3, 4, 5, 6, 8, 10, 12};
    /** Part du Pokémon visible dans le gros plan, du début à la fin de la réflexion. */
    private static final float[] ZOOM_STEPS = {0.16f, 0.2f, 0.25f, 0.3f};
    /** Palette du chromatique : nombre de couleurs, écart minimal entre deux, part minimale du corps. */
    private static final int SWATCHES = 5, SWATCH_DISTANCE = 110;
    private static final float SWATCH_MIN = 0.03f;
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
            photo = PartImages.take(ResourceLocation.parse(clue.species()), clue.type() == Clue.SHINY ? Set.of("shiny") : Set.of(), part);
        } catch (Exception e) {
            CobblemonMysteryDoors.LOGGER.error("Photo impossible : {} de {}", part, clue.species(), e);
            return List.of();
        }
        if (photo == null) return List.of();
        if (clue.type() == Clue.INVERTED) {
            invert(photo);
            List<Image> zooms = zooms(photo).stream().map(ClueImages::upload).toList();
            photo.close();
            return zooms;
        }
        if (clue.type() == Clue.SHINY) {
            Image palette = upload(palette(photo));
            photo.close();
            return List.of(palette);
        }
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

    private static void invert(NativeImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) image.setPixelRGBA(x, y, image.getPixelRGBA(x, y) ^ 0xFFFFFF);
        }
    }

    /** Gros plans carrés sur l'endroit le plus coloré du corps, de plus en plus larges mais jamais le Pokémon entier. */
    private static List<NativeImage> zooms(NativeImage photo) {
        int longest = Math.max(photo.getWidth(), photo.getHeight());
        int size = Math.max(8, Math.round(longest * ZOOM_STEPS[0])), step = Math.max(1, size / 4);
        int bestX = photo.getWidth() / 2, bestY = photo.getHeight() / 2;
        double best = -1;
        for (int y = 0; y + size <= photo.getHeight(); y += step) {
            for (int x = 0; x + size <= photo.getWidth(); x += step) {
                double score = interest(photo, x, y, size);
                if (score <= best) continue;
                best = score;
                bestX = x + size / 2;
                bestY = y + size / 2;
            }
        }
        List<NativeImage> out = new ArrayList<>();
        for (float part : ZOOM_STEPS) {
            int side = Math.max(8, Math.round(longest * part));
            NativeImage zoom = new NativeImage(side, side, true);
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    int px = bestX - side / 2 + x, py = bestY - side / 2 + y;
                    if (px >= 0 && py >= 0 && px < photo.getWidth() && py < photo.getHeight()) zoom.setPixelRGBA(x, y, photo.getPixelRGBA(px, py));
                }
            }
            out.add(zoom);
        }
        return out;
    }

    /** Variété des couleurs dans un carré, réduite s'il déborde du corps. */
    private static double interest(NativeImage photo, int left, int top, int size) {
        double sum = 0, squares = 0;
        int filled = 0, seen = 0;
        for (int y = top; y < top + size; y += 2) {
            for (int x = left; x < left + size; x += 2) {
                seen++;
                int c = photo.getPixelRGBA(x, y);
                if ((c >>> 24) <= 127) continue;
                filled++;
                double light = (c & 255) + (c >> 8 & 255) * 2 + (c >> 16 & 255);
                sum += light;
                squares += light * light;
            }
        }
        if (filled == 0) return 0;
        double covered = filled / (double) seen;
        return (1 + squares / filled - sum / filled * (sum / filled)) * Math.pow(covered, 6);
    }

    /** Les couleurs dominantes de la photo, en bandes d'autant plus larges que la couleur est présente. */
    private static NativeImage palette(NativeImage photo) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int y = 0; y < photo.getHeight(); y++) {
            for (int x = 0; x < photo.getWidth(); x++) {
                int c = photo.getPixelRGBA(x, y);
                if ((c >>> 24) > 127) counts.merge(c & 0xF8F8F8, 1, Integer::sum);
            }
        }
        List<Integer> colors = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        counts.entrySet().stream().sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed()).forEach(e -> {
            int nearest = -1;
            for (int i = 0; i < colors.size(); i++) {
                if (nearest < 0 || distance(e.getKey(), colors.get(i)) < distance(e.getKey(), colors.get(nearest))) nearest = i;
            }
            if (nearest < 0 || colors.size() < SWATCHES && distance(e.getKey(), colors.get(nearest)) > SWATCH_DISTANCE) {
                colors.add(e.getKey());
                weights.add(e.getValue());
            } else weights.set(nearest, weights.get(nearest) + e.getValue());
        });
        int total = weights.stream().mapToInt(Integer::intValue).sum();
        for (int i = colors.size() - 1; i > 0; i--) {
            if (weights.get(i) >= total * SWATCH_MIN) continue;
            colors.remove(i);
            weights.remove(i);
        }
        int[] widths = weights.stream().mapToInt(w -> 14 + w * 60 / total).toArray();
        NativeImage out = new NativeImage(java.util.Arrays.stream(widths).sum() + 2 * (widths.length - 1), 44, true);
        int left = 0;
        for (int i = 0; i < widths.length; i++) {
            out.fillRect(left, 0, widths[i], out.getHeight(), colors.get(i) | 0xFF000000);
            left += widths[i] + 2;
        }
        return out;
    }

    private static int distance(int a, int b) {
        int d = 0;
        for (int shift = 0; shift < 24; shift += 8) d += Math.abs((a >> shift & 255) - (b >> shift & 255));
        return d;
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
