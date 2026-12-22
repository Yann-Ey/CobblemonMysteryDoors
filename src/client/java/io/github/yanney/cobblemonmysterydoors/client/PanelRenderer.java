package io.github.yanney.cobblemonmysterydoors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.yanney.cobblemonmysterydoors.game.Plateau;
import io.github.yanney.cobblemonmysterydoors.network.BoardPayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Les écrans d'indices au-dessus des portes. */
final class PanelRenderer {
    private static final float SCALE = 0.06f;
    private static final int W = 124, H = 84, BORDER = 3, TITLE = 12;
    private static final int FRAME = FairGui.INK, SCREEN = 0xFF2B2240, CLOTH = FairGui.CLOTH, CHOSEN = 0xFFFFC83D;
    private static final double MAX_DISTANCE = 96;

    private PanelRenderer() {}

    static void render(WorldRenderContext context) {
        BoardPayload board = Board.get();
        if (board.lanes().isEmpty() || context.consumers() == null || context.world().dimension() != Level.OVERWORLD) return;
        Vec3 camera = context.camera().getPosition();
        if (camera.distanceTo(Vec3.atCenterOf(board.origin())) > MAX_DISTANCE) return;
        PoseStack pose = context.matrixStack();
        for (BoardPayload.LaneView lane : board.lanes()) {
            for (int d = 0; d < lane.doors().size(); d++) {
                BlockPos at = Plateau.door(board.origin(), lane.index(), d);
                pose.pushPose();
                pose.translate(at.getX() + 0.5 - camera.x, at.getY() + Plateau.PANEL_Y - camera.y, at.getZ() + Plateau.PANEL_Z - camera.z);
                // L'écran regarde vers les joueurs, au nord.
                pose.mulPose(Axis.YP.rotationDegrees(Plateau.panelYaw(d)));
                pose.scale(SCALE, -SCALE, SCALE);
                pose.translate(-W / 2f, -H / 2f, 0);
                panel(new ClueCanvas(pose, context.consumers()), board, lane, d);
                pose.popPose();
            }
        }
    }

    private static void panel(ClueCanvas c, BoardPayload board, BoardPayload.LaneView lane, int index) {
        BoardPayload.DoorView door = lane.doors().get(index);
        boolean crying = Board.crying(lane.index(), index);
        c.fill(-1, -1, W + 2, H + 2, FRAME);
        c.raise();
        c.fill(0, 0, W, H, door.chosen() ? CHOSEN : CLOTH);
        c.raise();
        c.fill(BORDER, BORDER, W - 2 * BORDER, H - 2 * BORDER, SCREEN);
        c.raise();
        Component title = door.open() ? door.label() : Component.literal(String.valueOf(index + 1)).append(" · ").append(door.clue().type().title());
        boolean trap = door.mark() == BoardPayload.TRAP;
        if (trap) title = Component.literal(String.valueOf(index + 1)).append(" · ").append(Component.translatable("door.cobblemonmysterydoors.trap"));
        c.text(title, BORDER + 2, BORDER + 1, W - 2 * BORDER - 4, TITLE, 1.2f, trap ? FairGui.RED : door.open() ? ClueCanvas.GOLD : ClueCanvas.SOFT);
        float x = BORDER + 3, y = BORDER + TITLE + 1, w = W - 2 * x, h = H - y - BORDER - 3;
        if (door.mark() == BoardPayload.LOCKED) {
            c.text(Component.translatable("door.cobblemonmysterydoors.locked"), x, y, w, h, 2.5f, FairGui.RED);
        } else if (door.extra().isPresent()) {
            c.clue(door.clue(), x, y, w / 2 - 2, h, Board.progress(lane.index()), crying);
            c.fill(x + w / 2 - 0.5f, y, 1, h, CLOTH);
            c.clue(door.extra().get(), x + w / 2 + 2, y, w / 2 - 2, h, Board.progress(lane.index()), false);
        } else {
            c.clue(door.clue(), x, y, w, h, Board.progress(lane.index()), crying);
        }
    }
}
