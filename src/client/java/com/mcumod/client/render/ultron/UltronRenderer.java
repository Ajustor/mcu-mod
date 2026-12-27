package com.mcumod.client.render.ultron;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronRules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ultron and those of his bodies that walk: plates over a dark frame full of cables, made like the suits (tools/ultron_bodies.py). */
public class UltronRenderer<T extends Trooper> extends HumanoidMobRenderer<T, UltronRenderer.State, UltronRenderer.Model> {

	public enum Shape {
		SENTINEL, STRIKER, MASTER;

		final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id("ultron_" + name().toLowerCase(java.util.Locale.ROOT)), "main");
	}

	public static final class State extends HumanoidRenderState {
		private int action;
		private float time;
		private boolean vibranium, empty;
	}

	public static final class Model extends HumanoidModel<State> {
		private final Shape shape;

		Model(ModelPart root, Shape shape) {
			super(root);
			this.shape = shape;
		}

		static LayerDefinition layer(Shape shape) {
			return SuitModelLoader.load("ultron_" + shape.name().toLowerCase(java.util.Locale.ROOT), "all");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float t = state.time, in = Mth.clamp(t / 6f, 0f, 1f), hum = Mth.sin(state.ageInTicks * 0.13f) * 0.03f;
			boolean striker = shape == Shape.STRIKER;
			float bend = striker ? 0.34f : 0.04f, down = striker ? 1.6f : 0f;
			if (striker) {
				rightArm.zRot += 0.22f;
				leftArm.zRot -= 0.22f;
			}
			switch (state.action) {
				case Trooper.AWAKEN -> {
					// Comes down with open arms, and lands on one knee.
					arms(-0.3f + hum, 1.05f + hum * 2, 1);
					rightLeg.xRot = -0.35f;
					leftLeg.xRot = 0.25f;
				}
				case Trooper.STAGGER, Trooper.DAZED -> {
					bend = 0.55f * in;
					down = 2.4f * in;
					arms(-0.7f, 0.25f, in);
					head.xRot = Mth.lerp(in, head.xRot, 0.5f);
				}
				case UltronDrone.FLY -> {
					bend = 0.5f;
					arms(0.55f + hum, 0.4f, 1);
					rightLeg.xRot = 0.55f + hum * 2;
					leftLeg.xRot = 0.7f - hum * 2;
					head.xRot = -0.3f;
				}
				case UltronDrone.PALM, Ultron.SWEEP -> {
					rightArm.xRot = Mth.lerp(in, rightArm.xRot, -Mth.HALF_PI + head.xRot);
					rightArm.yRot = Mth.lerp(in, rightArm.yRot, head.yRot - 0.06f);
					rightArm.zRot *= 1 - in;
					leftArm.xRot = Mth.lerp(in, leftArm.xRot, state.action == Ultron.SWEEP ? 0.5f : -0.6f);
					leftArm.zRot = -0.3f * in;
					bend += 0.06f * in;
				}
				case UltronDrone.BREAK -> {
					float hit = t < 14 ? Mth.clamp(t / 12f, 0f, 1f) : 1 - Mth.clamp((t - 14) / 3f, 0f, 1f);
					if (striker) {
						arms(Mth.lerp(hit, -0.9f, -2.6f), 0.2f, in);
						bend -= 0.2f * hit;
					} else {
						rightArm.xRot = leftArm.xRot = Mth.lerp(in, rightArm.xRot, -1.5f);
						rightArm.yRot = -0.25f * in;
						leftArm.yRot = 0.25f * in;
					}
				}
				case UltronDrone.CLAW -> {
					float draw = Mth.clamp(t / 9f, 0f, 1f), cut = Mth.clamp((t - 10f) / 3f, 0f, 1f);
					rightArm.xRot = Mth.lerp(cut, Mth.lerp(draw, rightArm.xRot, -2.6f), -0.4f);
					rightArm.zRot = Mth.lerp(cut, 0.7f * draw, -0.5f);
					leftArm.xRot = Mth.lerp(cut, Mth.lerp(draw, leftArm.xRot, -2.2f), -0.3f);
					leftArm.zRot = Mth.lerp(cut, -0.9f * draw, 0.5f);
					bend += Mth.lerp(cut, -0.25f * draw, 0.3f);
				}
				case UltronDrone.COIL, Ultron.COIL -> {
					float low = Mth.clamp(t / 10f, 0f, 1f);
					arms(0.8f, 0.45f, low);
					bend += 0.45f * low;
					down += 3f * low;
				}
				case UltronDrone.POUNCE, Ultron.BOUND -> {
					arms(-2.4f, 0.35f, 1);
					bend = 0.3f;
					rightLeg.xRot = -0.8f;
					leftLeg.xRot = 0.7f;
				}
				case UltronDrone.CLING -> {
					float pull = Mth.sin(t * 0.9f) * 0.25f;
					rightArm.xRot = -1.7f + pull;
					leftArm.xRot = -1.7f - pull;
					rightArm.yRot = -0.35f;
					leftArm.yRot = 0.35f;
					rightLeg.xRot = leftLeg.xRot = -1.2f;
					bend = -0.1f;
				}
				case Ultron.CALL -> {
					arms(-2.9f, 0.5f + hum * 2, in);
					head.xRot = Mth.lerp(in, head.xRot, -0.5f);
					bend = -0.12f * in;
				}
				case Ultron.MAGNET -> {
					// Lifts it all with his two hands, then lets it go.
					float up = Mth.clamp(t / 20f, 0f, 1f), drop = Mth.clamp((t - UltronRules.MAGNET_SIGN + 4) / 4f, 0f, 1f);
					arms(Mth.lerp(drop, Mth.lerp(up, -0.4f, -1.9f), -0.5f), Mth.lerp(up, 0.3f, 0.9f), in);
					bend = Mth.lerp(drop, -0.1f * up, 0.25f);
				}
				case Ultron.HUSK -> {
					float fall = Mth.clamp(t / 12f, 0f, 1f);
					arms(0.1f, 0.12f, fall);
					head.xRot = 0.75f * fall;
					head.yRot *= 1 - fall;
					bend = 0.4f * fall;
					down = 3.2f * fall;
				}
				default -> { }
			}
			body.xRot += bend;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
				part.y += down;
				part.z -= bend * 10;
			}
			// The hips stay over the legs when it bends.
			float knees = down * 0.1f;
			rightLeg.xRot -= knees;
			leftLeg.xRot += knees * 0.8f;
			rightLeg.y += down * 0.35f;
			leftLeg.y += down * 0.35f;
		}

		private void arms(float forward, float aside, float in) {
			rightArm.xRot = Mth.lerp(in, rightArm.xRot, forward);
			leftArm.xRot = Mth.lerp(in, leftArm.xRot, forward);
			rightArm.zRot = Mth.lerp(in, rightArm.zRot, aside);
			leftArm.zRot = Mth.lerp(in, leftArm.zRot, -aside);
		}
	}

	private final Identifier texture, second;
	private final float size;

	UltronRenderer(EntityRendererProvider.Context context, Shape shape, String name, float size) {
		super(context, new Model(context.bakeLayer(shape.layer), shape), 0.5f * size);
		this.size = size;
		texture = texture(name);
		second = texture("ultron_vibranium");
		addLayer(new Glow(this, RenderTypes.eyes(texture(name + "_glow")), false));
		if (shape == Shape.MASTER) addLayer(new Glow(this, RenderTypes.eyes(texture("ultron_vibranium_glow")), true));
	}

	private static Identifier texture(String name) {
		return McuMod.id("textures/entity/ultron/" + name + ".png");
	}

	/** Goes out when nobody is in there. */
	private static final class Glow extends EyesLayer<State, Model> {
		private final RenderType type;
		private final boolean vibranium;

		Glow(UltronRenderer<?> parent, RenderType type, boolean vibranium) {
			super(parent);
			this.type = type;
			this.vibranium = vibranium;
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector out, int light, State state, float yaw, float pitch) {
			boolean flickers = state.empty && (state.time > 14 || (int) state.time % 4 < 2);
			if (!flickers && state.vibranium == vibranium) super.submit(pose, out, light, state, yaw, pitch);
		}

		@Override
		public RenderType renderType() {
			return type;
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.vibranium = one instanceof Ultron ultron && ultron.isVibranium();
		state.empty = one instanceof Ultron ultron && ultron.isEmpty();
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(size, size, size);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.vibranium ? second : texture;
	}
}
