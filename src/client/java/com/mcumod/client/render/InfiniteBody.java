package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase2.synth.SynthBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;

/**
 * The sculpted bodies of tools/hexarch_body.py: the Hexarch, and the two outfits of a synthezoid, Ivory and Dusk. Of the Hexarch each stone is lit when
 * it is in; he has petals on the shoulders with three of them, blades along the forearms with four, a broken ring behind the head with all six.
 * Cut off from them, every light of theirs is out. Under a piece of armour they go back to a plain skin, which fits below anything.
 */
public final class InfiniteBody<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {

	/** In what is told of them: the stones on six bits, the one in use, and whether they are out. */
	private static final int USED = 6, OUT = 1 << 9, /** On four bits: how far the mask is raised. */ MASK = 10;

	private enum Look {
		HEXARCH, IVORY, DUSK;

		private final String id = name().toLowerCase(java.util.Locale.ROOT);
		private final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id("synthezoid"), id);
		private final Identifier skin = texture(""), light = texture("_light");
		private final Identifier[] gems = new Identifier[GauntletStones.STONES], edges = new Identifier[GauntletStones.STONES];
		private Body hand;

		Look() {
			for (int i = 0; i < gems.length; i++) {
				gems[i] = texture("_gem_" + i);
				edges[i] = texture("_edge_" + i);
			}
		}

		private Identifier texture(String end) {
			return McuMod.id("textures/entity/synth/" + id + end + ".png");
		}

		/** Null for a body that is not one of them. @param look see {@link SynthezoidRenderer#look} */
		static Look of(int kind, int look) {
			if (kind == SyntheticBody.INFINITE) return HEXARCH;
			if (kind != SyntheticBody.VISION) return null;
			return switch (look % SynthezoidRenderer.LOOKS) {
				case SynthBodies.IVORY -> IVORY;
				case SynthBodies.DUSK -> DUSK;
				default -> null;
			};
		}
	}

	private final Body[] models;
	private final ToIntFunction<S> kind;

	public InfiniteBody(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, ToIntFunction<S> kind) {
		super(parent);
		this.models = Arrays.stream(Look.values()).map(look -> new Body(context.bakeLayer(look.layer))).toArray(Body[]::new);
		for (Look look : Look.values()) look.hand = new Body(context.bakeLayer(look.layer));
		this.kind = kind;
	}

	static void register() {
		for (Look look : Look.values()) ModelLayerRegistry.registerModelLayer(look.layer, () -> SuitModelLoader.loadMoving(look.id));
	}

	/** Of a player: see {@link #USED}. */
	public static int of(LivingEntity one) {
		if (SyntheticBody.of(one) == SyntheticBody.VISION) return of(SynthezoidRenderer.look(one) < SynthezoidRenderer.LOOKS ? 1 << InfinityStone.MIND.ordinal() : 0);
		GauntletStones stones = Infinite.stones(one);
		return stones.set() | stones.selected() << USED | (Infinite.isCut(one) ? OUT : 0) | Math.round(Infinite.unmasked(one) * 15) << MASK;
	}

	/** Of an empty body: nobody uses them. */
	static int of(int set) {
		return set | (set == 0 ? 0 : Integer.numberOfTrailingZeros(set)) << USED;
	}

	private static Look look(int kind, HumanoidRenderState state) {
		boolean bare = state.headEquipment.isEmpty() && state.chestEquipment.isEmpty() && state.legsEquipment.isEmpty() && state.feetEquipment.isEmpty();
		return bare ? Look.of(kind, state.getDataOrDefault(McuRenderData.SYNTH_LOOK, 0)) : null;
	}

	/** Instead of a skin. */
	static boolean shows(int kind, HumanoidRenderState state) {
		return look(kind, state) != null;
	}

	/** Seen by whoever is in one of them. */
	public static boolean hasArms(LivingEntity one) {
		return Look.of(SyntheticBody.of(one), SynthezoidRenderer.look(one)) != null;
	}

	private static List<Identifier> lights(Look look, int told) {
		List<Identifier> lit = new java.util.ArrayList<>(List.of(look.light));
		if ((told & OUT) != 0) return lit;
		for (int i = 0; i < GauntletStones.STONES; i++) if ((told & 1 << i) != 0) lit.add(look.gems[i]);
		if (look == Look.HEXARCH && count(told) >= Body.BLADES) lit.add(look.edges[told >> USED & 7]);
		return lit;
	}

	private static int count(int told) {
		return Integer.bitCount(told & GauntletStones.ALL);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		Look look = look(kind.applyAsInt(state), state);
		if (state.isInvisible || McuRenderData.isGhost(state) || look == null) return;
		Body model = models[look.ordinal()];
		out.submitModel(model, state, pose, RenderTypes.entityCutout(look.skin), light, LivingEntityRenderer.getOverlayCoords(state, 0f), state.outlineColor);
		for (Identifier lit : lights(look, state.getDataOrDefault(McuRenderData.INFINITE, 0))) out.order(1).submitModel(model, state, pose, RenderTypes.eyes(lit), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
	}

	/** First person: their arm, where the game has put one's own. */
	public static void renderHand(LivingEntity one, PoseStack pose, SubmitNodeCollector out, int light, ModelPart arm, boolean right) {
		Look look = Look.of(SyntheticBody.of(one), SynthezoidRenderer.look(one));
		if (look == null || look.hand == null) return;
		int told = of(one);
		look.hand.dress(count(told));
		ModelPart mine = right ? look.hand.rightArm : look.hand.leftArm;
		mine.loadPose(arm.storePose());
		out.submitModelPart(mine, pose, RenderTypes.entityCutout(look.skin), light, OverlayTexture.NO_OVERLAY, null);
		for (Identifier lit : lights(look, told)) out.order(1).submitModelPart(mine, pose, RenderTypes.eyes(lit), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
	}

	private static final class Body extends HumanoidModel<HumanoidRenderState> {
		/** With how many stones each comes. */
		static final int PETALS = 3, BLADES = 4;

		private final ModelPart[] petals, blades;
		private final ModelPart ring, mask, rightTail, leftTail, rightFlap, leftFlap;

		Body(ModelPart root) {
			super(root);
			boolean six = head.hasChild("ring");
			petals = six ? new ModelPart[]{rightArm.getChild("right_petals"), leftArm.getChild("left_petals")} : new ModelPart[0];
			blades = six ? new ModelPart[]{rightArm.getChild("right_blade"), leftArm.getChild("left_blade")} : new ModelPart[0];
			ring = six ? head.getChild("ring") : null;
			mask = six ? head.getChild("mask") : null;
			rightTail = six ? body.getChild("right_tail") : null;
			leftTail = six ? body.getChild("left_tail") : null;
			rightFlap = six ? body.getChild("right_flap") : null;
			leftFlap = six ? body.getChild("left_flap") : null;
		}

		void dress(int stones) {
			for (ModelPart petal : petals) petal.visible = stones >= PETALS;
			for (ModelPart blade : blades) blade.visible = stones >= BLADES;
			if (ring != null) ring.visible = stones == GauntletStones.STONES;
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			dress(count(state.getDataOrDefault(McuRenderData.INFINITE, 0)));
			if (ring == null) return;
			float raised = net.minecraft.util.Mth.smoothstep((state.getDataOrDefault(McuRenderData.INFINITE, 0) >> MASK & 15) / 15f);
			mask.xRot = -1.43f * raised;
			mask.y += 2.9f * raised; // down onto the skull
			mask.z += 3.4f * raised;
			// The tails follow the legs, and lift when he moves.
			float pace = Math.min(1f, state.walkAnimationSpeed), sway = net.minecraft.util.Mth.sin(state.ageInTicks * 0.08f) * 0.03f, step = net.minecraft.util.Mth.cos(state.walkAnimationPos * 0.6662f) * pace;
			rightTail.xRot = 0.08f + pace * 0.55f + sway + step * 0.15f;
			leftTail.xRot = 0.08f + pace * 0.55f - sway - step * 0.15f;
			rightFlap.yRot = 1.4f;
			leftFlap.yRot = -1.4f;
			rightFlap.xRot = 0.1f + pace * 0.12f + sway;
			leftFlap.xRot = 0.1f + pace * 0.12f - sway;
			ring.zRot = net.minecraft.util.Mth.sin(state.ageInTicks * 0.05f) * 0.06f;
		}
	}
}
