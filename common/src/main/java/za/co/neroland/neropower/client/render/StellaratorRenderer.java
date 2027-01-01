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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import za.co.neroland.nerotech.machine.NeroTechMachineBlock;

import za.co.neroland.neropower.multiblock.Cell;
import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.stellarator.StellaratorCoreBlockEntity;
import za.co.neroland.neropower.stellarator.StellaratorLook;

/**
 * The Stellarator: a whole ring as one machine of square parts, with the stepped hull, the plasma behind its windows, the
 * coils round it and the feet it stands on, and, while the ring is not whole, a small cube of light in every place that still
 * misses its block. The blocks of a whole ring hide themselves ({@code StellaratorPartBlock}).
 *
 * <p>The surfaces come ready-made from {@link StellaratorLook}. Only what faces the camera is
 * handed on, which is about half of them: some 1,300 quads for the largest ring. The cubes show within
 * 32 blocks, for the 160 nearest places at most.
 */
public class StellaratorRenderer
        implements BlockEntityRenderer<StellaratorCoreBlockEntity, StellaratorRenderer.State> {

    private static final Identifier CASE_TEX = PowerRenderHelper.texture("stellarator_case");
    private static final Identifier STEEL_TEX = PowerRenderHelper.texture("stellarator_steel");
    private static final Identifier HULL_TEX = PowerRenderHelper.texture("stellarator_hull");
    private static final Identifier PLASMA_TEX = PowerRenderHelper.texture("stellarator_plasma");

    private static final PowerRenderHelper.LampSocket SOCKET =
            PowerRenderHelper.LampSocket.model(13.0F, 12.0F, -0.5F, 15.0F, 14.0F, 0.0F);

    /** As far as anybody can see blocks: the ring has no blocks to show in its place. */
    private static final int FAR = 512;
    private static final double MARKS = 32.0D;
    private static final int MOST_MARKS = 160;
    private static final int LOOK_EVERY = 20;

    /** The pictures have their own colours; these only shade them. */
    private static final int AS_PAINTED = 0xFFFFFF;
    private static final int LINING_RGB = 0x8C8C94;
    /** Coils as cold as they get: the copper turns pale, as under frost. */
    private static final int COLD_RGB = 0xF4F6FF;
    private static final int LINE_RGB = 0x4FD8FF;
    private static final int LINE_CREST_RGB = 0xEFFCFF;
    private static final int LINE_OFF_RGB = 0x1B2634;
    /** Steps the light round the ring is worked out in. */
    private static final int TINTS = 96;
    private static final int COIL_MARK_RGB = 0x9B7BFF;
    private static final int VESSEL_MARK_RGB = 0xB9C2CC;

    /** Everything one frame needs. */
    public static class State extends BlockEntityRenderState {
        final PowerRenderHelper.Lamp lamp = new PowerRenderHelper.Lamp();
        Direction facing = Direction.NORTH;
        StellaratorLook.Ring ring;
        float eyeOut;
        float eyeUp;
        float eyeSide;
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
        return FAR;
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
        state.ring = null;
        state.marks = new int[0];
        int radius = StellaratorShape.plan(core.size()).radius();
        double dx = cameraPos.x - (pos.getX() + 0.5D - state.facing.getStepX() * radius);
        double dy = cameraPos.y - (pos.getY() + 0.5D);
        double dz = cameraPos.z - (pos.getZ() + 0.5D - state.facing.getStepZ() * radius);
        double away = Math.max(0.0D, Math.sqrt(dx * dx + dy * dy + dz * dz) - radius);
        if (core.formed()) {
            state.ring = StellaratorLook.of(core.size());
            double ex = cameraPos.x - pos.getX() - 0.5D;
            double ez = cameraPos.z - pos.getZ() - 0.5D;
            state.eyeOut = (float) (ex * state.facing.getStepX() + ez * state.facing.getStepZ());
            state.eyeUp = (float) dy;
            state.eyeSide = (float) (ez * state.facing.getStepX() - ex * state.facing.getStepZ());
            state.charge = core.shownCharge();
            state.power = core.shownPower();
            state.cold = 1.0F - core.shownWarmth();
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
        StellaratorLook.Ring ring = state.ring;
        if (ring == null) {
            return;
        }
        int light = state.lightCoords;
        float time = state.time;
        float charge = state.charge;
        float power = state.power;
        boolean burning = power > 0.0F;
        int bright = PowerRenderHelper.FULL_BRIGHT;
        int lit = litBy(light, burning ? 15 : Math.round(12.0F * Math.min(1.0F, charge)));
        int[] plasma = tints(along -> plasmaColor(power, along, time));
        int[] lining = tints(along -> burning
                ? PowerRenderHelper.lerpColor(0.25F, plasmaColor(power, along, time), 0xC060FF) : LINING_RGB);
        int[] line = tints(along -> charge <= 0.0F ? LINE_OFF_RGB : lineColor(charge, along, time));
        int[] painted = tints(along -> AS_PAINTED);
        int metal = PowerRenderHelper.lerpColor(state.cold, AS_PAINTED, COLD_RGB);
        collector.order(5).submitCustomGeometry(poseStack, RenderTypes.entityCutout(HULL_TEX), (pose, c) -> {
            mesh(c, pose, state, ring.hull(), lit, painted, false);
            mesh(c, pose, state, ring.lining(), burning ? bright : light, lining, burning);
        });
        collector.order(6).submitCustomGeometry(poseStack, RenderTypes.entityCutout(CASE_TEX),
                (pose, c) -> mesh(c, pose, state, ring.coils(), lit, tints(along -> metal), false));
        collector.order(7).submitCustomGeometry(poseStack, RenderTypes.entityCutout(STEEL_TEX),
                (pose, c) -> mesh(c, pose, state, ring.steel(), lit, painted, false));
        if (burning) {
            collector.order(8).submitCustomGeometry(poseStack, RenderTypes.entityCutout(PLASMA_TEX),
                    (pose, c) -> mesh(c, pose, state, ring.plasma(), bright, plasma, true));
        }
        collector.order(9).submitCustomGeometry(poseStack, RenderTypes.entityCutout(PowerRenderHelper.LAMP_TEX),
                (pose, c) -> mesh(c, pose, state, ring.glow(), charge > 0.0F ? bright : light, line, charge > 0.0F));
    }

    /** The light of the world, or the ring's own light (0 to 15) where that is stronger. */
    private static int litBy(int light, int own) {
        return light & ~0xFF | Math.max(light & 0xFF, own << 4);
    }

    /** The colour of a place from 0 to 1 round the ring. */
    private interface Tint {
        int at(float along);
    }

    private static int[] tints(Tint tint) {
        int[] out = new int[TINTS + 1];
        for (int i = 0; i <= TINTS; i++) {
            out[i] = tint.at(i / (float) TINTS);
        }
        return out;
    }

    /** The light on the coils: it runs round the ring from coil to coil. */
    private static int lineColor(float charge, float along, float time) {
        float crest = wave(along * 5.0F - time * 0.012F);
        int field = PowerRenderHelper.lerpColor(crest * crest, LINE_RGB, LINE_CREST_RGB);
        return PowerRenderHelper.lerpColor(0.25F + 0.75F * charge, LINE_OFF_RGB, field);
    }

    /** Dim and violet while the plasma is young, in its own colours at full output, with waves of light running through it. */
    private static int plasmaColor(float power, float along, float time) {
        float run = 0.5F * wave(along * 9.0F + time * 0.03F) + 0.5F * wave(along * 4.0F - time * 0.021F);
        int body = PowerRenderHelper.lerpColor(power, 0x8A7CFF, 0xFFFFFF);
        return PowerRenderHelper.lerpColor(0.4F * (1.0F - run), body, 0x6A3CC8);
    }

    private static float wave(float turns) {
        return 0.5F + 0.5F * (float) Math.sin(turns * Math.PI * 2.0D);
    }

    /** Draws what of a mesh faces the camera. What glows is equally bright on every side, so it takes no shading. */
    private static void mesh(VertexConsumer c, PoseStack.Pose pose, State state, StellaratorLook.Mesh mesh, int light,
            int[] tints, boolean glows) {
        float[] d = mesh.data();
        int ox = state.facing.getStepX();
        int oz = state.facing.getStepZ();
        for (int quad = 0; quad < d.length; quad += StellaratorLook.QUAD) {
            int face = quad + 4 * StellaratorLook.CORNER;
            if ((state.eyeOut - d[quad]) * d[face] + (state.eyeUp - d[quad + 1]) * d[face + 1]
                    + (state.eyeSide - d[quad + 2]) * d[face + 2] <= 0.0F) {
                continue;
            }
            for (int at = quad; at < face; at += StellaratorLook.CORNER) {
                float out = d[at];
                float side = d[at + 2];
                float nOut = d[at + 3];
                float nSide = d[at + 5];
                PowerRenderHelper.vertex(c, pose, light, tints[Math.floorMod(Math.round(d[at + 8] * TINTS), TINTS)],
                        0.5F + out * ox - side * oz, 0.5F + d[at + 1], 0.5F + out * oz + side * ox,
                        d[at + 6], d[at + 7], glows ? 0.0F : nOut * ox - nSide * oz,
                        glows ? 1.0F : d[at + 4], glows ? 0.0F : nOut * oz + nSide * ox);
            }
        }
    }
}
