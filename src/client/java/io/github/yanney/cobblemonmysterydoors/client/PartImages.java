package io.github.yanney.cobblemonmysterydoors.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.pose.Bone;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import kotlin.Unit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Photographie une partie seule d'un modèle Cobblemon (un œil, la queue, les pieds) ou le modèle entier.
 * Les modèles sont partagés par tout le jeu : ce qu'on cache ici est toujours remis en place juste après.
 */
public final class PartImages {
    public enum Part {
        EYE("(eye|pupil)s?_?(left|right)|(left|right)_(eye|pupil)|eyes?", 0, 40, 90),
        TAIL("(.*_)?tails?\\d*(_.*)?", 145, 90, 0),
        FEET("(.*_)?(foot|feet)\\d*(_.*)?", 35, 0, 90),
        WHOLE(null, 35);

        private final Pattern bones;
        final int[] yaws;

        Part(String regex, int... yaws) {
            this.bones = regex == null ? null : Pattern.compile(regex);
            this.yaws = yaws;
        }
    }

    /** Os d'expressions ou de repère : cachés par la tête en temps normal, ils cacheraient l'œil ici. */
    private static final Pattern IGNORED = Pattern.compile(
            "locator.*|.*(lid|emote|happy|sad|angry|expression|blink|hurt|recoil|closed|ditto|shock|sleep|unamused|brow).*");
    private static final int SIZE = 384;
    private static final float MARGIN = 1.06f;
    /** Tête visible autour des yeux, en part de la hauteur des yeux. */
    private static final float EYE_PADDING = 0.45f;

    private static TextureTarget target;

    private PartImages() {}

    /** Image recadrée sur ce qui est dessiné, ou null si cette espèce n'a pas cette partie. À appeler sur le fil de rendu. */
    public static NativeImage take(ResourceLocation speciesId, Set<String> aspects, Part part) {
        Species species = PokemonSpecies.getByIdentifier(speciesId);
        if (species == null) return null;
        FloatingState state = new FloatingState();
        state.setCurrentAspects(aspects);
        PosableModel model = VaryingModelRepository.INSTANCE.getPoser(speciesId, state);
        ResourceLocation texture = VaryingModelRepository.INSTANCE.getTexture(speciesId, state);
        RenderContext context = new RenderContext();
        model.setContext(context);
        context.put(RenderContext.Companion.getTEXTURE(), texture);
        context.put(RenderContext.Companion.getSCALE(), species.getForm(aspects).getBaseScale());
        context.put(RenderContext.Companion.getSPECIES(), speciesId);
        context.put(RenderContext.Companion.getASPECTS(), aspects);
        context.put(RenderContext.Companion.getRENDER_STATE(), RenderContext.RenderState.PROFILE);
        context.put(RenderContext.Companion.getPOSABLE_STATE(), state);
        context.put(RenderContext.Companion.getDO_QUIRKS(), false);
        state.setCurrentModel(model);
        state.setPoseToFirstSuitable(PoseType.PROFILE);
        state.updatePartialTicks(0f);

        List<ModelPart> hidden = new ArrayList<>();
        try {
            model.applyAnimations(null, state, 0f, 0f, 0f, 0f, 0f);
            if (part.bones != null && !isolate(model.getRootPart(), part, hidden)) return null;
            Bounds best = null;
            int yaw = 0;
            for (int candidate : part.yaws) {
                Bounds b = new Bounds();
                model.render(context, rotated(candidate), b, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                // L'ordre des angles donne la préférence : un autre angle doit montrer nettement plus.
                if (b.area > 0 && (best == null || b.area > best.area * 1.3f)) {
                    best = b;
                    yaw = candidate;
                }
            }
            if (best == null) return null;
            if (part == Part.EYE) {
                // Un œil seul n'est qu'un carré de couleur : on montre le regard, avec un peu de tête autour.
                reveal(hidden);
                best.pad(EYE_PADDING);
            }
            return shoot(model, state, context, texture, speciesId, best, yaw, part);
        } finally {
            reveal(hidden);
            model.setDefault();
        }
    }

    private static void reveal(List<ModelPart> hidden) {
        for (ModelPart p : hidden) p.skipDraw = false;
        hidden.clear();
    }

    private static PoseStack rotated(int yaw) {
        PoseStack stack = new PoseStack();
        stack.scale(1f, 1f, -1f);
        stack.mulPose(Axis.XP.rotationDegrees(yaw == 0 || Math.abs(yaw) == 90 ? 0 : 13));
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        return stack;
    }

    /** Cache tous les os sauf ceux demandés. Faux si le modèle n'en a aucun. */
    private static boolean isolate(Bone root, Part part, List<ModelPart> hidden) {
        List<ModelPart> kept = new ArrayList<>();
        mask(root, "", part, false, kept, hidden);
        return !kept.isEmpty();
    }

    private static void mask(Bone bone, String name, Part part, boolean inside, List<ModelPart> kept, List<ModelPart> hidden) {
        boolean ignored = IGNORED.matcher(name).matches();
        boolean match = !ignored && part.bones.matcher(name).matches();
        boolean keep = !ignored && (inside || match);
        if (bone instanceof ModelPart p) {
            if (keep && !p.isEmpty()) kept.add(p);
            if (!keep && !p.skipDraw) {
                p.skipDraw = true;
                hidden.add(p);
            }
        }
        for (Map.Entry<String, Bone> child : bone.getChildren().entrySet()) mask(child.getValue(), child.getKey(), part, keep, kept, hidden);
    }

    private static NativeImage shoot(PosableModel model, FloatingState state, RenderContext context, ResourceLocation texture,
                                     ResourceLocation species, Bounds b, int yaw, Part part) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null) target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        float half = Math.max(b.maxX - b.minX, b.maxY - b.minY) / 2f * MARGIN;
        float cx = (b.minX + b.maxX) / 2f, cy = (b.minY + b.maxY) / 2f;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        buffers.endBatch();
        target.setClearColor(0f, 0f, 0f, 0f);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.backupProjectionMatrix();
        // Même sens que les interfaces de Minecraft : y vers le bas.
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(cx - half, cx + half, cy + half, cy - half, -50f, 50f),
                VertexSorting.ORTHOGRAPHIC_Z);
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        RenderSystem.applyModelViewMatrix();
        try {
            Lighting.setupForEntityInInventory();
            RenderSystem.setShaderLights(new Vector3f(-1f, 1f, 1f), new Vector3f(1.3f, -1f, 1f));
            PoseStack stack = rotated(yaw);
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(texture));
            model.withLayerContext(buffers, state, VaryingModelRepository.INSTANCE.getLayers(species, state), () -> {
                model.render(context, stack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                buffers.endBatch();
                return Unit.INSTANCE;
            });
        } finally {
            Lighting.setupFor3DItems();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
        NativeImage image = new NativeImage(SIZE, SIZE, false);
        target.bindRead();
        image.downloadTexture(0, false);
        image.flipY();
        mc.getMainRenderTarget().bindWrite(true);
        return crop(image, part == Part.EYE ? b : null, half);
    }

    /** Coupe les bords vides. Rend null si l'image est vide. */
    private static NativeImage crop(NativeImage image, Bounds frame, float half) {
        if (frame != null) {
            // Le regard : exactement le cadre demandé, plus large que haut.
            int w = Math.max(1, Math.min(SIZE, Math.round((frame.maxX - frame.minX) / (2f * half) * SIZE)));
            int h = Math.max(1, Math.min(SIZE, Math.round((frame.maxY - frame.minY) / (2f * half) * SIZE)));
            NativeImage out = new NativeImage(w, h, false);
            image.copyRect(out, (SIZE - w) / 2, (SIZE - h) / 2, 0, 0, w, h, false, false);
            image.close();
            return out;
        }
        int minX = SIZE, minY = SIZE, maxX = -1, maxY = -1;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if ((image.getPixelRGBA(x, y) >>> 24) < 16) continue;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }
        if (maxX < 0) {
            image.close();
            return null;
        }
        NativeImage out = new NativeImage(maxX - minX + 1, maxY - minY + 1, false);
        image.copyRect(out, minX, minY, 0, 0, out.getWidth(), out.getHeight(), false, false);
        image.close();
        return out;
    }

    /** Mesure le modèle sans le dessiner : cadre et surface vue de face. */
    private static final class Bounds implements VertexConsumer {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        float area;
        private final float[] quad = new float[8];
        private int corner;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            quad[corner * 2] = x;
            quad[corner * 2 + 1] = y;
            if (++corner == 4) {
                corner = 0;
                float seen = ((quad[4] - quad[0]) * (quad[7] - quad[3]) - (quad[6] - quad[2]) * (quad[5] - quad[1])) / 2f;
                // Les faces de dos ne comptent pas : un œil de l'autre côté de la tête ne se voit pas.
                if (seen > 1e-6f) {
                    area += seen;
                    for (int i = 0; i < 8; i += 2) {
                        minX = Math.min(minX, quad[i]);
                        maxX = Math.max(maxX, quad[i]);
                        minY = Math.min(minY, quad[i + 1]);
                        maxY = Math.max(maxY, quad[i + 1]);
                    }
                }
            }
            return this;
        }

        void pad(float share) {
            float p = (maxY - minY) * share;
            minX -= p;
            maxX += p;
            minY -= p;
            maxY += p;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
