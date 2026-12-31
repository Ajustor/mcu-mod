package com.mcumod.client.render;

import com.mcumod.client.anim.RingStep;
import com.mcumod.client.render.octopus.MachineArms;
import com.mcumod.core.suit.RingFold;
import com.mcumod.core.suit.RingParts;
import com.mcumod.core.suit.RingRig;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The ring that walks along with somebody, its arms, and the suit it holds: where {@link RingParts} and {@link PlatformPlates} say. The walkway is made of blocks. */
public class SuitRingRenderer implements BlockEntityRenderer<SuitRingBlockEntity, SuitRingRenderer.State> {

	private static final int FAR = 128;
	private static final MachineModels MODELS = new MachineModels("ring");

	private final RingFold fold = new RingFold();
	private final MachineModels.Drawing drawing = MODELS.drawing(fold);

	public SuitRingRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		Set<String> names = new HashSet<>();
		RingParts.frame(1f, (model, at) -> names.add(model));
		RingParts.arms(0f, new Vector3f(), 1f, (model, at) -> names.add(model), (which, arm, out) -> { });
		MODELS.register(names);
		BlockEntityRendererRegistry.register(StarkBlocks.RING_ENTITY, SuitRingRenderer::new);
		RingStep.register();
	}

	public static class State extends BlockEntityRenderState {
		float t, yaw, at, turn, out, time;
		final MachineArms arms = new MachineArms(RingRig.ARMS, 0.026f);
		/** Where the wearer is from the middle of the ring. */
		final Vector3f off = new Vector3f();
		final ItemStack[] suit = new ItemStack[SuitPiece.values().length];
		boolean ownEyes;
	}

	private static float yaw(SuitRingBlockEntity ring) {
		return -SuitPlatformBlock.quarters(ring.facing()) * Mth.HALF_PI;
	}

	/** Where in the world that is, said in the space of whoever walks. */
	public static Vec3 inWorld(SuitRingBlockEntity ring, Vector3f at) {
		Matrix4f all = new Matrix4f().rotationY(yaw(ring)).translate(0f, 0f, ring.at(1f)).rotateY(turned(ring.turn(1f))).translate(ring.off(1f));
		return ring.middle().add(new Vec3(all.transformPosition(new Vector3f(at))));
	}

	/** The rig looks to the entrance, whoever comes in there looks away from it. */
	private static float turned(float degrees) {
		return Mth.PI + degrees * Mth.DEG_TO_RAD;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitRingBlockEntity ring, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(ring, state, partialTick, cameraPos, crumbling);
		state.t = ring.beat(partialTick);
		state.yaw = yaw(ring);
		state.out = ring.out(partialTick);
		state.time = ring.getLevel() == null ? 0f : ring.getLevel().getGameTime() % 24000 + partialTick;
		state.at = ring.at(partialTick);
		state.turn = turned(ring.turn(partialTick));
		state.off.set(ring.off(partialTick));
		for (SuitPiece piece : SuitPiece.values()) state.suit[piece.ordinal()] = ring.shown(piece);
		Minecraft minecraft = Minecraft.getInstance();
		state.ownEyes = ring.isBusy() && ring.wearer() != null && ring.wearer() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
		if (ring.getLevel() != null) state.lightCoords = LightCoordsUtil.getLightCoords(ring.getLevel(), BlockPos.containing(inWorld(ring, new Vector3f(0f, 1f, 0f))));
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.out <= 0f) return; // all of it is under the floor
		pose.pushPose();
		pose.translate(0.5, 1, 0.5);
		pose.mulPose(new Matrix4f().rotationY(state.yaw).translate(0f, 0f, state.at));
		RingParts.frame(state.out, (model, at) -> drawing.metal(model, at, state.lightCoords, pose, collector));
		pose.mulPose(new Matrix4f().rotationY(state.turn).translate(state.off));
		state.arms.clear();
		RingParts.arms(state.t, state.off, state.out, (model, at) -> drawing.metal(model, at, state.lightCoords, pose, collector),
				(which, arm, out) -> state.arms.put(which, arm.bones(), arm.hold(), out, state.time, false));
		state.arms.submit(pose, collector, state.lightCoords);
		fold.set(state.out, state.off);
		drawing.suits(state.suit, state.t, 1f - state.t, state.ownEyes, state.lightCoords, pose, collector);
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it goes nine blocks far
	}

	@Override
	public int getViewDistance() {
		return FAR;
	}
}
