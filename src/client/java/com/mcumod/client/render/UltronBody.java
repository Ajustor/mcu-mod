package com.mcumod.client.render;

import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mcumod.McuMod;
import com.mcumod.core.progression.SyntheticBody;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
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

/**
 * The bodies of tools/ultron_bodies.py on whoever is Ultron or one of the drones he commands: the machine from the cradle, or a player whose
 * mind is in it. Under a piece of armour he goes back to a plain skin, which fits below anything.
 */
public final class UltronBody<S extends HumanoidRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {

	/** Nothing at all: these bodies are thinner than the skin they stand for. */
	public static final Identifier NO_SKIN = McuMod.id("textures/entity/synth/empty.png");
	private static final ModelLayerLocation MASTER = new ModelLayerLocation(McuMod.id("synthezoid"), "ultron"), DRONE = new ModelLayerLocation(McuMod.id("synthezoid"), "drone");
	private static HumanoidModel<HumanoidRenderState> hand;

	private final HumanoidModel<HumanoidRenderState> master, drone;
	private final ToIntFunction<S> kind;

	public UltronBody(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, ToIntFunction<S> kind) {
		super(parent);
		master = new HumanoidModel<>(context.bakeLayer(MASTER));
		drone = new HumanoidModel<>(context.bakeLayer(DRONE));
		hand = new HumanoidModel<>(context.bakeLayer(MASTER));
		this.kind = kind;
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(MASTER, () -> SuitModelLoader.load("ultron_master", "all"));
		ModelLayerRegistry.registerModelLayer(DRONE, () -> SuitModelLoader.load("ultron_sentinel", "all"));
	}

	public static boolean shows(int kind, HumanoidRenderState state) {
		return (kind == SyntheticBody.ULTRON || kind == Synthezoid.DRONE) && state.headEquipment.isEmpty() && state.chestEquipment.isEmpty() && state.legsEquipment.isEmpty() && state.feetEquipment.isEmpty();
	}

	private static Identifier texture(int kind, String end) {
		return McuMod.id("textures/entity/ultron/" + (kind == SyntheticBody.ULTRON ? "ultron" : "ultron_sentinel") + end + ".png");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		int who = kind.applyAsInt(state);
		if (state.isInvisible || McuRenderData.isGhost(state) || !shows(who, state)) return;
		HumanoidModel<HumanoidRenderState> model = who == SyntheticBody.ULTRON ? master : drone;
		out.submitModel(model, state, pose, RenderTypes.entityCutout(texture(who, "")), light, LivingEntityRenderer.getOverlayCoords(state, 0f), state.outlineColor);
		out.order(1).submitModel(model, state, pose, RenderTypes.eyes(texture(who, "_glow")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
	}

	/** First person: his arm, where the game has put one's own. */
	public static void renderHand(PoseStack pose, SubmitNodeCollector out, int light, ModelPart arm, boolean right) {
		if (hand == null) return;
		ModelPart mine = right ? hand.rightArm : hand.leftArm;
		mine.loadPose(arm.storePose());
		out.submitModelPart(mine, pose, RenderTypes.entityCutout(texture(SyntheticBody.ULTRON, "")), light, OverlayTexture.NO_OVERLAY, null);
		out.order(1).submitModelPart(mine, pose, RenderTypes.eyes(texture(SyntheticBody.ULTRON, "_glow")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
	}
}
