package com.mcumod.client.render.symbiote;

import com.mcumod.McuMod;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.phases.symbiote.Symbiote;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/** The symbiote over whoever it lives on, whatever they wear: it runs from the chest to the ends of the body, and back. */
public class SymbioteLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	/** How far it has spread, 0 to 1. */
	public static final RenderStateDataKey<Float> SPREAD = RenderStateDataKey.create(() -> "mcu:symbiote");
	private static final ModelLayerLocation BODY = new ModelLayerLocation(McuMod.id("symbiote"), "main");
	private static final Identifier SKIN = McuMod.id("textures/entity/symbiote/venom.png"), WAVE = McuMod.id("textures/entity/symbiote/wave.png");
	/** Of all the way, in a tick. */
	private static final float PACE = 1f / 16;

	private static final Map<Player, float[]> SPREADS = new WeakHashMap<>();
	private static HumanoidModel<AvatarRenderState> hand;

	private final HumanoidModel<AvatarRenderState> model;

	/** Wider over plates: nothing of them comes through. */
	private static final class Skin extends HumanoidModel<AvatarRenderState> {

		Skin(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			if (!state.headEquipment.isEmpty()) widen(head, 1.16f, 1.08f);
			if (!state.chestEquipment.isEmpty()) {
				widen(body, 1.08f, 1.01f);
				widen(rightArm, 1.1f, 1.02f);
				widen(leftArm, 1.1f, 1.02f);
			}
			if (!state.legsEquipment.isEmpty()) {
				widen(rightLeg, 1.08f, 1.01f);
				widen(leftLeg, 1.08f, 1.01f);
			}
		}

		private static void widen(ModelPart part, float wide, float tall) {
			part.xScale *= wide;
			part.yScale *= tall;
			part.zScale *= wide;
		}
	}

	public SymbioteLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		model = new Skin(context.bakeLayer(BODY));
		hand = new HumanoidModel<>(context.bakeLayer(BODY));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(BODY, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(1.08f), false), 64, 64));
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			for (Player player : level.players()) {
				boolean covers = Symbiote.form(player).isSeen();
				float[] spread = SPREADS.get(player);
				if (spread == null) {
					if (!covers) continue;
					SPREADS.put(player, spread = new float[2]);
				}
				spread[0] = spread[1];
				spread[1] = Mth.clamp(spread[1] + (covers ? PACE : -PACE), 0f, 1f);
				if (spread[0] == 0f && spread[1] == 0f) SPREADS.remove(player);
			}
		});
	}

	public static float spread(Player player, float partial) {
		float[] spread = SPREADS.get(player);
		return spread == null ? 0f : Mth.lerp(partial, spread[0], spread[1]);
	}

	/** Said of each figure before it is drawn. */
	public static void extract(Avatar one, AvatarRenderState state, float partial) {
		state.setData(SPREAD, one instanceof Player player ? spread(player, partial) : 0f);
	}

	private static RenderType type() {
		return RenderTypes.entityCutoutDissolve(SKIN, WAVE);
	}

	private static int reach(float spread) {
		return Math.min(254, Math.round(255 * spread)) << 24 | 0xFFFFFF;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		float spread = state.getDataOrDefault(SPREAD, 0f);
		if (state.isInvisible || spread <= 0f || McuRenderData.isGhost(state)) return;
		collector.order(4).submitModel(model, state, pose, type(), light, LivingEntityRenderer.getOverlayCoords(state, 0f), reach(spread), null, state.outlineColor);
	}

	/** First person: around the arm already posed by the game. */
	public static void renderHand(PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right, float spread) {
		if (hand == null || spread <= 0f) return;
		ModelPart sleeve = right ? hand.rightArm : hand.leftArm;
		sleeve.loadPose(arm.storePose());
		collector.order(4).submitModelPart(sleeve, pose, type(), light, OverlayTexture.NO_OVERLAY, null, reach(spread), 0);
	}
}
