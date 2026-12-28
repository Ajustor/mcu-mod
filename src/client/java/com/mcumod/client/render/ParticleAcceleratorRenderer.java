package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.Acceleration;
import com.mcumod.phases.stark.ParticleAcceleratorBlockEntity;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What moves in a particle accelerator: the beam that runs around its ring, faster and longer as it goes, the one that strikes
 * the middle towards the end, and what floats over the crucible. The machine itself is a model (tools/gen_accelerator.py).
 */
public class ParticleAcceleratorRenderer implements BlockEntityRenderer<ParticleAcceleratorBlockEntity, ParticleAcceleratorRenderer.State> {

	/** Snapshot for one frame. */
	public static class State extends BlockEntityRenderState {
		/** One for each place; the element is the last. */
		final ItemStackRenderState[] items = Stream.generate(ItemStackRenderState::new).limit(ParticleAcceleratorBlockEntity.ELEMENT + 1).toArray(ItemStackRenderState[]::new);
		final ItemStackRenderState holder = new ItemStackRenderState();
		boolean working;
		float part, angle, flash, time;
	}

	private static final RenderType BEAM = RenderTypes.eyes(McuMod.id("textures/entity/beam.png")), GLOW = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final int CYAN = 0x4FD9FF, WHITE = 0xFFFFFF;
	/** The gutter of the ring: how high, and how far its corners are from the middle. Pieces of beam in a whole lap. */
	private static final double HIGH = 12.75 / 16, CORNER = 5.9 / 16 / Math.cos(Math.PI / 8);
	private static final int PIECES = 64;
	/** The end of the nozzle, and what it aims at. */
	private static final Vec3 NOZZLE = turned(3.1 / 16, -Math.PI / 2 - Math.PI / 8).add(0, 12.6 / 16, 0);
	private static final double FLOATS = 14.8 / 16;
	/** The element once made, in its holder: its middle, how much smaller than an item, and how far its middle is over that of its model. */
	private static final Vec3 HELD = new Vec3(0, 16.4 / 16, 0);
	private static final float SMALL = 0.36f, UP = 1.8f / 16;

	private final ItemModelResolver models;
	/** Only a model: tools/gen_accelerator.py. Made in a world: items have no components yet when renderers are. */
	private ItemStack holder;

	public ParticleAcceleratorRenderer(BlockEntityRendererProvider.Context context) {
		models = context.itemModelResolver();
	}

	public static void register() {
		BlockEntityRendererRegistry.register(StarkBlocks.ACCELERATOR_ENTITY, ParticleAcceleratorRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ParticleAcceleratorBlockEntity machine, State state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(machine, state, partial, camera, crumbling);
		for (int i = 0; i < state.items.length; i++) models.updateForTopItem(state.items[i], machine.getItem(i), ItemDisplayContext.NONE, machine.getLevel(), null, 0);
		if (holder == null) {
			holder = new ItemStack(StarkItems.NEW_ELEMENT);
			holder.set(DataComponents.ITEM_MODEL, McuMod.id("accelerator_holder"));
		}
		models.updateForTopItem(state.holder, holder, ItemDisplayContext.NONE, machine.getLevel(), null, 0);
		state.working = machine.isWorking();
		state.part = machine.shown(partial);
		state.angle = machine.angle(partial);
		state.flash = machine.flash(partial);
		state.time = machine.getLevel() == null ? 0 : machine.getLevel().getGameTime() % 72000 + partial;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		Vec3 eye = camera.pos.subtract(Vec3.atBottomCenterOf(state.blockPos));
		ingredients(state, pose, out);
		element(state, pose, out);
		if (state.working) beams(state, pose, out, eye);
		if (state.flash > 0) {
			float size = 0.35f + 1.1f * (1 - state.flash);
			out.submitCustomGeometry(pose, GLOW, (p, vc) -> {
				glow(p, vc, HELD, eye, size, argb(CYAN, state.flash));
				glow(p, vc, HELD, eye, size * 0.45f, argb(WHITE, state.flash));
			});
		} else if (!state.items[ParticleAcceleratorBlockEntity.ELEMENT].isEmpty()) {
			out.submitCustomGeometry(pose, GLOW, (p, vc) -> glow(p, vc, HELD.subtract(eye.subtract(HELD).normalize().scale(0.2)), eye, 0.42f, argb(CYAN, 0.35f + 0.08f * Mth.sin(state.time * 0.1f))));
		}
		pose.popPose();
	}

	/** Where things float, up and down a little. */
	private static Vec3 middle(State state) {
		return new Vec3(0, FLOATS + 0.012 * Mth.sin(state.time * 0.08f), 0);
	}

	/** The diamonds turn around the vibranium, and close in on it as the beam goes on. */
	private static void ingredients(State state, PoseStack pose, SubmitNodeCollector out) {
		float part = state.part, turn = state.time * 0.03f + (state.working ? state.angle * 0.25f : 0);
		int light = state.part > 0 ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords;
		Vec3 middle = middle(state);
		for (int i = ParticleAcceleratorBlockEntity.VIBRANIUM; i < ParticleAcceleratorBlockEntity.ELEMENT; i++) {
			if (state.items[i].isEmpty()) continue;
			boolean diamond = i >= ParticleAcceleratorBlockEntity.DIAMONDS;
			Vec3 at = diamond ? turned(Mth.lerp(part, 3.3, 1) / 16, turn + i * Mth.HALF_PI).add(middle) : middle;
			float size = (diamond ? 0.17f : 0.25f) * (1 - 0.35f * part);
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.rotateDegrees(Axis.YP, -turn * (diamond ? 2 : 1) * Mth.RAD_TO_DEG);
			pose.scale(size, size, size);
			state.items[i].submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	private static void element(State state, PoseStack pose, SubmitNodeCollector out) {
		ItemStackRenderState element = state.items[ParticleAcceleratorBlockEntity.ELEMENT];
		if (element.isEmpty()) return;
		float size = SMALL * (1 - state.flash);
		pose.pushPose();
		pose.translate(HELD.x, HELD.y, HELD.z);
		pose.rotateDegrees(Axis.YP, -45); // seen from all four sides
		pose.scale(size, size, size);
		pose.translate(0, -UP, 0);
		state.holder.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		element.submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	private static void beams(State state, PoseStack pose, SubmitNodeCollector out, Vec3 eye) {
		float part = state.part, strike = Acceleration.strike(part);
		// A short trail at first, the whole ring in the end.
		int trail = Math.round(Mth.lerp(Math.min(1, part * 1.25f), PIECES * 0.35f, PIECES));
		double piece = Math.TAU / PIECES;
		out.submitCustomGeometry(pose, BEAM, (p, vc) -> {
			for (int i = 0; i < trail; i++) {
				float left = 1 - i / (float) trail, bright = Math.max(left, part * 0.7f) * (0.8f + 0.2f * part);
				Vec3 a = around(state.angle - i * piece), b = around(state.angle - (i + 1) * piece);
				ribbon(p, vc, a, b, eye, 0.17f + 0.08f * part, argb(CYAN, 0.85f * bright));
				ribbon(p, vc, a, b, eye, 0.055f + 0.03f * part, argb(WHITE, bright));
			}
			if (strike <= 0) return;
			float shiver = strike * (0.85f + 0.15f * Mth.sin(state.time * 2.3f));
			ribbon(p, vc, NOZZLE, middle(state), eye, 0.22f * shiver, argb(CYAN, strike));
			ribbon(p, vc, NOZZLE, middle(state), eye, 0.07f * shiver, argb(WHITE, strike));
		});
		out.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			glow(p, vc, around(state.angle), eye, 0.11f + 0.05f * part, argb(WHITE, 0.9f));
			if (strike > 0) glow(p, vc, NOZZLE, eye, 0.1f, argb(CYAN, 0.8f * strike));
			glow(p, vc, middle(state), eye, 0.16f + 0.04f * strike, argb(CYAN, 0.25f * part + 0.25f * strike));
			if (strike > 0) glow(p, vc, middle(state), eye, 0.09f * strike, argb(WHITE, 0.9f * strike));
		});
	}

	/** On the eight sides of the ring, not on a circle: it would go through the magnets. */
	private static Vec3 around(double angle) {
		double side = Math.PI / 4, from = Math.floor(angle / side) * side, along = (angle - from) / side;
		return turned(CORNER, from + side / 2).lerp(turned(CORNER, from + side * 1.5), along).add(0, HIGH, 0);
	}

	private static Vec3 turned(double far, double angle) {
		return new Vec3(far * Math.cos(angle), 0, far * Math.sin(angle));
	}

	private static int argb(int rgb, float alpha) {
		return (int) (255 * Math.clamp(alpha, 0f, 1f)) << 24 | rgb;
	}

	/** Always turned to the eye. */
	private static void ribbon(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 eye, float width, int argb) {
		Vec3 off = b.subtract(a).cross(eye.subtract(a.lerp(b, 0.5))).normalize().scale(width / 2);
		quad(pose, vc, a.add(off), b.add(off), b.subtract(off), a.subtract(off), argb);
	}

	private static void glow(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, Vec3 eye, float size, int argb) {
		Vec3 to = eye.subtract(at).normalize(), side = to.cross(Math.abs(to.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(size), up = side.cross(to);
		quad(pose, vc, at.add(side).add(up), at.subtract(side).add(up), at.subtract(side).subtract(up), at.add(side).subtract(up), argb);
	}

	/** Both ways round: the game leaves out what is seen from behind. */
	private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
		vertex(pose, vc, a, 0, 0, argb);
		vertex(pose, vc, b, 1, 0, argb);
		vertex(pose, vc, c, 1, 1, argb);
		vertex(pose, vc, d, 0, 1, argb);
		vertex(pose, vc, d, 0, 1, argb);
		vertex(pose, vc, c, 1, 1, argb);
		vertex(pose, vc, b, 1, 0, argb);
		vertex(pose, vc, a, 0, 0, argb);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, float u, float v, int argb) {
		vc.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
