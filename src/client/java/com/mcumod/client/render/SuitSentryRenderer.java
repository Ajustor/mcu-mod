package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.render.station.SuitJets;
import com.mcumod.client.render.station.SuitPose;
import com.mcumod.client.render.station.SwarmPicture;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitStance;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.warmachine.WarMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The empty suit: a dark inner frame wearing its pieces. In the air, its flames; in a fight, what leaves its palms; in parts, each where it flies. */
public class SuitSentryRenderer extends HumanoidMobRenderer<SuitSentry, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {

	private static final Identifier FRAME = McuMod.id("textures/entity/suit_sentry.png");
	/** The body of a zombie, but not its layer: a resource pack that gives zombies another shape would give it to the suits. */
	public static final ModelLayerLocation BODY = new ModelLayerLocation(McuMod.id("suit_sentry"), "main");
	private static final int REPULSOR = 0x5FE6FF;
	/** Ticks a shot is seen, and its arm takes to come back down from it. */
	private static final float BEAM = 6, RECOIL = 11;

	private final SuitJets jets;

	public SuitSentryRenderer(EntityRendererProvider.Context context) {
		super(context, new Inside(context.bakeLayer(BODY)), 0.5f);
		jets = new SuitJets(context);
		addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), HumanoidModel<HumanoidRenderState>::new), context.getEquipmentRenderer()));
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidRenderState state, float yRot, float xRot) {
				if (Phase1Suits.isOf(state.chestEquipment, WarMachine.SUIT)) SuitLimbsLayer.renderFolded(getParentModel().body, pose, collector, light);
			}
		});
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(BODY, () -> LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0f), 64, 64));
		SuitSentry.show = new SuitSentry.Show() {
			@Override
			public void fires(SuitSentry suit, Vec3 at) {
				CastFxHandler.impact((ClientLevel) suit.level(), at, REPULSOR, 6);
			}

			@Override
			public void flies(SuitSentry suit, float thrust) {
				ThrusterFx.roar(suit, 0.25f + 0.45f * thrust, 0.85f + 0.3f * thrust);
			}
		};
	}

	/** Only the one that is really there has more than its pose: the others are drawn from a plain state. */
	private static final class State extends HumanoidRenderState {
		Frame held;
		/** Each on its own way, or null. */
		SwarmPicture parts;
		float flicker;
		/** What it has just fired at, from its feet, with which palm, and how much of that is left to be seen, 0 to 1. */
		Vec3 hit;
		boolean right;
		float beam;
	}

	/** Not there once the suit is open: it has to be hollow. */
	private static final class Inside extends HumanoidModel<HumanoidRenderState> {
		Inside(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			root().visible = state.getDataOrDefault(McuRenderData.OPENING, 0f) <= 0f && !state.getDataOrDefault(McuRenderData.HOLLOW, false);
		}
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(SuitSentry sentry, float partial) {
		return super.getBoundingBoxForCulling(sentry, partial).inflate(sentry.mode() == Mode.APART ? 16 : sentry.mode() == Mode.GROUND ? 0 : 1);
	}

	@Override
	public void extractRenderState(SuitSentry sentry, HumanoidRenderState drawn, float partial) {
		super.extractRenderState(sentry, drawn, partial);
		drawn.setData(McuRenderData.OPENING, sentry.openness(partial));
		drawn.setData(McuRenderData.PLATES, sentry.isLit() ? null : SuitPlates.dark());
		if (!(drawn instanceof State state)) return;
		state.parts = null;
		state.held = null;
		state.hit = null;
		state.setData(McuRenderData.SUIT_POSE, null);
		if (sentry.isBusy() || sentry.isHulkbuster()) return;
		if (sentry.mode() == Mode.APART) {
			state.parts = new SwarmPicture(sentry, partial, state.lightCoords);
			return;
		}
		Frame held = state.held = sentry.look(partial);
		state.x = held.at().x;
		state.y = held.at().y;
		state.z = held.at().z;
		state.flicker = 0.9f + 0.2f * (float) Math.sin(state.ageInTicks * 2.3f);
		SuitStance stance = sentry.stance();
		float fired = sentry.fired(partial), back = fired >= RECOIL ? 0 : recoil(fired);
		boolean right = sentry.firedSide() > 0;
		Vec3 target = sentry.aimed(partial);
		state.setData(McuRenderData.SUIT_POSE, new SuitPose(held, null, new SuitPose.Gesture(target == null ? null : SuitJets.seen(held, target.subtract(held.at())),
				stance.aim(true, partial), stance.aim(false, partial), right ? back : 0, right ? 0 : back, stance.slump(partial), stance.legs(state.ageInTicks, partial))));
		if (fired >= BEAM || target == null) return;
		state.hit = target.subtract(held.at());
		state.right = right;
		state.beam = 1 - fired / BEAM;
	}

	/** Thrown back at once, down again slowly. */
	private static float recoil(float t) {
		return t < 1.5f ? t / 1.5f : 1 - SuitMotion.ease(t, 1.5f, RECOIL);
	}

	@Override
	protected float getShadowRadius(HumanoidRenderState state) {
		return state instanceof State suit && suit.parts != null ? 0f : super.getShadowRadius(state);
	}

	@Override
	public void submit(HumanoidRenderState drawn, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!(drawn instanceof State state)) {
			super.submit(drawn, pose, collector, camera);
			return;
		}
		if (state.parts != null) {
			state.parts.submit(new Vec3(state.x, state.y, state.z), entityRenderDispatcher, pose, collector, camera);
			return;
		}
		super.submit(state, pose, collector, camera);
		if (state.held == null) return;
		jets.submit(state, state.held, state.flicker, pose, collector);
		if (state.hit == null) return;
		Vec3 palm = jets.palm(state, state.held, state.right), way = state.hit.subtract(palm);
		BeamRenderer.beam(pose, collector, palm, state.hit, REPULSOR, 0.14f, state.beam);
		BeamRenderer.beam(pose, collector, palm, palm.add(way.normalize().scale(0.35)), REPULSOR, 0.34f, state.beam * state.beam);
	}

	@Override
	protected void setupRotations(HumanoidRenderState state, PoseStack pose, float bodyRot, float scale) {
		super.setupRotations(state, pose, bodyRot, scale);
		SuitPose held = state.getData(McuRenderData.SUIT_POSE);
		if (held != null) held.lean(pose);
	}

	/** As players are: the suit is the same size with nobody in it. */
	@Override
	protected void scale(HumanoidRenderState state, PoseStack pose) {
		pose.scale(0.9375f, 0.9375f, 0.9375f);
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return FRAME;
	}
}
