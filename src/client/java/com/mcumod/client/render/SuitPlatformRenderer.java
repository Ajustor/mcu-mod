package com.mcumod.client.render;

import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.fx.PlatformFx;
import com.mcumod.core.suit.PlatformParts;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformSequence.Manner;
import com.mcumod.core.suit.SuitFilm;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.client.render.octopus.MachineArms;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** All that moves on the suit-up platform, and the suit it holds: where {@link PlatformParts} and {@link PlatformPlates} say. The rest is made of blocks. */
public class SuitPlatformRenderer implements BlockEntityRenderer<SuitPlatformBlockEntity, SuitPlatformRenderer.State> {

	private static final int FAR = 128;
	private static final MachineModels MODELS = new MachineModels("platform");

	private final MachineModels.Drawing drawing = MODELS.drawing(SuitFilm.PLATFORM);

	public SuitPlatformRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		Set<String> names = new HashSet<>();
		for (Manner manner : Manner.values()) PlatformParts.moving(PlatformRig.DONE, manner, (model, at) -> names.add(model), (which, arm, tool) -> { });
		PlatformParts.moving(PlatformRig.Load.LEGS.there, Manner.FINE, (model, at) -> names.add(model), (which, arm, tool) -> { }); // the racks are up
		MODELS.register(names);
		BlockEntityRendererRegistry.register(StarkBlocks.PLATFORM_ENTITY, SuitPlatformRenderer::new);
		PlatformStep.register();
		PlatformFx.register();
	}

	public static class State extends BlockEntityRenderState {
		float t, yaw, time;
		Manner manner = Manner.FINE;
		/** Of each piece, {@link ItemStack#EMPTY} without it. */
		final ItemStack[] suit = new ItemStack[SuitPiece.values().length];
		/** It waits for somebody; and it is seen through the eyes of whoever is in it. */
		boolean awaits, ownEyes;
		final MachineArms carriers = new MachineArms(2, 0.045f), tools = new MachineArms(4, 0.034f);
	}

	/** From the way its rig looks to the way it does, in radians. */
	private static float yaw(SuitPlatformBlockEntity platform) {
		return -SuitPlatformBlock.quarters(platform.facing()) * Mth.HALF_PI;
	}

	/** Where in the world that is. */
	public static Vec3 inWorld(SuitPlatformBlockEntity platform, Vector3f at) {
		return platform.middle().add(new Vec3(new Vector3f(at).rotateY(yaw(platform))));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitPlatformBlockEntity platform, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(platform, state, partialTick, cameraPos, crumbling);
		state.t = platform.sequence().beat(partialTick);
		state.manner = platform.sequence().manner();
		state.yaw = yaw(platform);
		for (SuitPiece piece : SuitPiece.values()) state.suit[piece.ordinal()] = platform.shown(piece);
		state.awaits = platform.isAwaiting();
		state.ownEyes = platform.sequence().isRunning() && platform.wearer() != null && platform.wearer() == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		if (platform.getLevel() == null) return;
		state.lightCoords = LightCoordsUtil.getLightCoords(platform.getLevel(), platform.getBlockPos().above());
		state.time = platform.getLevel().getGameTime() % 24000 + partialTick;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5, 1, 0.5);
		pose.mulPose(new Matrix4f().rotationY(state.yaw));
		float out = PlatformRig.out(state.t);
		PlatformParts.moving(state.t, state.manner, (model, at) -> drawing.metal(model, at, state.lightCoords, pose, collector),
				(which, arm, tool) -> (tool ? state.tools : state.carriers).put(which, arm.bones(), arm.hold(), out, state.time, tool));
		if (out > 0f) {
			state.carriers.submit(pose, collector, state.lightCoords);
			state.tools.submit(pose, collector, state.lightCoords);
		}
		// Its light runs around while it waits for whoever had the suit made ready.
		if (state.awaits && PlatformRig.glow(state.t) <= 0.05f) for (int i = 0; i < 2; i++) drawing.metal("runner", new Matrix4f().rotationY(-PlatformRig.runs(state.time) + i * Mth.PI), state.lightCoords, pose, collector);
		// Its lamps go out as the platform wakes up; those of whoever has it on come up by themselves.
		drawing.suits(state.suit, state.t, 1f - state.t / 8f, state.ownEyes, state.lightCoords, pose, collector);
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it is wider than its block
	}

	@Override
	public int getViewDistance() {
		return FAR; // or its hatches and its covers would be missing
	}
}
