package com.mcumod.phases.octopus;

import org.joml.Vector3f;

/** How the arms hold themselves when nobody tells them where to go. Poses only: {@link ArmMotion} is what takes time to come to them. No Minecraft types. */
public final class ArmPoses {

	/** Pixels a tick under which a body does not count as moving, and how many more it takes to have the arms right behind it. */
	private static final float SLOW = 2.6f, FAST = 3.2f;
	/** How far behind they trail. */
	private static final float TRAILS = 39f;
	/** The palm lights a little more now and then. */
	private static final float DIM = 0.62f;

	private final ArmPose other = new ArmPose();
	private final Vector3f way = new Vector3f();

	/**
	 * @param time in ticks, the same for everybody
	 * @param seed of its wearer: two of them side by side do not move together
	 * @param vx   how they move, in pixels a tick, from the body
	 */
	public ArmPose at(int arm, ArmBody body, ArmMode mode, float time, int seed, float vx, float vy, float vz, ArmPose to) {
		rest(arm, time, seed, to);
		float fold = mode == ArmMode.FOLD || body.crouches && mode != ArmMode.WALK ? 1f : 0.85f * (1f - body.room);
		if (fold > 0f) to.glide(fold(arm, time, seed, other), fold);
		float speed = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (mode == ArmMode.WALK && speed < 4f) { // at the pace of a walk
			vx *= 0.1f;
			vy = 0f;
			vz = -4f;
			speed = 4f;
		}
		float trails = ArmChain.smooth((speed - SLOW) / FAST) * (mode == ArmMode.FOLD ? 0.3f : 1f);
		if (trails > 0f) to.glide(trail(arm, time, seed, way.set(vx, vy, vz).div(-speed), other), Math.min(1f, trails * 1.2f));
		if (speed > 1f && body.ground && fold < 0.5f) step(arm, body.stride, Math.min(1f, speed / 4f), to);
		if (mode == ArmMode.CROSS) cross(arm, time, seed, to);
		if (body.energy < 1f) to.glide(limp(arm, body, trails, way, other), ArmChain.smooth(1f - body.energy));
		to.aim.normalize();
		return to;
	}

	/** Arched over the shoulders, or in a curve by the hips; each looks about on its own. */
	private static ArmPose rest(int arm, float time, int seed, ArmPose to) {
		int side = ArmChain.side(arm);
		float yaw = 0.62f * glance(time, seed, arm, 0, 83f), pitch = 0.36f * glance(time, seed, arm, 1, 97f), slow = time * (0.041f + 0.004f * arm) + own(seed, arm);
		float x = (float) Math.sin(slow), y = (float) Math.sin(slow * 0.73f + 1.3f), z = (float) Math.sin(slow * 0.57f + 2.6f);
		if (ArmChain.isUpper(arm)) {
			to.tip.set(side * (13.5f + 1.6f * x), -13f + 1.9f * y, -8f + 1.6f * z);
			look(to.aim, side * -0.12f + yaw, 0.2f + pitch);
			to.out.set(side * 0.5f, -0.75f, 0.62f);
			to.bend.set(side * 0.16f, -0.42f, 0.12f);
		} else {
			to.tip.set(side * (17.5f + 1.5f * x), 12.5f + 1.4f * y, -4f + 1.8f * z);
			look(to.aim, side * -0.1f + yaw, 0.3f + pitch);
			to.out.set(side * -0.55f, 0.5f, 1.15f);
			to.bend.set(side * 0.95f, -0.05f, -0.25f);
		}
		to.coil = 0f;
		to.open = 0.5f + 0.16f * glance(time, seed, arm, 2, 61f);
		to.glow = DIM + 0.12f * (float) Math.sin(slow * 1.9f);
		to.anger = 0f;
		to.roll = 0.5f * glance(time, seed, arm, 3, 120f);
		return to;
	}

	/** Rolled up against the back. */
	private static ArmPose fold(int arm, float time, int seed, ArmPose to) {
		int side = ArmChain.side(arm);
		float slow = time * 0.05f + own(seed, arm), breath = 0.5f * (float) Math.sin(slow);
		if (ArmChain.isUpper(arm)) {
			to.tip.set(side * 11.5f, -1.5f + breath, 6f);
			look(to.aim, side * 0.1f, 0.5f);
			to.out.set(side * 0.7f, -0.25f, 0.45f);
			to.bend.set(side * 0.05f, -0.1f, 0.25f);
		} else {
			to.tip.set(side * 12f, 12.5f + breath, 5f);
			look(to.aim, side * 0.1f, 0.35f);
			to.out.set(side * 0.7f, 0.25f, 0.45f);
			to.bend.set(side * 0.05f, 0.05f, 0.25f);
		}
		to.coil = 1f;
		to.open = 0.12f;
		to.glow = 0.45f;
		to.anger = 0f;
		to.roll = 0f;
		return to;
	}

	/** Around the side and across the chest, claw open and up: with the one of the other side, an X. */
	private static void cross(int arm, float time, int seed, ArmPose to) {
		int side = ArmChain.side(arm);
		boolean upper = ArmChain.isUpper(arm);
		float shakes = 0.5f * (float) Math.sin(time * 0.31f + own(seed, arm));
		// One in front of the other: they never go through each other.
		to.tip.set(side * -7.5f + shakes, (upper ? -1.5f : 5f) + 0.6f * shakes, side < 0 ? -15.5f : -12.5f);
		to.aim.set(side * -0.75f, -0.45f, -0.5f);
		to.out.set(side * 1f, upper ? -0.35f : 0.1f, 0.1f);
		to.bend.set(side * 1.1f, 0.15f, -0.55f);
		to.coil = 0f;
		to.open = 0.85f;
		to.glow = 1f;
		to.anger = 0.6f;
		to.roll = 0f;
	}

	/** Stretched out behind whatever way they go. @param back that way, of length one */
	private static ArmPose trail(int arm, float time, int seed, Vector3f back, ArmPose to) {
		int side = ArmChain.side(arm);
		boolean upper = ArmChain.isUpper(arm);
		float own = own(seed, arm), wave = (float) Math.sin(time * 0.19f + own), other = (float) Math.sin(time * 0.15f + own * 1.9f);
		float ahead = Math.max(0f, -back.z), along = Math.abs(back.y); // going backwards, they come around the body
		// The two of a side never on the same line: one over the other on the ground, one outside the other in the air.
		float apart = upper ? 7.5f + 9f * ahead - 1f * along : 7.5f + 9f * ahead + 9f * along;
		to.tip.set(back).mul(TRAILS).add(side * (apart + 2.4f * wave), (upper ? -3f : 10f) * (1f - along) + 6f * along + 2.4f * other, 7f + (upper ? 3f : 9f) * along + 2f * other * along);
		to.aim.set(back.x + side * 0.12f + 0.1f * wave, back.y + 0.1f * other, back.z).normalize();
		to.out.set(back.x * 0.5f + side * 0.35f, back.y * 0.5f + (upper ? -0.25f : 0.15f), back.z * 0.5f + 0.5f);
		to.bend.set(side * 0.12f + 0.2f * wave, 0.12f * other * (1f - along), 0.08f + 0.25f * other * along);
		to.coil = 0f;
		to.open = 0.22f;
		to.glow = DIM;
		to.anger = 0f;
		to.roll = 0.3f * wave;
		return to;
	}

	/** Each step is felt at the other end, late. */
	private static void step(int arm, float stride, float much, ArmPose to) {
		int side = ArmChain.side(arm);
		float beat = stride * 0.6662f - (ArmChain.isUpper(arm) ? 0.7f : 1.3f);
		to.tip.add(much * 2.6f * (float) Math.sin(beat), much * 1.3f * (float) Math.cos(2f * beat), much * side * 1.6f * (float) Math.sin(beat + 0.6f));
	}

	/** Down along the back, then on the ground behind. */
	private static ArmPose limp(int arm, ArmBody body, float trails, Vector3f back, ArmPose to) {
		int side = ArmChain.side(arm);
		boolean upper = ArmChain.isUpper(arm);
		float low = Math.min(body.floor() - 2f, upper ? 46f : 52f);
		if (body.ground) {
			to.tip.set(side * (upper ? 9f : 17f), low, upper ? 36f : 27f);
			to.aim.set(side * (upper ? 0.3f : 0.75f), 0.25f, 0.8f);
			to.out.set(side * 0.35f, -0.1f, 0.6f);
			to.bend.set(side * 0.05f, -0.12f, 0.12f); // too stiff to fall straight down
		} else {
			to.tip.set(side * (upper ? 6f : 8f), low, upper ? 13f : 9f);
			if (trails > 0f) to.tip.lerp(new Vector3f(back).mul(TRAILS).add(side * 9f, 6f, 9f), trails);
			to.aim.set(side * 0.1f, 1f - 2f * trails * Math.max(0f, -back.y), 0.1f);
			to.out.set(side * 0.3f, 0.2f, 0.7f);
			to.bend.set(0f, 0.1f, 0.1f);
		}
		to.coil = 0f;
		to.open = 0.3f;
		to.glow = to.anger = to.roll = 0f;
		return to;
	}

	// ------------------------------------------------------------------------------------------------ a will of their own

	private static void look(Vector3f aim, float yaw, float pitch) {
		float flat = (float) Math.cos(pitch);
		aim.set((float) Math.sin(yaw) * flat, (float) Math.sin(pitch), -(float) Math.cos(yaw) * flat);
	}

	/** Their rhythm: another for each arm of each wearer. */
	static float own(int seed, int arm) {
		return arm * 1.9f + (seed & 0xFF) * 0.37f;
	}

	/** From -1 to 1: it turns to something, stays a while, then to something else. */
	static float glance(float time, int seed, int arm, int which, float every) {
		float t = time / (every * (0.9f + 0.09f * arm)) + own(seed, arm) + which * 0.31f;
		int k = (int) Math.floor(t);
		int salt = seed * 31 + arm * 7 + which;
		float a = random(k - 1, salt), b = random(k, salt);
		return a + (b - a) * ArmChain.smooth((t - k) / 0.42f);
	}

	private static float random(int k, int salt) {
		int h = k * 0x27d4eb2d ^ salt * 0x165667b1;
		h = (h ^ h >>> 15) * 0x2c1b3c6d;
		h ^= h >>> 12;
		return (h & 0xFFFF) / 32767.5f - 1f;
	}
}
