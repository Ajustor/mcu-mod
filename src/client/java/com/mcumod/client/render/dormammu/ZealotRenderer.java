package com.mcumod.client.render.dormammu;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.dormammu.entity.Kaecilius;
import com.mcumod.phases.dormammu.entity.KaeciliusRules;
import com.mcumod.phases.dormammu.entity.Zealot;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Layers of cloth and a smooth plate for a face, made like the suits (tools/dormammu_bodies.py). */
public class ZealotRenderer<T extends Trooper> extends HumanoidMobRenderer<T, ZealotRenderer.State, ZealotRenderer.Model> {

	public enum Look {
		ZEALOT, ZEALOT_ADEPT, KAECILIUS;

		final String name = name().toLowerCase(java.util.Locale.ROOT);
		final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id(name), "main");

		LayerDefinition build() {
			return SuitModelLoader.load(name, "all");
		}
	}

	public static final class State extends HumanoidRenderState {
		private int action;
		private float time;
	}

	public static final class Model extends HumanoidModel<State> {

		Model(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float t = state.time, in = Mth.clamp(t / 6f, 0f, 1f), hum = Mth.sin(state.ageInTicks * 0.11f) * 0.03f, bend = 0.05f;
			switch (state.action) {
				case Trooper.AWAKEN -> {
					// Steps out bent, and straightens.
					float up = Mth.clamp(t / Zealot.STEPS_OUT, 0f, 1f);
					bend = 0.7f * (1 - up);
					arms(Mth.lerp(up, -1.1f, -0.1f), 0.2f, 1);
				}
				case Trooper.STAGGER, Trooper.DAZED -> {
					bend = 0.5f * in;
					arms(-0.6f, 0.3f, in);
				}
				case Zealot.SLASH -> {
					// One blade, then the other.
					cut(rightArm, 1, Mth.clamp((t - Zealot.SLASH_SIGN + 3) / 4f, 0f, 1f), in);
					cut(leftArm, -1, Mth.clamp((t - Zealot.SLASH_AGAIN + 3) / 4f, 0f, 1f), in);
				}
				case Zealot.DASH, Trooper.WIND_UP -> {
					bend = 0.42f * in;
					arms(0.9f, 0.35f, in);
				}
				case Trooper.LUNGE -> {
					bend = 0.5f;
					arms(-1.5f, 0.5f, 1);
				}
				case Trooper.THROW, Kaecilius.CALL -> {
					arms(-2.6f + hum, 0.45f, in);
					bend = -0.12f * in;
				}
				case Kaecilius.BLADES -> arms(Mth.lerp(Mth.clamp((t - KaeciliusRules.BLADES_SIGN + 4) / 4f, 0f, 1f), -2.4f, -1.2f), 0.7f, in);
				case Kaecilius.FOLD -> {
					// Lifts the ground with both hands.
					arms(Mth.lerp(Mth.clamp(t / KaeciliusRules.FOLD_SIGN, 0f, 1f), 0.4f, -1.9f), 0.3f, in);
					bend = 0.3f * (1 - Mth.clamp(t / KaeciliusRules.FOLD_SIGN, 0f, 1f));
				}
				default -> {
					rightArm.zRot += 0.06f + hum;
					leftArm.zRot -= 0.06f + hum;
				}
			}
			body.xRot += bend;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) part.z -= bend * 10;
		}

		private static void cut(ModelPart arm, int side, float down, float in) {
			arm.xRot = Mth.lerp(in, arm.xRot, Mth.lerp(down, -2.7f, -0.5f));
			arm.zRot = Mth.lerp(in, arm.zRot, side * Mth.lerp(down, 0.6f, -0.5f));
		}

		private void arms(float forward, float aside, float in) {
			rightArm.xRot = Mth.lerp(in, rightArm.xRot, forward);
			leftArm.xRot = Mth.lerp(in, leftArm.xRot, forward);
			rightArm.zRot = Mth.lerp(in, rightArm.zRot, aside);
			leftArm.zRot = Mth.lerp(in, leftArm.zRot, -aside);
		}
	}

	private final Identifier texture;
	private final float size;

	ZealotRenderer(EntityRendererProvider.Context context, Look look, float size) {
		super(context, new Model(context.bakeLayer(look.layer)), 0.5f * size);
		this.size = size;
		texture = McuMod.id("textures/entity/dormammu/" + look.name + ".png");
		RenderType glow = RenderTypes.eyes(McuMod.id("textures/entity/dormammu/" + look.name + "_glow.png"));
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return glow;
			}
		});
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
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(size, size, size);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return texture;
	}
}
