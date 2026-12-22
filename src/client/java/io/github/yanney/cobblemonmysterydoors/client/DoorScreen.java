package io.github.yanney.cobblemonmysterydoors.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.mojang.blaze3d.platform.Lighting;
import io.github.yanney.cobblemonmysterydoors.clue.ClueView;
import io.github.yanney.cobblemonmysterydoors.clue.FrenchNames;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import io.github.yanney.cobblemonmysterydoors.network.PickPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Une porte vue de près : son indice en grand, le nom à deviner et le choix. */
class DoorScreen extends Screen {
    private static final int W = 260, H = 214, CLUE_H = 112;
    private static final int SUGGESTIONS = 4;
    /** Noms français, triés, préparés une fois par session. */
    private static List<String> names;

    private final int door;
    private int px, py;
    private EditBox guess;
    private String typed = "";
    private List<String> matches = List.of();
    private FairButton secondClue, replay;

    DoorScreen(int door) {
        super(Component.translatable("door.cobblemonmysterydoors.title", door + 1));
        this.door = door;
    }

    @Override
    protected void init() {
        px = (width - W) / 2;
        py = (height - H) / 2;
        int bottom = py + H - 28;
        boolean bet = Board.get().bet();
        if (bet) {
            guess = new EditBox(font, px + 12, py + CLUE_H + 39, 118, 18, Component.translatable("door.cobblemonmysterydoors.guess"));
            guess.setMaxLength(PickPayload.MAX_GUESS);
            guess.setHint(Component.translatable("door.cobblemonmysterydoors.guess"));
            guess.setValue(typed);
            guess.setResponder(this::suggest);
            addRenderableWidget(guess);
            setInitialFocus(guess);
        }
        addRenderableWidget(new FairButton(px + W - 112, bottom, 100, 20, Component.translatable("door.cobblemonmysterydoors.choose"),
                b -> choose(), FairButton.Look.CLOTH));
        secondClue = addRenderableWidget(new FairButton(px + 12, bottom, 100, 20, Component.translatable("door.cobblemonmysterydoors.second_clue"),
                b -> ClientPlayNetworking.send(new PickPayload(door, true, "")), FairButton.Look.WOOD));
        replay = addRenderableWidget(new FairButton(px + W / 2 - 45, py + 22 + CLUE_H - 24, 90, 18,
                Component.translatable("door.cobblemonmysterydoors.replay"), b -> replay(), FairButton.Look.WOOD));
        refresh();
    }

    private static List<String> names() {
        if (names == null) names = PokemonSpecies.getImplemented().stream().map(FrenchNames::of).distinct().sorted().toList();
        return names;
    }

    private void suggest(String text) {
        typed = text;
        String t = FrenchNames.simplify(text);
        List<String> start = new ArrayList<>(), inside = new ArrayList<>();
        if (t.length() >= 2) {
            for (String n : names()) {
                String s = FrenchNames.simplify(n);
                if (s.startsWith(t)) start.add(n);
                else if (s.contains(t)) inside.add(n);
            }
        }
        start.addAll(inside);
        matches = start.size() > SUGGESTIONS ? List.copyOf(start.subList(0, SUGGESTIONS)) : start;
        if (matches.size() == 1 && matches.get(0).equals(text)) matches = List.of();
    }

    private void choose() {
        ClientPlayNetworking.send(new PickPayload(door, false, typed.trim()));
        onClose();
    }

    private ClueView sound() {
        BoardPayload.DoorView d = Board.mine(door);
        if (d == null) return null;
        if (d.clue().type().sound()) return d.clue();
        return d.extra().filter(e -> e.type().sound()).orElse(null);
    }

    private void replay() {
        ClueView c = sound();
        if (c != null) Board.replay(door, c);
    }

    private void refresh() {
        BoardPayload.DoorView d = Board.mine(door);
        // Le bouton n'existe que pour qui a tiré ce bonus.
        secondClue.visible = Board.get().secondClue() && d != null && d.extra().isEmpty();
        replay.visible = sound() != null;
    }

    @Override
    public void tick() {
        // Temps écoulé, manche suivante ou porte fermée à clé : le choix n'est plus possible.
        BoardPayload.DoorView d = Board.mine(door);
        if (!Board.get().picking() || d == null || d.mark() == BoardPayload.LOCKED) onClose();
        else refresh();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        FairGui.paper(g, px, py, W, H, FairGui.PAPER, FairGui.PAPER_DARK);
        FairGui.pin(g, px + 6, py + 5, 0xFFD8443A);
        FairGui.pin(g, px + W - 10, py + 5, 0xFF3F7FD8);
        g.drawString(font, title, px + 16, py + 8, FairGui.PAPER_INK, false);
        int s = Board.secondsLeft();
        String time = FairGui.clock(s);
        g.drawString(font, time, px + W - 16 - font.width(time), py + 8, s <= 10 ? FairGui.PAPER_VALUE : FairGui.PAPER_INK, false);
        g.fill(px + 11, py + 21, px + W - 11, py + 23 + CLUE_H, FairGui.INK);
        g.fill(px + 12, py + 22, px + W - 12, py + 22 + CLUE_H, 0xFF2B2240);
        BoardPayload.DoorView d = Board.mine(door);
        if (d == null) return;
        if (d.mark() == BoardPayload.TRAP) {
            g.drawString(font, Component.translatable("door.cobblemonmysterydoors.trap"), px + 24 + font.width(title), py + 8, FairGui.PAPER_VALUE, false);
        }
        g.pose().pushPose();
        ClueCanvas c = new ClueCanvas(g.pose(), g.bufferSource());
        int x = px + 14, y = py + 24, w = W - 28, h = CLUE_H - 4;
        // Place du bouton « réécouter » sous le haut-parleur.
        int room = sound() == null ? h : h - 22;
        boolean crying = Board.crying(Board.get().lane(), door);
        if (d.extra().isPresent()) {
            c.clue(d.clue(), x, y, w / 2f - 3, room, Board.progress(Board.get().lane()), crying);
            c.fill(x + w / 2f - 0.5f, y, 1, h, FairGui.CLOTH);
            c.clue(d.extra().get(), x + w / 2f + 3, y, w / 2f - 3, room, Board.progress(Board.get().lane()), crying);
        } else {
            c.clue(d.clue(), x, y, w, room, Board.progress(Board.get().lane()), crying);
        }
        Lighting.setupForFlatItems();
        g.flush();
        Lighting.setupFor3DItems();
        g.pose().popPose();
        Component help = d.extra().isPresent()
                ? Component.empty().append(d.clue().type().title()).append(" + ").append(d.extra().get().type().title())
                : d.clue().type().title();
        // Deux noms d'indices peuvent dépasser la place à gauche des propositions : on réduit au lieu de couper.
        float scale = Math.min(1f, (W / 2f - 12) / font.width(help));
        g.pose().pushPose();
        g.pose().translate(px + 12, py + CLUE_H + 27 + 4 * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, help, 0, 0, FairGui.PAPER_VALUE, false);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (guess == null) return;
        for (int i = 0; i < matches.size(); i++) {
            int y = suggestionY(i);
            boolean hover = overSuggestion(mouseX, mouseY) == i;
            g.fill(suggestionX(), y, px + W - 12, y + 11, hover ? FairGui.shade(FairGui.CLOTH, 1.2f) : FairGui.CLOTH);
            g.drawString(font, font.plainSubstrByWidth(matches.get(i), W / 2 - 24), suggestionX() + 3, y + 2, FairGui.CREAM, false);
        }
        if (matches.isEmpty()) {
            int y = py + CLUE_H + 28;
            for (var line : font.split(Component.translatable("door.cobblemonmysterydoors.bet_help"), W / 2 - 18)) {
                g.drawString(font, line, suggestionX(), y, FairGui.PAPER_INK, false);
                y += 10;
            }
        }
    }

    private int suggestionX() {
        return px + W / 2 + 6;
    }

    private int suggestionY(int i) {
        return py + CLUE_H + 27 + i * 12;
    }

    private int overSuggestion(double mouseX, double mouseY) {
        for (int i = 0; i < matches.size(); i++) {
            if (mouseX >= suggestionX() && mouseX < px + W - 12 && mouseY >= suggestionY(i) && mouseY < suggestionY(i) + 11) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = overSuggestion(mouseX, mouseY);
        if (i >= 0) {
            guess.setValue(matches.get(i));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Tab ou Entrée complète avec la première proposition ; choisir la porte reste un clic volontaire. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_ENTER) && !matches.isEmpty()) {
            guess.setValue(matches.get(0));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
