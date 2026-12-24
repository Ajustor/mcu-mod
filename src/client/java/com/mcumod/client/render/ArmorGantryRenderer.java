package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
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
 * The frame of the armor gantry, the suit hanging behind it and the four arms that put it on (see {@link GantryArms}).
 * Status light: cyan when idle and loaded, amber while running. The picture is a pure function of phase and time, so
 * every client draws the same frame from the same synced state.
 */
public class ArmorGantryRenderer implements BlockEntityRenderer<ArmorGantryBlockEntity, ArmorGantryRenderState> {

	private static final Identifier ARM_TEXTURE = McuMod.id("textures/block/p1_armor_gantry_arm.png");
	private static final Identifier LIGHT_TEXTURE = McuMod.id("textures/block/p1_armor_gantry_emissive.png");
	private static final RenderType ARM = RenderTypes.entityCutout(ARM_TEXTURE);
	private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(LIGHT_TEXTURE);

	private static final int CYAN = 0xFF5FE6FF;
	private static final int AMBER = 0xFFFFB347;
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
		state.phase = seq.isRunning() ? seq.phase() : be.shownPhase();
		state.giveUp = 0f;
		if (seq.isRunning()) {
			state.time = Math.min(seq.ticks() + partialTick, seq.totalTicks());
		} else {
			state.time = be.shownTicks();
			float folding = be.foldingTicks() + partialTick;
			if (be.shownTicks() >= seq.totalTicks()) state.time += folding;
			else state.giveUp = Math.min(1f, folding / GantrySequence.TICKS_PER_PIECE);
		}
		int count = 0;
		for (SuitPiece p : SuitPiece.values()) {
			state.rack[p.ordinal()] = be.rackPiece(p);
			if (!be.rackPiece(p).isEmpty()) count++;
		}
		Vec3 platform = be.platformCenter();
		Player wearer = be.getLevel() == null ? null : be.getLevel().getNearestPlayer(platform.x, platform.y, platform.z, 1.3, false);
		state.platformFree = wearer == null;
		if (wearer != null) {
			Minecraft minecraft = Minecraft.getInstance();
			state.ownEyes = wearer == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
			state.wearer = wearer.getPosition(partialTick).subtract(platform);
			state.wearerSize = 0.9375f * wearer.getScale(); // players are drawn a little smaller than their model
			state.limbs = BodyAnim.standing(wearer, partialTick);
			state.wearerYaw = 180f - Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
		}
		state.rackCount = count;
	}

	@Override
	public void submit(ArmorGantryRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		GantryArms.Moment moment = GantryArms.at(state.phase, state.time), rest = GantryArms.at(GantrySequence.Phase.IDLE, 0);
		int light = state.lightCoords;
		rack(state, moment, poseStack, collector);

		// Arms follow whoever does not stand quite in the middle, less so when they are away from them.
		Vec3 aside = state.phase == GantrySequence.Phase.IDLE ? Vec3.ZERO : new Vec3(state.wearer.x, 0, state.wearer.z);
		double near = Mth.clamp(1 - moment.carrier().z / GantryArms.RACK_Z, 0, 1);
		Vec3 carrier = GantryArms.mix(moment.carrier(), rest.carrier(), state.giveUp), tool = GantryArms.mix(moment.tool(), rest.tool(), state.giveUp);
		double kept = 1 - state.giveUp, toolNear = moment.working() ? 1 : 0;
		float spin = moment.working() ? state.time * 1.4f : 0f;
		poseStack.pushPose();
		poseStack.translate(0.5f, 1f, 0.5f);
		collector.submitCustomGeometry(poseStack, ARM, (pose, vc) -> {
			for (int side = -1; side <= 1; side += 2) {
				GantryArms.carrier(pose, vc, new Vec3(side * carrier.x, carrier.y, carrier.z).add(aside.scale(near * kept)), side, light);
				GantryArms.tool(pose, vc, new Vec3(side * tool.x, tool.y, tool.z).add(aside.scale(toolNear * kept)), side, spin, light);
			}
		});
		poseStack.popPose();

		poseStack.pushPose();
		poseStack.translate(0.5f, 0f, 0.5f);
		collector.submitCustomGeometry(poseStack, ARM, (pose, vc) -> {
			// overhead frame + two vertical posts behind the platform
			GeometryUtil.box(pose, vc, -0.6f, FRAME_TOP, 0.35f, 0.6f, FRAME_TOP + 0.12f, 0.55f, 0xFFFFFFFF, light);
			GeometryUtil.box(pose, vc, -0.6f, 0.0f, 0.42f, -0.48f, FRAME_TOP, 0.55f, 0xFFFFFFFF, light);
			GeometryUtil.box(pose, vc, 0.48f, 0.0f, 0.42f, 0.6f, FRAME_TOP, 0.55f, 0xFFFFFFFF, light);
			// the rail the suit hangs from
			GeometryUtil.box(pose, vc, -0.04f, FRAME_TOP + 0.02f, 0.55f, 0.04f, FRAME_TOP + 0.1f, 1.0f, 0xFF4A4F58, light);
		});
		boolean running = state.phase != GantrySequence.Phase.IDLE;
		int color = running ? AMBER : CYAN;
		int alpha = running ? 255 : (state.rackCount > 0 ? 220 : 90);
		int argb = (alpha << 24) | (color & 0x00FFFFFF);
		collector.submitCustomGeometry(poseStack, LIGHT, (pose, vc) ->
				GeometryUtil.box(pose, vc, -0.08f, FRAME_TOP - 0.06f, 0.33f, 0.08f, FRAME_TOP, 0.36f, argb, LightCoordsUtil.FULL_BRIGHT));
		poseStack.popPose();
	}

	/** Waiting suit: standing on the platform when it is free, else hanging behind it but for what the arms are fitting. */
	private static void rack(ArmorGantryRenderState state, GantryArms.Moment moment, PoseStack pose, SubmitNodeCollector collector) {
		boolean standing = state.phase == GantrySequence.Phase.IDLE && state.platformFree;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = state.rack[piece.ordinal()];
			if (stack == null || stack.isEmpty()) continue;
			// Fitted a moment ago, but the server has not said yet that it is worn.
			boolean done = state.phase == GantrySequence.Phase.ASSEMBLING && state.giveUp == 0f
					&& (moment.piece() > piece.ordinal() || moment.piece() < 0 && state.time > GantrySequence.LEAD_IN_TICKS);
			pose.pushPose();
			pose.translate(0.5, 1, 0.5);
			if (done || moment.piece() == piece.ordinal()) {
				SuitArmorRenderer.renderPlates(stack, piece, done ? 1f : moment.part(), state, pose, collector);
			} else {
				if (!standing) pose.translate(0, 0, GantryArms.RACK_Z);
				SuitArmorRenderer.renderEmpty(stack, ArmorGantryBlockEntity.slotOf(piece), pose, collector, state.lightCoords);
			}
			pose.popPose();
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // the frame is taller than the block
	}
}
