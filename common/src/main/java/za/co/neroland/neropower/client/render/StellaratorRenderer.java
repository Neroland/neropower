package za.co.neroland.neropower.client.render;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import za.co.neroland.nerotech.machine.NeroTechMachineBlock;

import za.co.neroland.neropower.multiblock.Cell;
import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.stellarator.StellaratorCoreBlockEntity;
import za.co.neroland.neropower.stellarator.StellaratorTube;

/**
 * The Stellarator: two smooth bands that wind round the ring over the coil blocks (dull metal when warm, pale when cold,
 * with violet light running along them when charged), the twisted plasma inside the vessels, and, while the ring is not
 * whole, a small cube of light in every place that still misses its block.
 *
 * <p>The lines come ready-made from {@link StellaratorTube}. Within 40 blocks they are drawn smooth (the largest ring:
 * about 1,300 quads of plasma and 2,300 of bands), to 96 blocks in a coarse form of a fifth of that, and not at all
 * beyond. The cubes show within 32 blocks, for the 160 nearest places at most.
 */
public class StellaratorRenderer
        implements BlockEntityRenderer<StellaratorCoreBlockEntity, StellaratorRenderer.State> {

    private static final Identifier BAND_TEX = PowerRenderHelper.texture("stellarator_band");
    private static final Identifier PLASMA_TEX = PowerRenderHelper.texture("stellarator_plasma");

    private static final PowerRenderHelper.LampSocket SOCKET =
            PowerRenderHelper.LampSocket.model(13.0F, 12.0F, -0.5F, 15.0F, 14.0F, 0.0F);

    private static final double NEAR = 40.0D;
    private static final double FAR = 96.0D;
    private static final double MARKS = 32.0D;
    private static final int MOST_MARKS = 160;
    private static final int LOOK_EVERY = 20;

    private static final int WARM_RGB = 0x9A8C86;
    private static final int COLD_RGB = 0xC9E4F2;
    private static final int COIL_MARK_RGB = 0x9B7BFF;
    private static final int VESSEL_MARK_RGB = 0xB9C2CC;

    /** Everything one frame needs. */
    public static class State extends BlockEntityRenderState {
        final PowerRenderHelper.Lamp lamp = new PowerRenderHelper.Lamp();
        Direction facing = Direction.NORTH;
        StellaratorTube.Set tubes;
        boolean near;
        float charge;
        float power;
        float cold;
        float time;
        int[] marks = {};
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** The ring reaches far from its core, so it is drawn even when the core itself is out of sight. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return (int) FAR + 16;
    }

    /** The whole ring. NeoForge asks for it before it draws. */
    public AABB getRenderBoundingBox(StellaratorCoreBlockEntity core) {
        BlockPos pos = core.getBlockPos();
        Direction facing = core.getBlockState().getValue(NeroTechMachineBlock.FACING);
        int radius = StellaratorShape.plan(core.size()).radius();
        double x = pos.getX() + 0.5D - facing.getStepX() * radius;
        double z = pos.getZ() + 0.5D - facing.getStepZ() * radius;
        double reach = radius + 2.0D;
        return new AABB(x - reach, pos.getY() - 1.5D, z - reach, x + reach, pos.getY() + 2.5D, z + reach);
    }

    @Override
    public void extractRenderState(StellaratorCoreBlockEntity core, State state, float partialTick, Vec3 cameraPos,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(core, state, partialTick, cameraPos, breakProgress);
        Level level = core.getLevel();
        BlockPos pos = core.getBlockPos();
        state.facing = core.getBlockState().getValue(NeroTechMachineBlock.FACING);
        PowerRenderHelper.lampExtract(state.lamp, core.readoutCode(), false, level, partialTick);
        state.time = state.lamp.time;
        state.tubes = null;
        state.marks = new int[0];
        int radius = StellaratorShape.plan(core.size()).radius();
        double dx = cameraPos.x - (pos.getX() + 0.5D - state.facing.getStepX() * radius);
        double dy = cameraPos.y - (pos.getY() + 0.5D);
        double dz = cameraPos.z - (pos.getZ() + 0.5D - state.facing.getStepZ() * radius);
        double away = Math.max(0.0D, Math.sqrt(dx * dx + dy * dy + dz * dz) - radius);
        if (core.formed()) {
            if (away <= FAR) {
                state.tubes = StellaratorTube.of(core.size());
                state.near = away <= NEAR;
                state.charge = core.shownCharge();
                state.power = core.shownPower();
                state.cold = 1.0F - core.shownWarmth();
            }
        } else if (level != null && away <= MARKS) {
            state.marks = marks(core, level, state.facing);
        }
    }

    /** The places that miss their block: dx, dy, dz and 1 for a coil, 0 for a vessel. Looked up once a second. */
    private static int[] marks(StellaratorCoreBlockEntity core, Level level, Direction facing) {
        long now = level.getGameTime();
        if (core.marks != null && now >= core.marksAt && now < core.marksAt + LOOK_EVERY) {
            return core.marks;
        }
        List<int[]> open = new ArrayList<>();
        BlockPos pos = core.getBlockPos();
        int ox = facing.getStepX();
        int oz = facing.getStepZ();
        for (StellaratorShape.Part part : StellaratorShape.plan(core.size()).parts()) {
            int x = part.dx(ox, oz);
            int z = part.dz(ox, oz);
            if (StellaratorCoreBlockEntity.cellOf(level.getBlockState(pos.offset(x, part.up(), z))) != part.cell()) {
                open.add(new int[] {x, part.up(), z, part.cell() == Cell.STELLARATOR_COIL ? 1 : 0});
            }
        }
        // The nearest to the core first, so a ring is built outward from it.
        open.sort(java.util.Comparator.comparingInt(at -> at[0] * at[0] + at[1] * at[1] + at[2] * at[2]));
        int n = Math.min(MOST_MARKS, open.size());
        int[] out = new int[n * 4];
        for (int i = 0; i < n; i++) {
            System.arraycopy(open.get(i), 0, out, i * 4, 4);
        }
        core.marks = out;
        core.marksAt = now;
        return out;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        poseStack.pushPose();
        PowerRenderHelper.rotateToFacing(poseStack, state.facing);
        PowerRenderHelper.lampSubmit(state.lamp, poseStack, collector, SOCKET);
        poseStack.popPose();
        if (state.marks.length > 0) {
            int[] marks = state.marks;
            float half = 0.14F + 0.02F * (float) Math.sin(state.time * 0.15F);
            collector.order(4).submitCustomGeometry(poseStack, RenderTypes.entityCutout(PowerRenderHelper.LAMP_TEX),
                    (pose, c) -> {
                        for (int i = 0; i < marks.length; i += 4) {
                            float x = marks[i] + 0.5F;
                            float y = marks[i + 1] + 0.5F;
                            float z = marks[i + 2] + 0.5F;
                            PowerRenderHelper.box(c, pose, PowerRenderHelper.FULL_BRIGHT,
                                    marks[i + 3] == 1 ? COIL_MARK_RGB : VESSEL_MARK_RGB,
                                    x - half, y - half, z - half, x + half, y + half, z + half);
                        }
                    });
        }
        StellaratorTube.Set tubes = state.tubes;
        if (tubes == null) {
            return;
        }
        int ox = state.facing.getStepX();
        int oz = state.facing.getStepZ();
        int light = state.lightCoords;
        float time = state.time;
        float charge = state.charge;
        int metal = PowerRenderHelper.lerpColor(state.cold, WARM_RGB, COLD_RGB);
        List<StellaratorTube> bands = state.near ? tubes.bands() : tubes.bandsFar();
        collector.order(5).submitCustomGeometry(poseStack, RenderTypes.entityCutout(BAND_TEX), (pose, c) -> {
            for (StellaratorTube band : bands) {
                tube(c, pose, band, ox, oz, light, along -> charge <= 0.0F ? metal : metalOrField(metal, charge, along, time),
                        charge);
            }
        });
        if (state.power > 0.0F) {
            float power = state.power;
            StellaratorTube plasma = state.near ? tubes.plasma() : tubes.plasmaFar();
            collector.order(6).submitCustomGeometry(poseStack, RenderTypes.entityCutout(PLASMA_TEX), (pose, c) ->
                    tube(c, pose, plasma, ox, oz, PowerRenderHelper.FULL_BRIGHT, along -> plasmaColor(power, along, time),
                            0.0F));
        }
    }

    /** The colour of a line at a place from 0 to 1 round the ring. */
    private interface Tint {
        int at(float along);
    }

    private static int metalOrField(int metal, float charge, float along, float time) {
        float crest = wave(along * 6.0F - time * 0.012F);
        int field = PowerRenderHelper.lerpColor(crest * crest, PowerRenderHelper.ARC_RGB, PowerRenderHelper.ARC_GLOW_RGB);
        return PowerRenderHelper.lerpColor(charge * (0.25F + 0.65F * crest * crest), metal, field);
    }

    /** Deep violet while the plasma is young, pink and then almost white at full output, with light running through it. */
    private static int plasmaColor(float power, float along, float time) {
        float run = 0.5F * wave(along * 9.0F + time * 0.03F) + 0.5F * wave(along * 4.0F - time * 0.021F);
        int body = PowerRenderHelper.lerpColor(power, 0x7A3CFF, 0xFF7AD9);
        return PowerRenderHelper.lerpColor(run * (0.3F + 0.5F * power), body, 0xFFF0FF);
    }

    private static float wave(float turns) {
        return 0.5F + 0.5F * (float) Math.sin(turns * Math.PI * 2.0D);
    }

    /** Draws a tube's outside. Charged bands shine by themselves; the rest takes the light of the place. */
    private static void tube(VertexConsumer c, PoseStack.Pose pose, StellaratorTube tube, int ox, int oz, int light,
            Tint tint, float glow) {
        int rings = tube.rings();
        int sides = tube.sides();
        float[] p = tube.xyz();
        float[] axis = tube.axis();
        int lit = glow >= 0.15F ? PowerRenderHelper.FULL_BRIGHT : light;
        int color = tint.at(0.0F);
        for (int i = 0; i < rings; i++) {
            int next = (i + 1) % rings;
            int nextColor = tint.at((i + 1) / (float) rings);
            for (int j = 0; j < sides; j++) {
                int k = (j + 1) % sides;
                float v0 = j / (float) sides;
                float v1 = (j + 1) / (float) sides;
                point(c, pose, p, axis, i, j, sides, ox, oz, lit, color, 0.0F, v0);
                point(c, pose, p, axis, i, k, sides, ox, oz, lit, color, 0.0F, v1);
                point(c, pose, p, axis, next, k, sides, ox, oz, lit, nextColor, 1.0F, v1);
                point(c, pose, p, axis, next, j, sides, ox, oz, lit, nextColor, 1.0F, v0);
            }
            color = nextColor;
        }
    }

    private static void point(VertexConsumer c, PoseStack.Pose pose, float[] p, float[] axis, int ring, int side,
            int sides, int ox, int oz, int light, int rgb, float u, float v) {
        int at = (ring * sides + side) * 3;
        float out = p[at];
        float up = p[at + 1];
        float aside = p[at + 2];
        float nOut = out - axis[ring * 3];
        float nUp = up - axis[ring * 3 + 1];
        float nSide = aside - axis[ring * 3 + 2];
        float length = (float) Math.sqrt(nOut * nOut + nUp * nUp + nSide * nSide);
        nOut /= length;
        nUp /= length;
        nSide /= length;
        PowerRenderHelper.vertex(c, pose, light, rgb, 0.5F + out * ox - aside * oz, 0.5F + up, 0.5F + out * oz + aside * ox,
                u, v, nOut * ox - nSide * oz, nUp, nOut * oz + nSide * ox);
    }
}
