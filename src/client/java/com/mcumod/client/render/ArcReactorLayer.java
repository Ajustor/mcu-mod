package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.ReactorTapView;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.ReactorTaps;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Arc reactor in the chest ({@code ArcReactorLayerRenderer} of the brief); that of a suit is drawn with the suit, and hides it. Drawn on every player whose synced
 * {@code HeroProfile.ironMan} is true — so other players see it in multiplayer — in third person and in the
 * inventory preview.
 *
 * <ul>
 *   <li>Anchored to the body part: follows sneaking, swimming, elytra poses.</li>
 *   <li>Fullbright emissive render type: glows in the dark, unaffected by world light.</li>
 *   <li>Pushed out in front of the chestplate when one is worn (no Z-fighting with the armour layer).</li>
 *   <li>Pulse amplitude/brightness follow ARC_ENERGY; flicker when overheating.</li>
 * </ul>
 */
public class ArcReactorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	public static final Identifier TEXTURE = McuMod.id("textures/entity/p1_arc_reactor_layer_emissive.png");
	private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucentEmissive(TEXTURE);
	/** The Mark VI shows the new element's triangle. */
	private static final RenderType TRIANGLE = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/p1_arc_reactor_triangle_emissive.png"));

	/** The Mark 45, behind a plate with six sides. */
	private static final RenderType HEXAGON = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/p1_arc_reactor_hexagon_emissive.png"));

	/** The Mark 85, part of the breastplate. */
	private static final RenderType PENTAGON = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/p1_arc_reactor_pentagon_emissive.png"));

	/** The light alone of each reactor, over its model put out (tools/gen_reactors.py). */
	private static final RenderType[] LIGHTS = java.util.stream.IntStream.range(0, ArcReactor.values().length)
			.mapToObj(i -> RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/reactor_light_" + i + ".png"))).toArray(RenderType[]::new);
	/** Its rim, on a model 16 units wide: what is behind goes into the chest. */
	private static final float RIM = 6.8f, FRONT = 9.95f;

	/** Reactor half-size in blocks (3x3 px on the 8 px wide torso). */
	private static final float HALF = 1.5f / 16f;
	/** Centre of the reactor below the neck pivot, in blocks (model space: +Y points down). */
	private static final float CENTER_Y = 3.5f / 16f;
	/** Torso front face is at z = -2 px; chestplate layer is inflated by 1 px. Small epsilon avoids Z-fighting. */
	private static final float Z_BARE = -2.05f / 16f;
	private static final float Z_ARMORED = -3.08f / 16f;
	/** The Hulkbuster wears its own, bigger one, far in front (tools/gen_suit_models.py). */
	private static final float Z_HULKBUSTER = -6.6f / 16f;

	/** One each: what is submitted is read later, when another player may have another one. */
	private static final ItemStackRenderState[] MODELS = java.util.stream.Stream.generate(ItemStackRenderState::new).limit(ArcReactor.values().length).toArray(ItemStackRenderState[]::new);

	public ArcReactorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState state,
			float yRot, float xRot) {
		if (state.isInvisible) return;
		ArcReactor suits = state.getData(McuRenderData.SUIT_REACTOR);
		boolean own = Boolean.TRUE.equals(state.getData(McuRenderData.IRON_MAN));
		if (!own && suits == null) return;

		int argb = colour(state);
		float taps = state.getDataOrDefault(McuRenderData.REACTOR_TAPS, -1f), tapped = taps < 0f ? 0f : ReactorTaps.light(taps);
		// Tapped before anything has come out of it: the suit is worn already, and there is none of it to see on the chest.
		float[] covered = state.getData(McuRenderData.NANO);
		boolean waits = taps >= 0f && covered != null && covered[SuitPart.TORSO.ordinal()] <= 0f;
		ItemStack chest = SuitParts.overTorso(waits ? NanoSuit.below(state.chestEquipment) : state.chestEquipment);
		if (tapped > 0f) argb = ReactorTapView.brighten(argb, tapped);
		// Pressed on the chest, the suitcase is the breastplate already.
		CasePose.Frame suitcase = state.getData(McuRenderData.SUITCASE);
		boolean folded = suitcase != null && suitcase.t >= CaseSequence.CLAMP && suitcase.pieces.contains(SuitPiece.CHEST);
		// The same for a breastplate the pod has just shut; that of the suit itself comes with it.
		PodPose.Frame pod = state.getData(McuRenderData.POD);
		boolean shut = pod != null && pod.reactorLight() >= 0f;
		if (shut && suits != null) return;
		SuitDefinition suit = shut ? Phase1Suits.MARK_VII : folded ? Phase1Suits.MARK_V : chest.getItem() instanceof MarkSuitPieceItem piece ? piece.suit() : null;
		if (suits != null && chest.isEmpty() && !folded) return; // it is not on yet
		boolean huge = suit == Phase2Suits.HULKBUSTER;
		float z = huge ? Z_HULKBUSTER : chest.isEmpty() && !folded && !shut ? Z_BARE : Z_ARMORED;
		// While the doors of a breastplate are open, that of the chest shows; its own light comes on last.
		SuitPlates plates = state.getData(McuRenderData.PLATES);
		float lit = shut ? pod.reactorLight() : folded ? CaseSequence.reactor(suitcase.t) : 1f;
		if (plates != null && suit != null && suit.equipMode().isPlated()) for (SuitPart part : SuitParts.of(chest)) lit = Math.min(lit, plates.lamps()[part.ordinal()]);

		poseStack.pushPose();
		getParentModel().body.translateAndRotate(poseStack);
		if (lit < 1f) {
			if (own) plugged(poseStack, collector, packedLight, state.outlineColor, ArcReactor.at(state.getDataOrDefault(McuRenderData.REACTOR, 0)), Z_BARE, argb);
			argb = Math.round((argb >>> 24) * lit) << 24 | argb & 0xFFFFFF;
		}
		if (suits != null) { // the suit draws it, unless it is a suitcase for now
			if (folded) plugged(poseStack, collector, packedLight, state.outlineColor, suits, z, argb);
			poseStack.popPose();
			return;
		}
		if (huge) {
			poseStack.popPose();
			poseStack.pushPose();
			SuitArmorRenderer.grow(poseStack, chest, state);
			getParentModel().body.translateAndRotate(poseStack);
		}
		int light = argb;
		// The suits of Stark have a housing of their own shape, but for the Mark 50: the reactor is what it comes out of.
		if (suit != null && suit.isPowered() && suit != Phase3Suits.MARK_50) {
			boolean triangle = suit == Phase1Suits.MARK_VI, hexagon = suit == Phase3Suits.MARK_45, pentagon = suit == Phase3Suits.MARK_85;
			float half = huge ? HALF * 1.6f : triangle ? HALF * 1.45f : hexagon ? HALF * 1.25f : pentagon ? HALF * 1.4f : HALF;
			collector.submitCustomGeometry(poseStack, triangle ? TRIANGLE : hexagon ? HEXAGON : pentagon ? PENTAGON : RENDER_TYPE, (pose, vc) ->
					GeometryUtil.quadXY(pose, vc, -half, CENTER_Y - half, half, CENTER_Y + half, z, light, LightCoordsUtil.FULL_BRIGHT));
		} else {
			ArcReactor reactor = suit == Phase3Suits.MARK_50 ? ArcReactor.NANOTECH
					: ArcReactor.at(state.getDataOrDefault(McuRenderData.REACTOR, 0));
			plugged(poseStack, collector, packedLight, state.outlineColor, reactor, z, light);
		}
		if (tapped > 0f) {
			int glow = Math.round(255 * tapped) << 24 | ReactorTapView.LIGHT;
			float wide = HALF * (2f + 3f * tapped);
			collector.order(1).submitCustomGeometry(poseStack, ReactorTapView.HALO, (pose, vc) ->
					GeometryUtil.quadXY(pose, vc, -wide, CENTER_Y - wide, wide, CENTER_Y + wide, z - 0.1f, glow, LightCoordsUtil.FULL_BRIGHT));
		}
		poseStack.popPose();
	}

	/**
	 * That of a suit, in the middle of its breastplate.
	 *
	 * @param pose where the body of whoever wears it is, or would be
	 * @param open how far its doors are, 0 to 1: it goes with one of them
	 * @param argb its light, none when it is out
	 */
	static void onSuit(PoseStack pose, SubmitNodeCollector collector, int packedLight, int outline, ArcReactor reactor, float open, int argb) {
		pose.pushPose();
		if (open > 0f) OpenSuitModel.onDoor(pose, open);
		plugged(pose, collector, packedLight, outline, reactor, Z_ARMORED, argb);
		pose.popPose();
	}

	/** As their gauge for whoever has the power; all of it for a suit alone, or one they were lent. */
	static int colour(HumanoidRenderState state) {
		Float arc = state.getData(McuRenderData.ARC_RATIO), heat = state.getData(McuRenderData.HEAT_RATIO);
		return pulseColor(state.ageInTicks, arc == null ? 1f : arc, heat == null ? 0f : heat);
	}

	/** The reactor itself, its plug in the chest. */
	private static void plugged(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int outline, ArcReactor reactor, float z, int argb) {
		ItemStack stack = new ItemStack(Phase1Items.reactor(reactor));
		stack.set(DataComponents.ITEM_MODEL, BuiltInRegistries.ITEM.getKey(stack.getItem()).withSuffix("_off"));
		ItemStackRenderState model = MODELS[reactor.ordinal()];
		Minecraft.getInstance().getItemModelResolver().updateForTopItem(model, stack, ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0);
		float size = (reactor == ArcReactor.NANOTECH ? 4.8f : 4f) / 16f, half = size / 2;
		float middle = z + (RIM - 8) / 16 * size, front = z - (FRONT - RIM) / 16 * size;
		poseStack.pushPose();
		poseStack.translate(0f, CENTER_Y, middle);
		poseStack.rotateDegrees(Axis.XP, 180f); // models stand upright, bodies are upside down
		poseStack.scale(size, size, size);
		model.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, outline);
		poseStack.popPose();
		if (argb >>> 24 == 0) return;
		collector.submitCustomGeometry(poseStack, LIGHTS[reactor.ordinal()], (pose, vc) ->
				GeometryUtil.quadXY(pose, vc, -half, CENTER_Y - half, half, CENTER_Y + half, front, argb, LightCoordsUtil.FULL_BRIGHT));
	}

	/**
	 * Ice-cyan core. Brightness: 35% when empty → 100% when full, with a slow breathing pulse; random-ish
	 * flicker above 80% heat.
	 */
	static int pulseColor(float ageInTicks, float arcRatio, float heatRatio) {
		float breathe = 0.85f + 0.15f * Mth.sin(ageInTicks * 0.12f);
		float level = (0.35f + 0.65f * Mth.clamp(arcRatio, 0f, 1f)) * breathe;
		if (heatRatio > 0.8f && Mth.sin(ageInTicks * 2.7f) > 0.4f) level *= 0.55f;
		int a = (int) (255 * Mth.clamp(level, 0.2f, 1f));
		return (a << 24) | 0x00BFF6FF & 0x00FFFFFF; // #BFF6FF ice cyan (docs/palette.json: iron_man.arc_core)
	}
}
