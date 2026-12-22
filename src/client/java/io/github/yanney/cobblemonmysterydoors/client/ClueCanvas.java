package io.github.yanney.cobblemonmysterydoors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.yanney.cobblemonmysterydoors.clue.Clue;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Dessine un indice dans un rectangle, avec les mêmes coordonnées qu'une interface (y vers le bas). Sert à la fois
 * aux écrans posés au-dessus des portes et au menu de choix.
 */
final class ClueCanvas {
    static final int WHITE = 0xFFFFFFFF, SOFT = 0xFFB8C4D8, GOLD = 0xFFFFC83D;
    /** Écart entre deux couches, pour qu'elles ne se mélangent pas à l'écran. */
    private static final float LAYER = 0.3f;

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final Font font = Minecraft.getInstance().font;

    ClueCanvas(PoseStack pose, MultiBufferSource buffers) {
        this.pose = pose;
        this.buffers = buffers;
    }

    void raise() {
        pose.translate(0, 0, LAYER);
    }

    void fill(float x, float y, float w, float h, int argb) {
        Matrix4f m = pose.last().pose();
        VertexConsumer c = buffers.getBuffer(RenderType.textBackground());
        c.addVertex(m, x, y, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x, y + h, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x + w, y + h, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x + w, y, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    void image(ResourceLocation texture, float x, float y, float w, float h) {
        Matrix4f m = pose.last().pose();
        VertexConsumer c = buffers.getBuffer(RenderType.text(texture));
        c.addVertex(m, x, y, 0).setColor(-1).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x, y + h, 0).setColor(-1).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x + w, y + h, 0).setColor(-1).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
        c.addVertex(m, x + w, y, 0).setColor(-1).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
    }

    private void line(FormattedCharSequence text, float x, float y, int color) {
        font.drawInBatch(text, x, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    /** Texte centré dans le rectangle, le plus gros possible. */
    void text(Component text, float x, float y, float w, float h, float maxScale, int color) {
        int longest = 1;
        for (String word : text.getString().split("\\s+")) longest = Math.max(longest, font.width(word));
        // Un mot plus large que la place serait coupé en deux par split : on part d'une taille où il tient.
        float next = Math.min(maxScale, w / (longest + 1));
        while (true) {
            float scale = next;
            next *= 0.9f;
            List<FormattedCharSequence> lines = font.split(text, Math.max(20, (int) (w / scale)));
            boolean fits = lines.size() * font.lineHeight * scale <= h && lines.stream().allMatch(l -> font.width(l) * scale <= w);
            if (!fits && scale > 0.3f) continue;
            pose.pushPose();
            pose.translate(x + w / 2, y + (h - lines.size() * font.lineHeight * scale) / 2, 0);
            pose.scale(scale, scale, 1f);
            for (int i = 0; i < lines.size(); i++) line(lines.get(i), -font.width(lines.get(i)) / 2f, i * font.lineHeight + 1, color);
            pose.popPose();
            return;
        }
    }

    private void item(ItemStack stack, float cx, float cy, float size) {
        pose.pushPose();
        pose.translate(cx, cy, 1);
        // Presque plat : l'objet reste collé à l'écran.
        pose.scale(size, -size, 1f);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
        pose.popPose();
    }

    void clue(ClueView clue, float x, float y, float w, float h, float progress, boolean crying) {
        switch (clue.type()) {
            case EMOJI -> {
                List<String> keys = clue.keys();
                float size = Math.min(h * 0.8f, w / (keys.size() + 0.3f)), gap = size * 0.1f;
                float left = x + (w - keys.size() * size) / 2;
                for (int i = 0; i < keys.size(); i++) {
                    image(ClueImages.emoji(keys.get(i)), left + i * size + gap / 2, y + (h - size) / 2 + gap / 2, size - gap, size - gap);
                }
            }
            case EYES, TAIL, FEET, SHADOW, SHINY, INVERTED -> {
                if (clue.type() == Clue.SHADOW) {
                    // Une silhouette noire a besoin d'un fond clair.
                    fill(x, y, w, h, 0xFFE8D9A8);
                    raise();
                }
                ClueImages.Image img = ClueImages.of(clue, progress);
                if (img == null) {
                    text(Component.literal("?"), x, y, w, h, 5f, SOFT);
                    return;
                }
                float k = Math.min(w * 0.92f / img.width(), h * 0.92f / img.height());
                image(img.texture(), x + (w - img.width() * k) / 2, y + (h - img.height() * k) / 2, img.width() * k, img.height() * k);
            }
            case CRY -> {
                // Haut-parleur et ondes, allumées pendant que le cri est joué.
                float u = h / 16, cx = x + w / 2, cy = y + h / 2;
                fill(cx - 5 * u, cy - 1.5f * u, 2 * u, 3 * u, WHITE);
                for (int i = 0; i < 3; i++) fill(cx - (3 - i) * u, cy - (2.5f + i) * u, u, (5 + 2 * i) * u, WHITE);
                for (int i = 0; i < 3; i++) {
                    fill(cx + (1.5f + 1.7f * i) * u, cy - (1.5f + i) * u, 0.7f * u, (3 + 2 * i) * u, crying ? GOLD : 0xFF56617A);
                }
            }
            case LOOT -> {
                List<ItemStack> stacks = new ArrayList<>();
                for (String k : clue.keys()) stacks.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(k))));
                float size = Math.min(h * 0.75f, w / (stacks.size() + 0.4f));
                float left = x + (w - stacks.size() * size) / 2;
                for (int i = 0; i < stacks.size(); i++) item(stacks.get(i), left + (i + 0.5f) * size, y + h / 2, size * 0.85f);
            }
            case MUSIC -> {
                // Croche et ondes, allumées pendant que la musique est jouée.
                float u = h / 16, cx = x + w / 2, cy = y + h / 2;
                fill(cx - 7 * u, cy + 2 * u, 4 * u, 3 * u, WHITE);
                fill(cx - 4 * u, cy - 6 * u, u, 9 * u, WHITE);
                fill(cx - 3 * u, cy - 6 * u, 2 * u, 2 * u, WHITE);
                fill(cx - u, cy - 4 * u, u, 2 * u, WHITE);
                float[] bars = {4, 8, 6, 9, 3};
                for (int i = 0; i < bars.length; i++) {
                    fill(cx + (2 + 1.5f * i) * u, cy + (4 - bars[i]) * u, u, bars[i] * u, crying ? GOLD : 0xFF56617A);
                }
            }
            case MOVESET -> {
                float row = h / clue.lines().size();
                for (int i = 0; i < clue.lines().size(); i++) text(clue.lines().get(i), x, y + i * row, w, row, 2f, WHITE);
            }
            case ABILITY -> {
                text(clue.lines().get(0), x, y, w, h * 0.38f, 2.5f, WHITE);
                text(clue.lines().get(1), x, y + h * 0.4f, w, h * 0.58f, 1.1f, SOFT);
            }
            case CATEGORY -> text(clue.lines().get(0), x, y, w, h, 3f, WHITE);
            case TRAINER, MOVE, LANGUAGE, NUMBER -> {
                text(clue.lines().get(0), x, y + h * 0.1f, w, h * 0.45f, 3f, WHITE);
                text(clue.lines().get(1), x, y + h * 0.58f, w, h * 0.32f, 1.5f, SOFT);
            }
            case DEX -> text(clue.lines().get(0), x, y, w, h, 1.4f, WHITE);
        }
    }
}
