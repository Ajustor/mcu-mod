package com.mcumod.client.render.stark;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ArcGeneratorBlock;
import com.mcumod.phases.stark.StarkBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A reactor in the hand, a machine under the crosshair: a frame of light around the housing it goes into. */
public final class ReactorAim {

	private static final int RGB = 0x45E6FF;
	/** From the middle of the block, in blocks: across, then along the way the housing faces. */
	private static final float INNER = 7.75f / 16, OUTER = 8.3f / 16, BACK = 7.2f / 16, FRONT = 8.3f / 16;
	private static final Map<Block, Function<BlockState, Direction>> HOUSINGS = new HashMap<>();

	private ReactorAim() {
	}

	public static void register() {
		add(StarkBlocks.GENERATOR, state -> state.getValue(ArcGeneratorBlock.FACING));
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			Direction side = aimed(mc);
			if (side == null || mc.gui.hud.isHidden()) return;
			BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
			float time = mc.level.getGameTime() % 40 + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			int argb = (int) (205 + 45 * Math.sin(time * Math.PI / 20)) << 24 | RGB;
			Vec3 middle = Vec3.atCenterOf(pos).subtract(context.levelState().cameraRenderState.pos);
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(), (pose, out) -> frame(pose, out, middle, side, argb));
		});
	}

	/** Another machine that takes a reactor, and the side it goes in at. */
	public static void add(Block machine, Function<BlockState, Direction> housing) {
		HOUSINGS.put(machine, housing);
	}

	/** The side of the housing the player could put the reactor of either hand into, or null. */
	public static Direction aimed(Minecraft mc) {
		if (mc.level == null || mc.player == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
		if (mc.player.isSpectator() || !mc.player.isHolding(stack -> Phase1Items.reactors().contains(stack.getItem()))) return null;
		BlockState state = mc.level.getBlockState(hit.getBlockPos());
		Function<BlockState, Direction> housing = HOUSINGS.get(state.getBlock());
		return housing == null ? null : housing.apply(state);
	}

	/** Four bars around the face, going a little way back along the sides: one sees them from behind too. */
	private static void frame(PoseStack.Pose pose, VertexConsumer out, Vec3 middle, Direction side, int argb) {
		Vec3 to = side.getUnitVec3(), up = side.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0), right = up.cross(to);
		for (int i = 0; i < 4; i++) {
			Vec3 across = up.cross(to);
			// The first two bars have the corners.
			float half = i % 2 == 0 ? OUTER : INNER;
			bar(pose, out, middle, across.scale(half), up, to, argb);
			up = right;
			right = up.cross(to);
		}
	}

	private static void bar(PoseStack.Pose pose, VertexConsumer out, Vec3 middle, Vec3 half, Vec3 up, Vec3 to, int argb) {
		Vec3 a = up.scale(INNER).add(to.scale(BACK)), b = up.scale(OUTER).add(to.scale(BACK)), c = up.scale(OUTER).add(to.scale(FRONT)), d = up.scale(INNER).add(to.scale(FRONT));
		Vec3[] around = {b, c, d, a};
		for (int i = 0; i < 3; i++) { // the back is against the machine
			Vec3 one = middle.add(around[i]), two = middle.add(around[i + 1]);
			corner(pose, out, one.subtract(half), argb);
			corner(pose, out, one.add(half), argb);
			corner(pose, out, two.add(half), argb);
			corner(pose, out, two.subtract(half), argb);
		}
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer out, Vec3 at, int argb) {
		out.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(argb);
	}
}
