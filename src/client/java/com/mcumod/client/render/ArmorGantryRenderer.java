package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Armor gantry renderer — placeholder geometry until the Blockbench model {@code p1_armor_gantry} lands.
 *
 * <p>Two mechanical arms hang from an overhead frame and travel down to the piece being fitted
 * (boots at the feet → helmet at head height), clamp, then go back up. Status light: cyan when idle and loaded,
 * amber while running. Animation is a pure function of (phase, time), so every client renders the same frame
 * from the same synced state (acceptance criterion 1).
 */
public class ArmorGantryRenderer implements BlockEntityRenderer<ArmorGantryBlockEntity, ArmorGantryRenderState> {

	private static final Identifier ARM_TEXTURE = McuMod.id("textures/block/p1_armor_gantry_arm.png");
	private static final Identifier LIGHT_TEXTURE = McuMod.id("textures/block/p1_armor_gantry_emissive.png");
	private static final RenderType ARM = RenderTypes.entityCutout(ARM_TEXTURE);
	private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(LIGHT_TEXTURE);

	private static final int CYAN = 0xFF5FE6FF;
	private static final int AMBER = 0xFFFFB347;
	/** Fitting height of each piece above the platform, in blocks (index = SuitPiece ordinal). */
	private static final float[] PIECE_HEIGHT = {1.15f, 1.55f, 2.2f, 2.75f};
	private static final float FRAME_TOP = 3.3f;

	public ArmorGantryRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public ArmorGantryRenderState createRenderState() {
		return new ArmorGantryRenderState();
	}

	@Override
	public void extractRenderState(ArmorGantryBlockEntity be, ArmorGantryRenderState state, float partialTick,
			Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
		GantrySequence seq = be.sequence();
		state.phase = seq.phase();
		state.time = seq.isRunning() ? Math.min(seq.ticks() + partialTick, seq.totalTicks()) : 0f;
		int count = 0;
		for (SuitPiece p : SuitPiece.values()) {
			state.rack[p.ordinal()] = be.rackPiece(p);
			if (!be.rackPiece(p).isEmpty()) count++;
		}
		Vec3 platform = be.platformCenter();
		state.platformFree = be.getLevel() == null
				|| be.getLevel().getNearestPlayer(platform.x, platform.y, platform.z, 1.3, false) == null;
		state.rackCount = count;
	}

	@Override
	public void submit(ArmorGantryRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		float armY = FRAME_TOP - 0.2f;
		float reach = 0f;
		if (state.phase != GantrySequence.Phase.IDLE) {
			float t = Math.max(0f, state.time - GantrySequence.LEAD_IN_TICKS);
			int index = Math.min(SuitPiece.values().length - 1, (int) (t / GantrySequence.TICKS_PER_PIECE));
			if (state.phase == GantrySequence.Phase.DISASSEMBLING) index = SuitPiece.values().length - 1 - index;
			float local = (t % GantrySequence.TICKS_PER_PIECE) / GantrySequence.TICKS_PER_PIECE; // 0..1 within piece
			// down (0→0.4), hold + clamp (0.4→0.7), up (0.7→1)
			float descend = local < 0.4f ? local / 0.4f : local < 0.7f ? 1f : 1f - (local - 0.7f) / 0.3f;
			descend = Mth.clamp(descend, 0f, 1f);
			armY = Mth.lerp(smooth(descend), FRAME_TOP - 0.2f, PIECE_HEIGHT[index]);
			reach = local >= 0.4f && local < 0.7f ? 0.12f : 0f; // arms close in to clamp
		}
		final float y = armY;
		final float r = reach;
		int light = state.lightCoords;
		rack(state, poseStack, collector, armY);

		poseStack.pushPose();
		poseStack.translate(0.5f, 0f, 0.5f);
		collector.submitCustomGeometry(poseStack, ARM, (pose, vc) -> {
			// overhead frame + two vertical posts behind the platform
			GeometryUtil.box(pose, vc, -0.6f, FRAME_TOP, 0.35f, 0.6f, FRAME_TOP + 0.12f, 0.55f, 0xFFFFFFFF, light);
			GeometryUtil.box(pose, vc, -0.6f, 0.0f, 0.42f, -0.48f, FRAME_TOP, 0.55f, 0xFFFFFFFF, light);
			GeometryUtil.box(pose, vc, 0.48f, 0.0f, 0.42f, 0.6f, FRAME_TOP, 0.55f, 0xFFFFFFFF, light);
			// left & right arms: carriage on the post + horizontal reach toward the wearer
			GeometryUtil.box(pose, vc, -0.62f, y - 0.08f, 0.2f, -0.3f + r, y + 0.08f, 0.45f, 0xFFFFFFFF, light);
			GeometryUtil.box(pose, vc, 0.3f - r, y - 0.08f, 0.2f, 0.62f, y + 0.08f, 0.45f, 0xFFFFFFFF, light);
		});
		boolean running = state.phase != GantrySequence.Phase.IDLE;
		int color = running ? AMBER : CYAN;
		int alpha = running ? 255 : (state.rackCount > 0 ? 220 : 90);
		int argb = (alpha << 24) | (color & 0x00FFFFFF);
		collector.submitCustomGeometry(poseStack, LIGHT, (pose, vc) ->
				GeometryUtil.box(pose, vc, -0.08f, FRAME_TOP - 0.06f, 0.33f, 0.08f, FRAME_TOP, 0.36f, argb, LightCoordsUtil.FULL_BRIGHT));
		poseStack.popPose();
	}

	/** Waiting suit: standing on the free platform. During a sequence: the piece being fitted hangs from the arms. */
	private static void rack(ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector, float armY) {
		boolean idle = state.phase == GantrySequence.Phase.IDLE;
		if (idle && !state.platformFree) return;
		int current = -1;
		if (!idle) {
			int index = Math.min(SuitPiece.values().length - 1,
					(int) (Math.max(0f, state.time - GantrySequence.LEAD_IN_TICKS) / GantrySequence.TICKS_PER_PIECE));
			current = state.phase == GantrySequence.Phase.DISASSEMBLING ? SuitPiece.values().length - 1 - index : index;
		}
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = state.rack[piece.ordinal()];
			if (stack == null || stack.isEmpty() || (!idle && piece.ordinal() != current)) continue;
			pose.pushPose();
			pose.translate(0.5f, 1f + (idle ? 0f : armY - PIECE_HEIGHT[piece.ordinal()]), 0.5f);
			SuitArmorRenderer.renderEmpty(stack, ArmorGantryBlockEntity.slotOf(piece), pose, collector, state.lightCoords);
			pose.popPose();
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // the frame is taller than the block
	}

	private static float smooth(float x) {
		return x * x * (3f - 2f * x);
	}
}
