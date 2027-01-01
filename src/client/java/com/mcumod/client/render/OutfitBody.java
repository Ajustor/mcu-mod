package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.core.progression.SyntheticBody;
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

/** The sculpted outfits of a synthezoid (tools/hexarch_body.py), Ivory and Dusk. Under a piece of armour they go back to a plain skin, which fits below anything. */
public final class OutfitBody<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {

	private enum Look {
		IVORY, DUSK;

		private final String id = name().toLowerCase(java.util.Locale.ROOT);
		private final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id("synthezoid"), id);
		private final Identifier skin = texture(""), light = texture("_light"), gem = texture("_gem_1");
		private Body hand;

		private Identifier texture(String end) {
			return McuMod.id("textures/entity/synth/" + id + end + ".png");
		}

		/** Null for a body that is not one of them. @param look see {@link SynthezoidRenderer#look} */
		static Look of(int kind, int look) {
			if (kind != SyntheticBody.VISION && kind != SyntheticBody.INFINITE) return null;
			return switch (look % SynthezoidRenderer.LOOKS) {
				case SynthBodies.IVORY -> IVORY;
				case SynthBodies.DUSK -> DUSK;
				default -> null;
			};
		}
	}

	private final Body[] models;
	private final ToIntFunction<S> kind;

	public OutfitBody(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, ToIntFunction<S> kind) {
		super(parent);
		this.models = Arrays.stream(Look.values()).map(look -> new Body(context.bakeLayer(look.layer))).toArray(Body[]::new);
		for (Look look : Look.values()) look.hand = new Body(context.bakeLayer(look.layer));
		this.kind = kind;
	}

	static void register() {
		for (Look look : Look.values()) ModelLayerRegistry.registerModelLayer(look.layer, () -> SuitModelLoader.load(look.id, "all"));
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

	/** The stone of the forehead goes out with it. */
	private static List<Identifier> lights(Look look, int outfit) {
		return outfit < SynthezoidRenderer.LOOKS ? List.of(look.light, look.gem) : List.of(look.light);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		Look look = look(kind.applyAsInt(state), state);
		if (state.isInvisible || McuRenderData.isGhost(state) || look == null) return;
		Body model = models[look.ordinal()];
		out.submitModel(model, state, pose, RenderTypes.entityCutout(look.skin), light, LivingEntityRenderer.getOverlayCoords(state, 0f), state.outlineColor);
		for (Identifier lit : lights(look, state.getDataOrDefault(McuRenderData.SYNTH_LOOK, 0))) out.order(1).submitModel(model, state, pose, RenderTypes.eyes(lit), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
	}

	/** First person: their arm, where the game has put one's own. */
	public static void renderHand(LivingEntity one, PoseStack pose, SubmitNodeCollector out, int light, ModelPart arm, boolean right) {
		Look look = Look.of(SyntheticBody.of(one), SynthezoidRenderer.look(one));
		if (look == null || look.hand == null) return;
		ModelPart mine = right ? look.hand.rightArm : look.hand.leftArm;
		mine.loadPose(arm.storePose());
		out.submitModelPart(mine, pose, RenderTypes.entityCutout(look.skin), light, OverlayTexture.NO_OVERLAY, null);
		for (Identifier lit : lights(look, SynthezoidRenderer.look(one))) out.order(1).submitModelPart(mine, pose, RenderTypes.eyes(lit), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
	}

	private static final class Body extends HumanoidModel<HumanoidRenderState> {
		Body(ModelPart root) {
			super(root);
		}
	}
}
