package com.mcumod.client.render.thanos;

import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.client.render.hela.WalkingModel;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.thanos.entity.Thanos;
import com.mcumod.phases.thanos.entity.ThanosRules;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Thanos: with his helmet and his blade; then bareheaded, the gauntlet on, one stone bigger than the others while it works. */
final class ThanosModel extends WalkingModel {

	static final class Look extends WalkingModel.State {
		int phase = 1;
		boolean armed = true;
		/** A double: always as he is later on, and nothing but light. */
		boolean soul;
	}

	/** When the helmet goes, while he gets angry. */
	private static final int BARES = 26;
	private final ModelPart helmet = joint("helmet"), apron = joint("apron"), skirt = joint("skirt"), bracer = joint("left_bracer"), gauntlet = joint("gauntlet"), blade = joint("blade");
	private final ModelPart[] gems = {joint("gem_power"), joint("gem_space"), joint("gem_reality"), joint("gem_soul"), joint("gem_time"), joint("gem_mind")};

	ThanosModel(ModelPart root) {
		super(root, "thanos");
	}

	@Override
	public void setupAnim(State shown) {
		super.setupAnim(shown);
		Look state = (Look) shown;
		stand(state);
		float t = state.time, in = ease(t, 0, 7), stride = Math.min(1f, state.walkAnimationSpeed), step = state.walkAnimationPos * 0.62f;
		boolean bare = state.soul || state.phase > 2 || state.phase == 2 && !(state.action == Trooper.AWAKEN && t < BARES);
		helmet.visible = !bare;
		gauntlet.visible = bare;
		bracer.visible = !bare;
		blade.visible = state.armed;
		for (int i = 0; i < gems.length; i++) size(gems[i], lit(state.action, i) ? 1.75f + 0.25f * Mth.sin(state.ageInTicks * 0.6f) : 1f);

		// Slow and sure: he only leans from one foot to the other.
		hips.zRot = Mth.sin(step) * stride * 0.05f;
		chest.zRot = -hips.zRot;
		turn(rightArm, 1, -0.10f - 0.30f * Mth.cos(step) * stride, 0, 0.24f);
		turn(rightFore, 1, -0.55f, 0, 0);
		leftArm.zRot -= 0.12f;
		float pitch = 0.42f, yaw = 0.10f;
		switch (state.action) {
			case Thanos.ARRIVE -> {
				float speaks = ease(t, 48, 60) * (1 - ease(t, 88, 100)), nods = Mth.sin(t * 0.13f) * 0.06f;
				turn(leftArm, speaks, -0.75f + nods, 0, -0.35f);
				turn(leftFore, speaks, -0.75f, 0, 0);
				head.xRot += 0.10f * speaks + nods * speaks;
				float ready = ease(t, 96, 110);
				turn(rightArm, ready, -0.55f, 0, 0.75f);
				pitch = Mth.lerp(ready, pitch, 0.9f);
			}
			case Trooper.AWAKEN -> {
				// The helmet comes off with the back of the hand; then both fists.
				float lifts = ease(t, 10, 22) * (1 - ease(t, 30, 38)), roar = ease(t, 34, 42) * (1 - ease(t, 54, 60));
				crouch(0.6f * (1 - ease(t, 6, 20)));
				turn(leftArm, lifts, -2.5f, 0.35f, 0.15f);
				turn(leftFore, lifts, -0.75f, 0, 0);
				turn(rightArm, roar, -0.35f, 0, 1.05f);
				turn(leftArm, roar, -0.65f, 0, -1.05f);
				turn(leftFore, roar, -1.2f, 0, 0);
				chest.xRot -= 0.22f * roar;
				head.xRot -= 0.25f * roar;
			}
			case ThanosRules.SWEEP -> {
				int sign = state.soul ? 18 : ThanosRules.SWEEP_SIGN;
				float draw = ease(t, 0, sign - 4), cut = ease(t, sign - 4, sign + 4), back = ease(t, sign + 6, sign + 14), hold = draw * (1 - back);
				turn(rightArm, hold, -1.45f, Mth.lerp(cut, 1.05f, -0.95f), 0.05f);
				turn(rightFore, hold, -0.15f, 0, 0);
				turn(leftArm, hold, Mth.lerp(cut, -0.9f, 0.5f), 0, -0.6f);
				chest.yRot += Mth.lerp(cut, 0.7f, -0.7f) * hold;
				head.yRot -= chest.yRot * 0.8f;
				crouch(0.3f * hold);
				pitch = Mth.lerp(hold, pitch, 0);
				yaw = Mth.lerp(hold, yaw, Mth.lerp(cut, -0.5f, 0.9f));
			}
			case ThanosRules.WHIRL -> {
				float draw = ease(t, 0, 14), since = t - ThanosRules.WHIRL_SIGN, spin = since > 0 ? 1 - ease(since, 40, 47) : 0;
				turn(rightArm, draw, -1.5f, 0.1f, Mth.lerp(spin, 0.5f, 0.2f));
				turn(rightFore, draw, -0.1f, 0, 0);
				turn(leftArm, draw, -0.6f, 0, -0.9f);
				crouch(0.35f * draw);
				hips.yRot = since > 0 ? -since * 0.571f * (spin > 0 ? 1 : 0) : 0.7f * draw;
				if (since > 0) head.yRot = 0;
				pitch = Mth.lerp(draw, pitch, 0);
				yaw = since > 0 ? since * 0.9f : 0.4f * draw;
			}
			case ThanosRules.HURL -> {
				int sign = ThanosRules.HURL_SIGN;
				float draw = ease(t, 0, sign - 6), cast = ease(t, sign - 5, sign + 1), rest = ease(t, sign + 8, sign + 18), catches = state.armed && t > sign + 3 ? 1 : 0;
				turn(rightArm, draw, Mth.lerp(cast, 0.35f, -1.6f), Mth.lerp(cast, 0.9f, -0.35f), 0.35f);
				turn(rightFore, draw, Mth.lerp(cast, -1.3f, -0.1f), 0, 0);
				chest.yRot += Mth.lerp(cast, 0.8f, -0.55f) * draw * (1 - rest);
				head.yRot -= chest.yRot * 0.8f;
				turn(leftArm, draw * (1 - rest), Mth.lerp(cast, -1.2f, 0.4f), 0, -0.3f);
				// The hand stays open for its return.
				turn(rightArm, rest * (1 - catches), -1.45f, 0, 0.35f);
				crouch(0.35f * draw * (1 - rest));
				pitch = Mth.lerp(draw, pitch, 0);
				yaw = Mth.lerp(draw, yaw, 1.2f);
			}
			case ThanosRules.POWER -> {
				// Up, then the fist into the ground.
				int sign = ThanosRules.POWER_SIGN;
				float up = ease(t, 0, sign - 9), down = ease(t, sign - 5, sign), back = ease(t, sign + 12, sign + 22), hold = up * (1 - back);
				turn(leftArm, hold, Mth.lerp(down, -2.85f, -0.95f), 0, -0.05f);
				turn(leftFore, hold, Mth.lerp(down, -0.25f, -0.05f), 0, 0);
				chest.xRot += Mth.lerp(down, -0.20f, 0.75f) * hold;
				head.xRot -= Mth.lerp(down, 0.05f, 0.55f) * hold;
				crouch(1.05f * down * (1 - back));
			}
			case ThanosRules.SPACE -> {
				int sign = ThanosRules.SPACE_SIGN;
				float shut = ease(t, 2, 14) * (1 - ease(t, sign - 3, sign)), land = ease(t, sign - 1, sign + 1) * (1 - ease(t, sign + 5, sign + 14));
				turn(leftArm, shut, -1.55f, 0.35f, 0);
				turn(leftFore, shut, -0.85f, 0, 0);
				crouch(1.1f * land);
				chest.xRot += 0.45f * land;
				turn(leftArm, land, -0.7f, 0, -0.3f);
				turn(rightArm, land, 0.4f, 0, 0.8f);
			}
			case ThanosRules.REALITY -> {
				float wave = Mth.sin(t * Mth.TWO_PI / ThanosRules.REALITY_SIGN);
				turn(leftArm, in, -1.45f + 0.22f * wave, 0.15f, -0.15f);
				turn(leftFore, in, -0.35f - 0.25f * wave, 0, 0);
				chest.yRot += 0.25f * in;
				head.yRot -= 0.2f * in;
			}
			case ThanosRules.SOUL -> {
				float pull = ease(t, 4, ThanosRules.SOUL_SIGN), let = ease(t, ThanosRules.SOUL_SIGN, ThanosRules.SOUL_SIGN + 6);
				turn(leftArm, in, Mth.lerp(let, -1.25f, -1.2f), Mth.lerp(let, 0.75f * pull, -0.3f), Mth.lerp(let, 0, -0.85f));
				turn(leftFore, in, Mth.lerp(let, -1.4f, -0.2f), 0, 0);
				chest.xRot += Mth.lerp(let, 0.25f, -0.15f) * in;
			}
			case ThanosRules.MOON -> {
				int sign = ThanosRules.MOON_SIGN;
				float up = ease(t, 0, 14), pull = ease(t, 22, sign), back = ease(t, sign + 20, sign + 34), hold = up * (1 - back);
				turn(leftArm, hold, Mth.lerp(pull, -2.95f, -0.75f), 0, -0.2f);
				turn(leftFore, hold, Mth.lerp(pull, -0.1f, -1.0f), 0, 0);
				chest.xRot += Mth.lerp(pull, -0.25f, 0.3f) * hold;
				head.xRot -= Mth.lerp(pull, 0.45f, 0.1f) * hold;
				crouch(0.4f * pull * (1 - back));
			}
			case ThanosRules.SNAP -> {
				float up = ease(t, 0, 22), shakes = up * Mth.sin(state.ageInTicks * 1.9f) * 0.035f * (t / ThanosRules.SNAP_LASTS);
				turn(leftArm, up, -1.95f + shakes, 0.25f, -0.10f + shakes);
				turn(leftFore, up, -0.95f, 0, 0);
				turn(rightArm, up, 0.25f, 0, 0.55f);
				chest.xRot -= 0.10f * up;
				head.xRot = Mth.lerp(up, head.xRot, -0.15f);
				crouch(0.2f * up);
			}
			case Trooper.STAGGER, Trooper.DAZED -> reel(state);
			default -> { }
		}
		// The blade keeps the slant it was given, whatever the arm does.
		blade.xRot = -pitch - chest.xRot - rightArm.xRot - rightFore.xRot;
		blade.yRot = yaw;
		apron.xRot = -Math.max(0, -Math.min(rightLeg.xRot, leftLeg.xRot)) * 0.55f - chest.xRot * 0.1f;
		skirt.xRot = Math.max(0, Math.max(rightLeg.xRot, leftLeg.xRot)) * 0.25f + 0.02f;
	}

	private static boolean lit(int action, int gem) {
		return switch (action) {
			case ThanosRules.POWER, ThanosRules.MOON -> gem == 0;
			case ThanosRules.SPACE -> gem == 1;
			case ThanosRules.REALITY -> gem == 2;
			case ThanosRules.SOUL -> gem == 3;
			case ThanosRules.SNAP -> true;
			default -> false;
		};
	}

	private static void size(ModelPart part, float size) {
		part.xScale = part.yScale = part.zScale = size;
	}
}
