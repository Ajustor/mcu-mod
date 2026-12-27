package com.mcumod.client.render.dormammu;

import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.dormammu.entity.Footing;
import com.mcumod.phases.dormammu.entity.GroundFold;
import com.mcumod.phases.dormammu.entity.KaeciliusRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The ground that folds: pictures of the blocks that are there, lifted where the crest goes by. The blocks themselves never move. */
final class FoldRenderer extends EntityRenderer<GroundFold, FoldRenderer.State> {

	/** Half the length of the wave, how high it goes, how far the blocks lean. */
	private static final double LONG = 1.9, HIGH = 1.15;
	private static final float LEAN = 34;

	private record Lifted(MovingBlockRenderState block, Vec3 at, float lean) {
	}

	static final class State extends EntityRenderState {
		final List<Lifted> lifted = new ArrayList<>();
		Vec3 way = Vec3.ZERO;
		double crest;
		float yaw;
	}

	FoldRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(GroundFold one) {
		return false; // far longer than its box
	}

	@Override
	public void extractRenderState(GroundFold one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.lifted.clear();
		state.way = one.way();
		state.yaw = one.getYRot();
		state.crest = KaeciliusRules.foldAt(state.ageInTicks);
		if (state.crest <= -LONG) return;
		Vec3 aside = new Vec3(-state.way.z, 0, state.way.x), crest = one.position().add(state.way.scale(state.crest));
		int reach = Mth.ceil(KaeciliusRules.FOLD_WIDE + LONG);
		BlockPos middle = BlockPos.containing(crest);
		for (BlockPos column : BlockPos.betweenClosed(middle.offset(-reach, 0, -reach), middle.offset(reach, 0, reach))) {
			Vec3 off = new Vec3(column.getX() + 0.5 - one.getX(), 0, column.getZ() + 0.5 - one.getZ());
			double along = off.dot(state.way) - state.crest, wide = Math.abs(off.dot(aside));
			if (Math.abs(along) >= LONG || wide > KaeciliusRules.FOLD_WIDE + 0.4 || off.dot(state.way) < 0) continue;
			double ground = Footing.at(one.level(), column.getX() + 0.5, one.getY(), column.getZ() + 0.5);
			if (Double.isNaN(ground)) continue;
			BlockPos top = BlockPos.containing(column.getX(), ground - 0.01, column.getZ());
			BlockState there = one.level().getBlockState(top);
			if (there.getRenderShape() != RenderShape.MODEL) continue;
			double wave = 0.5 + 0.5 * Math.cos(along / LONG * Math.PI);
			MovingBlockRenderState block = new MovingBlockRenderState();
			block.randomSeedPos = top;
			block.blockPos = top.above();
			block.blockState = there;
			block.biome = one.level().getBiome(top);
			block.cardinalLighting = ((ClientLevel) one.level()).cardinalLighting();
			block.lightEngine = one.level().getLightEngine();
			state.lifted.add(new Lifted(block, new Vec3(top.getX(), top.getY() + 0.02 + HIGH * wave, top.getZ()).subtract(one.position()), (float) (LEAN * Math.sin(along / LONG * Math.PI))));
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		// Before it comes: which way it will go.
		if (state.crest < 0) {
			float ripe = Mth.clamp(state.ageInTicks / KaeciliusRules.FOLD_SIGN, 0f, 1f);
			int argb = RuneDisc.argb(Paint.mix(Paint.AMBER, Paint.RED, ripe), 0.35f + 0.45f * ripe);
			for (int i = 1; i <= 6; i++) RuneDisc.submit(out, pose, Paint.MARK, state.way.scale(i * KaeciliusRules.FOLD_REACH / 7).add(0, 0.05, 0), new Vec3(0, 1, 0), KaeciliusRules.FOLD_WIDE * 0.5, i, argb);
		}
		for (Lifted one : state.lifted) {
			pose.pushPose();
			pose.translate(one.at.x + 0.5, one.at.y + 0.5, one.at.z + 0.5);
			pose.rotateDegrees(Axis.YP, -state.yaw);
			pose.rotateDegrees(Axis.XP, one.lean);
			pose.rotateDegrees(Axis.YP, state.yaw);
			pose.translate(-0.5, -0.5, -0.5);
			out.submitMovingBlock(pose, one.block, state.outlineColor);
			pose.popPose();
		}
		super.submit(state, pose, out, camera);
	}
}
