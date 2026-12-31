package com.mcumod.client.render.station;

import com.mcumod.McuMod;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitPlates;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.RepairLight;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The suit that stands in a charging station, and its lights. The rest is a block model: tools/gen_station.py has the same numbers. */
public class SuitStationRenderer implements BlockEntityRenderer<SuitStationBlockEntity, SuitStationRenderer.State> {

	private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/block/suit_station_light.png"));
	private static final int CYAN = 0x66EBFF, AMBER = 0xFFA02E;
	private static final int LAMPS = 5, RING = 14, REPAIR = 28;
	/** Degrees a holder turns to let a suit through. */
	private static final float SWING = 78;
	/** How far down a suit goes to be out of sight, in blocks. */
	private static final float DEEP = 2.1f;
	/** Ticks of one breath. */
	private static final float BREATH = RepairLight.PERIOD;

	private final EntityRenderDispatcher entities;

	public SuitStationRenderer(BlockEntityRendererProvider.Context context) {
		entities = context.entityRenderer();
	}

	public static class State extends BlockEntityRenderState {
		/** Null without any. */
		HumanoidRenderState suit;
		float yaw, charge, time, below;
		boolean live, charging, battery;
		/** Around the piece that is being repaired, or null. */
		RepairLight repair;
		/** The two holders, and how far they are open. */
		final MovingBlockRenderState[] holders = {new MovingBlockRenderState(), new MovingBlockRenderState()};
		float open;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitStationBlockEntity station, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(station, state, partialTick, cameraPos, crumbling);
		state.yaw = station.front().toYRot();
		state.below = station.below(partialTick);
		state.suit = station.isEmpty() && station.sinking(SuitPiece.CHEST).isEmpty() ? null : StandingSuit.of(slot -> piece(station, slot), state.yaw, state.lightCoords);
		state.open = station.holders(partialTick);
		// A part that has just come goes on shutting there.
		if (state.suit != null) for (SuitFlight one : station.getLevel().getEntitiesOfClass(SuitFlight.class, new AABB(station.getBlockPos()).inflate(2), one -> station.getBlockPos().equals(one.dock()) && one.isInStation() && !one.isOver())) {
			SuitPlates plates = StandingSuit.plates(one, partialTick);
			if (plates != null) state.suit.setData(McuRenderData.PLATES, plates.with(state.suit.getData(McuRenderData.PLATES)));
		}
		if (station.getLevel() instanceof ClientLevel level) {
			for (int side = 0; side < 2; side++) {
				MovingBlockRenderState holder = state.holders[side];
				holder.randomSeedPos = holder.blockPos = station.getBlockPos();
				holder.blockState = station.getBlockState().setValue(SuitStationBlock.HALF, side == 0 ? SuitStationBlock.Half.LEFT_HOLDER : SuitStationBlock.Half.RIGHT_HOLDER);
				holder.biome = level.getBiome(station.getBlockPos());
				holder.cardinalLighting = level.cardinalLighting();
				holder.lightEngine = level.getLightEngine();
			}
		}
		state.battery = SuitCharge.isIn(station.chest());
		state.charge = SuitCharge.ratio(station.chest());
		state.live = station.isLive();
		state.charging = station.isCharging();
		state.repair = station.repairing() == null ? null : RepairLight.of(station.repairing());
		state.time = station.getLevel() == null ? 0 : station.getLevel().getGameTime() % (int) BREATH + partialTick;
	}

	private static ItemStack piece(SuitStationBlockEntity station, EquipmentSlot slot) {
		for (SuitPiece piece : SuitPiece.values()) if (ArmorGantryBlockEntity.slotOf(piece) == slot) return station.isEmpty() ? station.sinking(piece) : station.piece(piece);
		return ItemStack.EMPTY;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.suit != null) {
			pose.pushPose();
			pose.translate(0.5, SuitStationBlock.FLOOR - DEEP * state.below, 0.5);
			StandingSuit.submit(state.suit, entities, pose, collector, camera);
			pose.popPose();
		}
		for (int side = 0; side < 2; side++) {
			if (state.holders[side].lightEngine == null) continue;
			// Around the end of its arm, which is where the model has it when that looks north.
			Vec3 end = new Vec3(side == 0 ? -5.6 / 16 : 5.6 / 16, 0, 6 / 16.0).yRot((180 - state.yaw) * Mth.DEG_TO_RAD).add(0.5, 0, 0.5);
			pose.pushPose();
			pose.translate(end.x, 0, end.z);
			pose.rotateDegrees(Axis.YP, (side == 0 ? 1 : -1) * SWING * state.open);
			pose.translate(-end.x, 0, -end.z);
			collector.submitMovingBlock(pose, state.holders[side], 0);
			pose.popPose();
		}
		if (!state.live) return;
		float breath = state.charging ? 0.75f + 0.25f * Mth.cos(state.time / BREATH * Mth.TWO_PI) : 1f;
		boolean low = state.battery && state.charge < StarkPower.SUIT_LOW;
		int colour = low ? AMBER : CYAN;
		// At least one for a suit that has a battery: it says that it is low. None without a suit, only the ring, dimmed.
		int lit = state.battery ? Math.max(1, Mth.ceil(state.charge * LAMPS - 0.001f)) : 0;
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		pose.rotateDegrees(Axis.YP, 180 - state.yaw); // the model looks north
		pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
		pose.translate(-8, 0, -8);
		collector.submitCustomGeometry(pose, LIGHT, (at, vc) -> {
			for (int i = 0; i < lit; i++) {
				float x = 3.5f + 1.9f * (LAMPS - 1 - i); // from the left of whoever looks at it
				GeometryUtil.box(at, vc, x + 0.17f, 1.12f, -0.47f, x + 1.23f, 2.18f, -0.1f, argb(breath, colour), LightCoordsUtil.FULL_BRIGHT);
				GeometryUtil.box(at, vc, x + 0.4f, 1.35f, -0.5f, x + 1f, 1.95f, -0.2f, argb(breath, pale(colour)), LightCoordsUtil.FULL_BRIGHT);
			}
			int ring = argb(state.battery ? 0.95f * breath : 0.45f, colour);
			for (int i = 0; i < RING; i++) GeometryUtil.beam(at, vc, ring(i), ring(i + 1), 0.42, 0.42, ring, LightCoordsUtil.FULL_BRIGHT);
			for (float x : new float[]{-1.2f, 17.2f}) GeometryUtil.box(at, vc, x - 0.3f, 19.75f, 6.72f, x + 0.3f, 20.65f, 7.7f, ring, LightCoordsUtil.FULL_BRIGHT);
			if (state.repair != null) for (int i = 0; i < REPAIR; i++) GeometryUtil.beam(at, vc, around(state.repair, i, state.time), around(state.repair, i + 1, state.time), 0.09, 0.09, argb(0.9f, pale(CYAN)), LightCoordsUtil.FULL_BRIGHT);
			GeometryUtil.box(at, vc, 6.77f, 28.57f, 12.46f, 9.23f, 29.13f, 12.6f, ring, LightCoordsUtil.FULL_BRIGHT);
		});
		pose.popPose();
	}

	private static Vec3 ring(int i) {
		double angle = Math.PI * ((double) i / RING - 0.5);
		return new Vec3(8 + 9.2 * Math.sin(angle), 20.2, 7.6 + 5.2 * Math.cos(angle));
	}

	/** One corner of the thin light that goes up and down what is being repaired: the front is to the north here. */
	private static Vec3 around(RepairLight light, int i, float time) {
		double angle = 2 * Math.PI * i / REPAIR;
		return new Vec3(8 + 16 * light.side(angle), 16 * (SuitStationBlock.FLOOR + light.height(time)), 8 - 16 * light.front(angle));
	}

	/** The heart of a lamp. */
	private static int pale(int colour) {
		return colour | 0x909090;
	}

	private static int argb(float strength, int colour) {
		return Math.round(255 * strength) << 24 | colour;
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // the suit is taller than the block
	}
}
