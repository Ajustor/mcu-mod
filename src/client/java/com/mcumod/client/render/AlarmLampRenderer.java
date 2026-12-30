package com.mcumod.client.render;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.phases.story.world.AlarmBlock;
import com.mcumod.phases.story.world.AlarmBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Two red beams that go round, one behind the other, for as long as the alarm rings. */
public class AlarmLampRenderer implements BlockEntityRenderer<AlarmBlockEntity, AlarmLampRenderer.State> {

	/** Ticks for one turn, and how far it goes. */
	private static final int TURN = 36;
	private static final double FAR = 3.4;
	private static final int RED = 0xFF2A1C;

	public static class State extends BlockEntityRenderState {
		private boolean turns;
		private float turn;
		private Direction out = Direction.DOWN;
	}

	public AlarmLampRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(AlarmBlockEntity lamp, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(lamp, state, partialTick, cameraPos, crumbling);
		state.turns = lamp.getBlockState().getValue(AlarmBlock.LIT) && lamp.getBlockState().getBlock() instanceof AlarmBlock block && block.kind() == AlarmBlock.Kind.LAMP;
		state.turn = (float) (((lamp.getLevel().getGameTime() % TURN) + partialTick) / TURN * 2 * Math.PI);
		state.out = lamp.getBlockState().getValue(AlarmBlock.FACING);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		if (!state.turns) return;
		Vec3 axis = Vec3.atLowerCornerOf(state.out.getUnitVec3i()), one = Math.abs(axis.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), other = axis.cross(one);
		Vec3 from = new Vec3(0.5, 0.5, 0.5).subtract(axis.scale(0.25));
		for (int half = 0; half < 2; half++) {
			double a = state.turn + half * Math.PI;
			Vec3 way = one.scale(Math.cos(a)).add(other.scale(Math.sin(a))).add(axis.scale(0.22)).normalize();
			BeamRenderer.cone(pose, out, from.add(way.scale(0.12)), from.add(way.scale(FAR)), RED, 0.2f, 1.5f, 0.6f);
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
