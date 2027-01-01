package za.co.neroland.neropower.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import za.co.neroland.nerotech.machine.NeroTechMachineBlock;

import za.co.neroland.neropower.city.GridBoardBlockEntity;
import za.co.neroland.neropower.city.GridStage;
import za.co.neroland.neropower.city.GridView;

/**
 * The Grid Board's picture: the stored reserve in percent as large figures over a bar, both in the colour of the
 * grid's stage, and a column for each district that fills with what it gets of what it asks for. A district that was
 * shed shows a red foot, one that is switched off a grey one. Past 24 blocks the figures go, past 48 everything.
 */
public class GridBoardRenderer implements BlockEntityRenderer<GridBoardBlockEntity, GridBoardRenderer.State> {

    private static final float Z = 14.0F / 16.0F - 0.004F;
    private static final float LAYER = 0.002F;
    private static final float UV0 = 0.25F;
    private static final float UV1 = 0.75F;
    private static final int TROUGH = 0x141B24;
    private static final int OFF = 0x59636F;
    private static final int GREEN = 0x3CB043;
    private static final int AMBER = 0xE0B33A;
    private static final int ORANGE = 0xFF8A28;
    private static final int RED = 0xFF3824;
    /** Which of the seven strokes a figure lights: top, upper left, upper right, middle, lower left, lower right, foot. */
    private static final int[] FIGURES = {0b1110111, 0b0100100, 0b1011101, 0b1101101, 0b0101110, 0b1101011, 0b1111011,
            0b0100101, 0b1111111, 0b1101111};

    /** What one frame draws. */
    public static class State extends BlockEntityRenderState {
        boolean visible;
        boolean figures;
        boolean formed;
        int percent;
        int rgb;
        final float[] fill = new float[8];
        final int[] tint = new int[8];
        Direction facing = Direction.NORTH;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** The block itself. NeoForge-only frustum hook, inert non-override on Fabric/Forge. */
    public AABB getRenderBoundingBox(GridBoardBlockEntity board) {
        return new AABB(board.getBlockPos());
    }

    @Override
    public void extractRenderState(GridBoardBlockEntity board, State state, float partialTick, Vec3 cameraPos,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(board, state, partialTick, cameraPos, breakProgress);
        state.facing = board.getBlockState().getValue(NeroTechMachineBlock.FACING);
        double distance = board.getBlockPos().distToCenterSqr(cameraPos.x, cameraPos.y, cameraPos.z);
        state.visible = distance <= 48.0 * 48.0;
        state.figures = distance <= 24.0 * 24.0;
        GridView view = board.shown();
        state.formed = view.formed();
        state.percent = view.capacity() <= 0L ? 0
                : (int) Math.max(0L, Math.min(100L, Math.round(100.0 * view.reserve() / view.capacity())));
        state.rgb = colour(view.stage());
        for (int i = 0; i < state.fill.length; i++) {
            GridView.Line line = i < view.districts().length ? view.districts()[i] : GridView.Line.NONE;
            if (!line.present()) {
                state.fill[i] = -1.0F;
                continue;
            }
            boolean lit = line.on() && !line.cut();
            state.fill[i] = !lit ? 0.0F : line.demand() <= 0L ? 1.0F
                    : (float) Math.min(1.0, (double) line.flow() / line.demand());
            state.tint[i] = line.cut() ? RED : line.on() ? GREEN : OFF;
        }
    }

    private static int colour(GridStage stage) {
        return switch (stage) {
            case NORMAL -> GREEN;
            case WARNING -> AMBER;
            case SHEDDING -> ORANGE;
            case BLACKOUT -> RED;
        };
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (!state.visible || !state.formed) {
            return;
        }
        boolean figures = state.figures;
        int percent = state.percent;
        int rgb = state.rgb;
        float[] fill = state.fill.clone();
        int[] tint = state.tint.clone();
        poseStack.pushPose();
        PowerRenderHelper.rotateToFacing(poseStack, state.facing);
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(PowerRenderHelper.LAMP_TEX),
                (pose, c) -> {
                    plate(c, pose, 2.0F, 8.0F, 12.0F, 1.0F, TROUGH, 0);
                    plate(c, pose, 2.0F, 8.0F, 12.0F * percent / 100.0F, 1.0F, rgb, 1);
                    for (int i = 0; i < fill.length; i++) {
                        if (fill[i] < 0.0F) {
                            continue;
                        }
                        float x = 2.0F + i * 1.5F;
                        plate(c, pose, x, 2.0F, 1.2F, 5.0F, TROUGH, 0);
                        plate(c, pose, x, 2.0F, 1.2F, 0.5F, tint[i], 1);
                        plate(c, pose, x, 2.5F, 1.2F, 4.5F * fill[i], PowerRenderHelper.dim(tint[i], 0.8F), 1);
                    }
                    if (figures) {
                        number(c, pose, percent, rgb);
                    }
                });
        poseStack.popPose();
    }

    /** The percentage, centred over the bar: figures of 2 by 3.6 pixels and a percent sign. */
    private static void number(VertexConsumer c, PoseStack.Pose pose, int percent, int rgb) {
        String figures = Integer.toString(percent);
        float x = 8.0F - (figures.length() * 2.6F + 2.0F) / 2.0F;
        for (int i = 0; i < figures.length(); i++) {
            int lit = FIGURES[figures.charAt(i) - '0'];
            stroke(c, pose, lit, 0, x, 13.2F, 2.0F, 0.4F, rgb);
            stroke(c, pose, lit, 1, x, 11.8F, 0.4F, 1.8F, rgb);
            stroke(c, pose, lit, 2, x + 1.6F, 11.8F, 0.4F, 1.8F, rgb);
            stroke(c, pose, lit, 3, x, 11.6F, 2.0F, 0.4F, rgb);
            stroke(c, pose, lit, 4, x, 10.0F, 0.4F, 1.8F, rgb);
            stroke(c, pose, lit, 5, x + 1.6F, 10.0F, 0.4F, 1.8F, rgb);
            stroke(c, pose, lit, 6, x, 10.0F, 2.0F, 0.4F, rgb);
            x += 2.6F;
        }
        plate(c, pose, x, 12.8F, 0.6F, 0.6F, rgb, 1);
        plate(c, pose, x + 1.2F, 10.2F, 0.6F, 0.6F, rgb, 1);
        for (int i = 0; i < 4; i++) {
            plate(c, pose, x + 0.2F + i * 0.35F, 10.6F + i * 0.6F, 0.4F, 0.6F, rgb, 1);
        }
    }

    private static void stroke(VertexConsumer c, PoseStack.Pose pose, int lit, int bit, float x, float y, float w, float h,
            int rgb) {
        if ((lit >> bit & 1) != 0) {
            plate(c, pose, x, y, w, h, rgb, 1);
        }
    }

    /** A flat patch in pixels as the viewer sees the board: {@code x} from the left, {@code y} from the foot. */
    private static void plate(VertexConsumer c, PoseStack.Pose pose, float x, float y, float w, float h, int rgb, int layer) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        float x1 = (16.0F - x) / 16.0F;
        float x0 = (16.0F - x - w) / 16.0F;
        float y0 = y / 16.0F;
        float y1 = (y + h) / 16.0F;
        float z = Z - layer * LAYER;
        PowerRenderHelper.face(c, pose, PowerRenderHelper.FULL_BRIGHT, rgb, 0, 0, -1,
                x0, y0, z, UV1, UV1, x0, y1, z, UV1, UV0, x1, y1, z, UV0, UV0, x1, y0, z, UV0, UV1);
    }
}
