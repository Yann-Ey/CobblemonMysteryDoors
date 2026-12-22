package io.github.yanney.cobblemonmysterydoors.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import io.github.yanney.cobblemonmysterydoors.client.FairGui.Sprite;
import io.github.yanney.cobblemonmysterydoors.network.HudPayload;
import io.github.yanney.cobblemonmysterydoors.network.NoticePayload;
import io.github.yanney.cobblemonmysterydoors.network.SignPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Ce qui s'affiche par-dessus le jeu pendant une partie, sans cadre ni bois :
 * <ul>
 *   <li>en haut, les manches et le chrono ;</li>
 *   <li>en bas à droite, la tête de chaque joueur et le bonus et le malus qu'il lui reste ;</li>
 *   <li>juste au-dessus, les notifications : une icône et deux ou trois mots.</li>
 * </ul>
 * Seules les grandes annonces sont sur une enseigne en bois. La touche H cache tout, et rien ne s'affiche en combat.
 */
final class GameHud {
    private static final int MAX_NOTES = 5, NOTE_H = 18, FADE = 10, CHIP = 11, CHIP_GAP = 16;
    private static final int DONE = 0xFF58A84C, NOW = 0xFFFFD45A, NEXT = 0xFF5C3E26;
    /** Durée de la descente et de la remontée de l'enseigne. */
    private static final int SIGN_MOVE = 8;

    private static final class Note {
        final NoticePayload payload;
        final ItemStack icon;
        int age;

        Note(NoticePayload payload) {
            this.payload = payload;
            this.icon = item(payload.item());
        }
    }

    private static HudPayload hud = HudPayload.none();
    private static int left;
    private static boolean visible = true;
    private static final List<Note> NOTES = new ArrayList<>();
    private static SignPayload sign;
    private static int signAge;

    private GameHud() {}

    static boolean running() {
        return hud.running();
    }

    static void toggle() {
        visible = !visible;
    }

    static void receive(HudPayload payload) {
        hud = payload;
        left = payload.ticksLeft();
        // Au stade, l'aide de la préparation n'a plus de sens.
        if (payload.running() && payload.round() == payload.rounds() && left < 0) NOTES.clear();
    }

    static void receive(NoticePayload payload) {
        NOTES.add(new Note(payload));
        if (NOTES.size() > MAX_NOTES) NOTES.remove(0);
    }

    static void receive(SignPayload payload) {
        if (payload.ticks() > 0) {
            sign = payload;
            signAge = 0;
        } else if (sign != null) {
            signAge = Math.max(signAge, sign.ticks());
        }
    }

    static void disconnect() {
        hud = HudPayload.none();
        NOTES.clear();
        sign = null;
    }

    static void tick() {
        if (left > 0) left--;
        NOTES.removeIf(n -> ++n.age >= n.payload.ticks());
        if (sign != null && ++signAge >= sign.ticks() + SIGN_MOVE) sign = null;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!visible || mc.options.hideGui || mc.player == null) return;
        // En combat, l'interface de Cobblemon prend toute la place.
        if (CobblemonClient.INSTANCE.getBattle() == null) {
            if (hud.running()) {
                renderRounds(g, mc.font);
                renderPlayers(g);
            }
            renderNotes(g, mc.font, delta.getGameTimeDeltaPartialTick(false));
        }
        if (sign != null) renderSign(g, mc.font, delta.getGameTimeDeltaPartialTick(false));
    }

    /** Une case par manche : verte une fois jouée, dorée pour celle en cours, étoile pour la porte dorée. */
    private static void renderRounds(GuiGraphics g, Font font) {
        int n = hud.rounds(), x = (g.guiWidth() - (n - 1) * CHIP_GAP - CHIP) / 2, y = 5;
        for (int i = 0; i < n; i++) {
            int cx = x + i * CHIP_GAP;
            g.fill(cx, y, cx + CHIP, y + CHIP, FairGui.INK);
            g.fill(cx + 1, y + 1, cx + CHIP - 1, y + CHIP - 1, i < hud.round() ? DONE : i == hud.round() ? NOW : NEXT);
            if (hud.golden() && i == n - 1) {
                FairGui.sprite(g, Sprite.STAR, cx + 1, y + 1);
            } else {
                String s = String.valueOf(i + 1);
                g.drawString(font, s, cx + (CHIP - font.width(s)) / 2 + 1, y + 2,
                        i == hud.round() ? FairGui.INK : i < hud.round() ? FairGui.CREAM : 0xFFB89A74, false);
            }
        }
        if (left < 0) return;
        int seconds = (left + 19) / 20;
        FairGui.centered(g, font, FairGui.clock(seconds), g.guiWidth() / 2, y + CHIP + 5, seconds <= 10 ? FairGui.RED : FairGui.CREAM);
    }

    private static void renderPlayers(GuiGraphics g) {
        int rows = hud.players().size();
        for (int i = 0; i < rows; i++) {
            HudPayload.Player p = hud.players().get(i);
            int x = g.guiWidth() - 5, y = g.guiHeight() - 4 - (rows - i) * 17;
            for (int k = p.jokers().size() - 1; k >= 0; k--) {
                x -= 17;
                g.renderItem(item(p.jokers().get(k)), x, y);
            }
            if (!p.jokers().isEmpty()) FairGui.face(g, p.name(), x - 13, y + 3, 1);
        }
    }

    private static void renderNotes(GuiGraphics g, Font font, float partial) {
        // La plus récente en bas, au-dessus des jokers : plus haut, elles cacheraient les indices.
        int y = g.guiHeight() - 46 - NOTE_H * NOTES.size();
        for (Note n : NOTES) {
            float age = n.age + partial, end = n.payload.ticks() - age;
            int right = g.guiWidth() - 6;
            int w = font.width(n.payload.text()) + (n.payload.player().isEmpty() ? 0 : 14) + (n.icon.isEmpty() ? 0 : 20);
            // Arrive du bord droit, et y repart.
            float out = Math.max(0, 1 - Math.min(age, end) / FADE);
            int x = right - w + Math.round(out * out * (w + 8));
            if (!n.icon.isEmpty()) {
                g.renderItem(n.icon, x, y);
                x += 20;
            }
            if (!n.payload.player().isEmpty()) {
                FairGui.face(g, n.payload.player(), x, y + 3, 1);
                x += 14;
            }
            var color = n.payload.text().getStyle().getColor();
            FairGui.text(g, font, n.payload.text().getString(), x, y + 4, color == null ? FairGui.CREAM : 0xFF000000 | color.getValue());
            y += NOTE_H;
        }
    }

    /** L'enseigne descend au bout de ses chaînes, puis remonte. Pendant les manches, elle s'arrête sous les indices. */
    private static void renderSign(GuiGraphics g, Font font, float partial) {
        String title = sign.title().getString(), sub = sign.subtitle().getString();
        int w = Math.max(font.width(title) * 2 + 24, font.width(sub) + 16), h = sub.isEmpty() ? 30 : 40;
        int x = (g.guiWidth() - w) / 2, rest = !Board.get().lanes().isEmpty() ? g.guiHeight() * 2 / 5
                : CobblemonClient.INSTANCE.getBattle() != null ? 22 : 36;
        float age = signAge + partial, t = Math.min(1, age / SIGN_MOVE);
        float up = age < sign.ticks() ? (1 - t) * (1 - t) - 0.06f * Mth.sin(t * Mth.PI)
                : Mth.square(Math.min(1, (age - sign.ticks()) / SIGN_MOVE));
        int y = rest - Math.round(up * (rest + h));
        FairGui.chain(g, x + 10, 0, y + 1);
        FairGui.chain(g, x + w - 13, 0, y + 1);
        FairGui.shadow(g, x, y, w, h);
        FairGui.board(g, x, y, w, h, true);
        var style = sign.title().getStyle().getColor();
        int color = style == null ? 0xFFFFC83D : 0xFF000000 | style.getValue();
        FairGui.bigTitle(g, font, title, x + (w - font.width(title) * 2) / 2, y + 8, color);
        if (!sub.isEmpty()) FairGui.centered(g, font, sub, x + w / 2, y + 28, FairGui.CREAM);
    }

    private static ItemStack item(String id) {
        ResourceLocation key = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return key == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
}
