package com.mcumod.client.render.ultron;

import com.mcumod.McuMod;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronRules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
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
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ultron and those of his bodies that walk: a rib cage on a bare spine, plates over cables. The boxes are PARTS of tools/gen_ultron.py. */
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
			boolean master = shape == Shape.MASTER, striker = shape == Shape.STRIKER;
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild("head", cubes(0, 0).addBox(-3.5f, -8f, -3.5f, 7, 8, 7), PartPose.ZERO);
			head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
			head.addOrReplaceChild("brow", cubes(30, 0).addBox(-4f, -1f, -1.5f, 8, 2, 3, new CubeDeformation(-0.25f)), PartPose.offsetAndRotation(0, -6.2f, -2.6f, 0.16f, 0, 0));
			head.addOrReplaceChild("jaw", cubes(30, 6).addBox(-2.5f, -1f, -1.5f, 5, 2, 3), PartPose.offsetAndRotation(0, 0.1f, -2.6f, 0.1f, 0, 0));
			for (int side = -1; side <= 1; side += 2) {
				head.addOrReplaceChild("fin" + side, cubes(54, 0).mirror(side > 0).addBox(-0.5f, -6f, -1f, 1, 6, 5),
						PartPose.offsetAndRotation(side * 3.8f, master ? -4.6f : -3.4f, 0.4f, striker ? -0.9f : -0.5f, 0, side * (master ? 0.16f : 0.06f)));
			}
			if (master) head.addOrReplaceChild("crest", cubes(68, 0).addBox(-1.5f, -1.5f, -1f, 3, 3, 7), PartPose.offsetAndRotation(0, -7.6f, -1.2f, 0.32f, 0, 0));
			PartDefinition body = root.addOrReplaceChild("body", cubes(0, 16).addBox(-4.5f, 0f, -2.5f, 9, 6, 5), PartPose.ZERO);
			body.addOrReplaceChild("waist", cubes(30, 16).addBox(-2f, 5.6f, -1.5f, 4, 5, 3), PartPose.ZERO);
			body.addOrReplaceChild("pelvis", cubes(46, 16).addBox(-3f, 9.6f, -2f, 6, 3, 4), PartPose.ZERO);
			body.addOrReplaceChild("pack", cubes(68, 14).addBox(-3f, -0.6f, 0f, 6, 7, 3), PartPose.offsetAndRotation(0, 0.2f, 2.2f, 0.08f, 0, 0));
			if (master) body.addOrReplaceChild("collar", cubes(68, 28).addBox(-5f, -1.6f, -3f, 10, 3, 6), PartPose.ZERO);
			if (shape != Shape.SENTINEL) for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 2; i++) {
				body.addOrReplaceChild("spike" + side + i, cubes(90, 14).addBox(-0.5f, -6f, 0f, 1, 6, 3), PartPose.offsetAndRotation(side * (1.8f + i), 2.4f + i * 2.4f, 3.4f, -0.95f, side * 0.35f, 0));
			}
			for (boolean right : new boolean[]{true, false}) {
				int side = right ? -1 : 1;
				PartDefinition arm = root.addOrReplaceChild(right ? "right_arm" : "left_arm", cubes(0, 30).mirror(!right).addBox(-1.5f + side * 0.8f, -1f, -1.5f, 3, 6, 3), PartPose.offset(side * 5.2f, 2f, 0));
				arm.addOrReplaceChild("forearm", cubes(14, 30).mirror(!right).addBox(-2f + side * 0.9f, 4.4f, -2f, 4, 6, 4, new CubeDeformation(master ? 0.15f : 0f)), PartPose.ZERO);
				arm.addOrReplaceChild("pad", cubes(32, 28).mirror(!right).addBox(-2.5f, -2f, -2.5f, 5, 4, 5, new CubeDeformation(master ? 0.5f : 0f)), PartPose.offsetAndRotation(side * 1.1f, -0.9f, 0, 0, 0, side * 0.22f));
				if (shape != Shape.SENTINEL) for (int i = 0; i < 3; i++) {
					arm.addOrReplaceChild("claw" + i, cubes(92, 0).addBox(-0.5f, 0f, -0.5f, 1, 5, 1, new CubeDeformation(striker ? 0f : -0.12f)),
							PartPose.offsetAndRotation(side * 0.9f, striker ? 10.1f : 9.4f, -1.3f + i * 1.3f, (1 - i) * 0.16f, 0, side * -0.12f));
				}
				PartDefinition leg = root.addOrReplaceChild(right ? "right_leg" : "left_leg", cubes(0, 44).mirror(!right).addBox(-2f, 0f, -2f, 4, 6, 4, new CubeDeformation(-0.2f)), PartPose.offset(side * 2f, 12f, 0));
				leg.addOrReplaceChild("shin", cubes(18, 44).mirror(!right).addBox(-2f, 5f, -2f, 4, 6, 4), PartPose.ZERO);
				leg.addOrReplaceChild("foot", cubes(36, 44).mirror(!right).addBox(-2f, 10.05f, -3.6f, 4, 2, 6), PartPose.ZERO);
			}
			return LayerDefinition.create(mesh, 128, 64);
		}

		private static CubeListBuilder cubes(int u, int v) {
			return CubeListBuilder.create().texOffs(u, v);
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
