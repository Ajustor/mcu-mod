package com.mcumod.client.render;

import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.synth.SynthBodies;
import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

/** Vision, Ultron and his drones; also their looks on a player whose mind is in one of them (tools/gen_synth.py). */
public class SynthezoidRenderer extends HumanoidMobRenderer<Synthezoid, SynthezoidRenderer.State, HumanoidModel<SynthezoidRenderer.State>> {

	private static final Identifier[] SKINS = {null, McuMod.id("textures/entity/synth/vision.png"), McuMod.id("textures/entity/synth/ultron.png"),
			McuMod.id("textures/entity/synth/drone.png")};
	/** The colours of Vision, then the same without the stone; and the capes that go with them. */
	private static final Identifier[] VISIONS = {McuMod.id("textures/entity/synth/vision.png"), McuMod.id("textures/entity/synth/vision_ivory.png"), McuMod.id("textures/entity/synth/vision_dusk.png"),
			McuMod.id("textures/entity/synth/vision_bare.png"), McuMod.id("textures/entity/synth/vision_ivory_bare.png"), McuMod.id("textures/entity/synth/vision_dusk_bare.png")};
	private static final Identifier[] CAPES = {McuMod.id("textures/entity/synth/cape.png"), McuMod.id("textures/entity/synth/cape_ivory.png"), McuMod.id("textures/entity/synth/cape_dusk.png")};
	static final int LOOKS = CAPES.length;
	private static final ModelLayerLocation BODY = new ModelLayerLocation(McuMod.id("synthezoid"), "main");
	private static final ModelLayerLocation CAPE = new ModelLayerLocation(McuMod.id("synthezoid"), "cape");
	public static final int MIND = 0xFFD23F, RED = 0xFF3030;

	public static final class State extends AvatarRenderState {
		private int kind = SyntheticBody.VISION;
		/** Whose face it was left with, or null. */
		private PlayerSkin face;
	}

	/** Of a player: see {@link #VISIONS}. */
	public static int look(net.minecraft.world.entity.LivingEntity one) {
		return SynthBodies.look(one) + (one.getAttachedOrElse(McuAttachments.STONELESS, false) || VisionStone.areHidden(one) || Infinite.is(one) && !Infinite.stones(one).has(InfinityStone.MIND.ordinal()) ? CAPES.length : 0);
	}

	public static Identifier skin(int kind, int look) {
		if (kind == SyntheticBody.VISION || kind == SyntheticBody.INFINITE) return VISIONS[Mth.clamp(look, 0, VISIONS.length - 1)];
		return SKINS[Mth.clamp(kind, 1, SKINS.length - 1)];
	}

	/** Nothing but the cape, following the body it hangs from. */
	private static final class CapeModel extends HumanoidModel<HumanoidRenderState> {
		private final ModelPart cape;

		CapeModel(ModelPart root) {
			super(root);
			cape = body.getChild("cape");
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO).addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
			PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
			body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 0).addBox(-6, 0, 0, 12, 21, 1), PartPose.offsetAndRotation(0, 0.1f, 2.15f, 0.08f, 0, 0));
			for (String limb : new String[]{"right_arm", "left_arm", "right_leg", "left_leg"}) root.addOrReplaceChild(limb, CubeListBuilder.create(), PartPose.ZERO);
			return LayerDefinition.create(mesh, 32, 32);
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			if (state.getDataOrDefault(McuRenderData.SYNTH_LOOK, 0) % LOOKS != SynthBodies.CLASSIC) cape.z = 3.3f; // behind the back of a sculpted body
			cape.xRot += Math.min(1f, state.walkAnimationSpeed) * 0.6f + Mth.sin(state.ageInTicks * 0.07f) * 0.04f;
		}
	}

	/** The golden cape of Vision, on him or on whoever took his body. */
	public static final class Cape<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {
		private final CapeModel model;
		private final ToIntFunction<S> kind;

		public Cape(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, ToIntFunction<S> kind) {
			super(parent);
			this.model = new CapeModel(context.bakeLayer(CAPE));
			this.kind = kind;
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
			if (state.isInvisible || McuRenderData.isGhost(state) || kind.applyAsInt(state) != SyntheticBody.VISION || !state.chestEquipment.isEmpty()) return;
			collector.submitModel(model, state, pose, RenderTypes.entityCutout(CAPES[state.getDataOrDefault(McuRenderData.SYNTH_LOOK, 0) % CAPES.length]), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		}
	}

	private final HumanoidModel<State> plain, wide, slim;

	/** A player's body poses whatever state says what a player shows, and ours does. */
	@SuppressWarnings("unchecked")
	private static HumanoidModel<State> person(EntityRendererProvider.Context context, boolean slim) {
		return (HumanoidModel<State>) (HumanoidModel<?>) new PlayerModel(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
	}

	public SynthezoidRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(BODY)), 0.5f);
		plain = model;
		wide = person(context, false);
		slim = person(context, true);
		ToIntFunction<State> shown = state -> state.face == null ? state.kind : SyntheticBody.HUMAN;
		addLayer(new Cape<>(this, context, shown));
		addLayer(new OutfitBody<>(this, context, shown));
		addLayer(new InfiniteBody<>(this, context, shown));
		addLayer(new StonesLayer<>(this));
		addLayer(new UltronBody<>(this, context, shown));
	}

	/** What the plain body wears, which may be nothing: see {@link UltronBody}. */
	public static Identifier skin(int kind, HumanoidRenderState state) {
		return UltronBody.shows(kind, state) || OutfitBody.shows(kind, state) || InfiniteBody.shows(kind, state) ? UltronBody.NO_SKIN : skin(kind, state.getDataOrDefault(McuRenderData.SYNTH_LOOK, 0));
	}

	public static void register() {
		UltronBody.register();
		OutfitBody.register();
		InfiniteBody.register();
		ModelLayerRegistry.registerModelLayer(BODY, () -> LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0f), 64, 64));
		ModelLayerRegistry.registerModelLayer(CAPE, CapeModel::layer);
		EntityRendererRegistry.register(Phase2Entities.SYNTHEZOID, SynthezoidRenderer::new);
		Synthezoid.beam = (synth, end) -> {
			// Vision fires from his forehead, Ultron's drones from the palm.
			boolean vision = synth.kind() == SyntheticBody.VISION;
			var from = synth.getEyePosition().add(synth.getViewVector(1f).scale(0.35)).add(0, vision ? 0.18 : -0.5, 0);
			BeamRenderer.add(from, end, vision ? MIND : RED, vision ? 0.13f : 0.09f, 7);
			DynamicLights.flash(from, 11, 5);
			DynamicLights.flash(end, 12, 6);
		};
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Synthezoid synth, State state, float partialTick) {
		super.extractRenderState(synth, state, partialTick);
		state.kind = synth.kind();
		state.face = synth.getAttached(McuAttachments.DISGUISE) instanceof ResolvableProfile face ? DisguisedFaces.skin(face) : null;
		state.showHat = state.showJacket = state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = true;
		boolean hides = state.face != null || synth.getAttachedOrElse(McuAttachments.STONES_HIDDEN, false);
		state.setData(McuRenderData.SYNTH_LOOK, Mth.clamp(synth.look(), 0, CAPES.length - 1) + (hides || (synth.stones() & 1 << InfinityStone.MIND.ordinal()) == 0 ? CAPES.length : 0));
		state.setData(McuRenderData.SYNTH_STONES, state.kind == SyntheticBody.VISION && !hides ? synth.stones() : 0);
		state.setData(McuRenderData.INFINITE, state.kind == SyntheticBody.INFINITE ? InfiniteBody.of(synth.stones()) : 0);
		state.setData(McuRenderData.GHOST, synth.isPhasing());
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.face != null ? state.face.body().texturePath() : skin(state.kind, state);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		model = state.face == null ? plain : state.face.model() == PlayerModelType.SLIM ? slim : wide;
		super.submit(state, pose, collector, camera);
	}
}
