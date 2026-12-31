package com.mcumod.client.render.outworld;

import com.mcumod.client.render.outworld.Stance.Turn;
import com.mcumod.phases.phase3.morag.KorathRules;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What Korath does with his body in his fight. Each of these begins and ends at rest, whatever comes next; one that is broken off is left from where it was
 * ({@link OutworldModel}). The rifle goes to his back and the blades to his hands along one road, walked one way or the other: see {@link #gesture}.
 */
final class KorathMoves {

	/** In pixels, from the neck: where his rifle hangs. As tools/morag_bodies.py has it. */
	static final Vector3f SLUNG = new Vector3f(-3.4f, 9.4f, 4.3f);
	static final Turn ACROSS = new Turn(0, -Mth.HALF_PI, -0.72f);
	/** Of the gesture: the hand is out to one side with the barrel up; behind the shoulder; the rifle hangs; the blades leave their sheaths, and are out. */
	static final float ASIDE = 0.22f, BEHIND = 0.35f, HUNG = 0.49f, GRASPED = 0.67f, OUT = 0.80f;
	/** The hilt on the right thigh; the other one is across from it. */
	private static final Vector3f HILT = new Vector3f(-5.6f, 11.2f, -2.4f);

	private static final Turn DOWN = new Turn(1.5f, 0, 0), NONE = Turn.NONE;
	private static final Stance RIGHT_UP = new Stance(new Turn(-2.45f, 0.15f, 0.50f), new Turn(-0.70f, 0.55f, 0), NONE, 0.40f, -0.04f), RIGHT_THROUGH = new Stance(new Turn(-0.80f, -0.85f, 0.10f), new Turn(-0.35f, 0.25f, -0.55f), NONE, -0.45f, 0.18f),
			LEFT_UP = new Stance(new Turn(-0.70f, -0.55f, 0), new Turn(-2.45f, -0.15f, -0.50f), NONE, -0.45f, -0.04f), LEFT_THROUGH = new Stance(new Turn(-0.35f, -0.25f, 0.55f), new Turn(-0.80f, 0.85f, -0.10f), NONE, 0.45f, 0.18f),
			BOTH_UP = new Stance(new Turn(-2.75f, 0.10f, 0.22f), new Turn(-2.75f, -0.10f, -0.22f), new Turn(-0.15f, 0, 0), 0, -0.18f), BOTH_DOWN = new Stance(new Turn(-0.62f, -0.22f, 0), new Turn(-0.62f, 0.22f, 0), new Turn(0.45f, 0, 0), 0, 0.42f),
			CROUCHED = new Stance(new Turn(0.75f, 0, 0.35f), new Turn(0.75f, 0, -0.35f), new Turn(0.35f, 0, 0), 0, 0.42f),
			KNEELS = new Stance(new Turn(-0.62f, -0.12f, 0.12f), new Turn(-0.62f, 0.12f, -0.12f), new Turn(0.95f, 0, 0), 0, 0.50f),
			STRAINS = new Stance(new Turn(-0.35f, -0.75f, 0.10f), new Turn(-0.35f, 0.75f, -0.10f), new Turn(0.3f, 0, 0), 0, 0.36f), SPREADS = new Stance(new Turn(0.20f, 0, 0.85f), new Turn(0.20f, 0, -0.85f), new Turn(-0.2f, 0, 0), 0, -0.14f);

	/** How he stands: his arms, how much lower than upright, in pixels, and how far his chin is down. */
	record Pose(Stance stance, float low, float nod) {
		Pose to(Pose other, float t) {
			return new Pose(stance.to(other.stance, t), Mth.lerp(t, low, other.low), Mth.lerp(t, nod, other.nod));
		}
	}

	private record Key(float at, Pose pose) {
	}

	private KorathMoves() {
	}

	private static Key key(float at, Stance stance, float low, float nod) {
		return new Key(at, new Pose(stance, low, nod));
	}

	/** From one to the next, slowing down at each of them. */
	private static Pose along(float time, Key... keys) {
		for (int i = 1; i < keys.length; i++) if (time < keys[i].at) return keys[i - 1].pose.to(keys[i].pose, Stance.smooth((time - keys[i - 1].at) / (keys[i].at - keys[i - 1].at)));
		return keys[keys.length - 1].pose;
	}

	/** With the blades out; null for what is no business of his own. */
	static Pose blades(int action, float time, boolean second, Stance rest) {
		Key still = key(0, rest, 0, 0);
		return switch (action) {
			case KorathRules.SLASH -> {
				int one = KorathRules.CUTS[0], two = KorathRules.CUTS[1], three = KorathRules.CUTS[2];
				yield along(time, still, key(one - 3, RIGHT_UP, 0, 0), key(one + 1, RIGHT_THROUGH, 0.6f, 0), key(one + 3, RIGHT_THROUGH, 0.6f, 0), key(two - 3, LEFT_UP, 0, 0), key(two + 1, LEFT_THROUGH, 0.6f, 0), key(two + 3, LEFT_THROUGH, 0.6f, 0),
						key(three - 4, BOTH_UP, 0, -0.15f), key(three + 1, BOTH_DOWN, 1.6f, 0.2f), key(three + 4, BOTH_DOWN, 1.6f, 0.2f), key(KorathRules.CUTS_LAST, rest, 0, 0));
			}
			case KorathRules.CROUCH -> along(time, still, key(KorathRules.crouches(second) * 0.6f, CROUCHED, 3f, -0.25f));
			case KorathRules.LEAP -> along(time, key(0, CROUCHED, 3f, -0.25f), key(4, BOTH_UP, 0, 0.1f), key(KorathRules.AIR - 3, BOTH_UP, 0, 0.25f), key(KorathRules.AIR, KNEELS, 2, 0.3f));
			case KorathRules.OPEN -> {
				int open = KorathRules.open(second);
				yield along(time, key(0, KNEELS, 4.4f, 0.45f), key(open - 9, KNEELS, 4.4f, 0.35f), key(open, rest, 0, 0));
			}
			case Trooper.AWAKEN -> along(time, still, key(14, STRAINS, 2, 0.55f), key(38, STRAINS, 2.2f, 0.6f), key(46, SPREADS, 0, -0.5f), key(54, SPREADS, 0, -0.45f), key(StoryBoss.AWAKENS, rest, 0, 0));
			default -> null;
		};
	}

	/** With the rifle in both hands. */
	static Pose rifle(int action, float time, boolean second, Stance rest, Stance aimed, Stance lowered) {
		return switch (action) {
			case Trooper.AIM -> {
				float kick = 0;
				for (int i = 0; i < KorathRules.SHOTS; i++) {
					float since = time - KorathRules.aims(second) - i * KorathRules.SHOT_EVERY;
					if (since >= 0 && since < 4) kick = 1 - since / 4;
				}
				Stance kicked = Stance.both(aimed.right().plus(-0.10f * kick, 0, 0), aimed.held().plus(-0.09f * kick, 0, 0), 0.10f * kick, -0.05f * kick);
				int lasts = KorathRules.burst(second);
				yield along(time, key(0, rest, 0, 0), key(6, kicked, 0, 0), key(lasts - 8, kicked, 0, 0), key(lasts, rest, 0, 0));
			}
			case Trooper.AWAKEN -> along(time, key(0, rest, 0, 0), key(14, lowered, 2, 0.55f), key(38, lowered, 2.2f, 0.6f), key(46, rest, 0, -0.5f), key(54, rest, 0, -0.45f), key(StoryBoss.AWAKENS, rest, 0, 0));
			default -> null;
		};
	}

	// ------------------------------------------------------------------------------------------------ from one to the other

	/** How far he is from the rifle in both hands, at 0, to the blades, at 1. Broken off, it goes on by itself: nobody is left with half of each. */
	static float drawn(int action, float time, int last, float lasted, boolean blades) {
		boolean gesture = KorathRules.isGesture(action), before = KorathRules.isGesture(last);
		if (!gesture && !before) return blades ? 1 : 0;
		float done = Math.clamp((gesture ? time : lasted + time) / KorathRules.GESTURE, 0f, 1f);
		return (gesture ? action : last) == KorathRules.DRAW ? done : 1 - done;
	}

	/**
	 * Somewhere on that road.
	 *
	 * @param hung    whether the rifle hangs on his back already; if not it is in the root of the model, there and turned so
	 * @param grasped whether the blades have left the sheaths, and how much of them is out
	 */
	record Gesture(Turn right, Turn left, boolean hung, Vector3f rifle, Turn turned, boolean grasped, float out, Turn blade) {
	}

	/**
	 * @param right, left   the shoulders, now
	 * @param body, bodily  where the neck is, and how the chest is turned: what hangs behind him goes with it
	 * @param ready, reached both arms with the rifle in them, and how the rifle is turned
	 * @param rest          the blades at rest
	 */
	static Gesture gesture(float p, Vector3f right, Vector3f left, Vector3f body, Quaternionf bodily, Turn ready, Turn reached, Turn held, Stance rest) {
		Vector3f hangs = bodily.transform(new Vector3f(SLUNG)).add(body), hilt = new Vector3f(HILT), other = new Vector3f(-HILT.x, HILT.y, HILT.z);
		Turn aside = swing(right, new Vector3f(-0.62f, 0.75f, -0.30f).add(right)), behind = swing(right, new Vector3f(-0.42f, 0.72f, 0.55f).add(right)), back = swing(right, hangs), at = swing(right, hilt);
		Turn arm = p < ASIDE ? ready.to(aside, ease(p, 0, ASIDE)) : p < BEHIND ? aside.to(behind, even(p, ASIDE, BEHIND)) : p < HUNG ? behind.to(back, out(p, BEHIND, HUNG)) : p < GRASPED ? back.to(at, ease(p, HUNG, GRASPED)) : at.to(rest.right(), ease(p, GRASPED, 1));
		Turn grasps = swing(left, other), hand = p < GRASPED ? reached.to(grasps, ease(p, 0.05f, 0.5f)) : grasps.to(rest.left(), ease(p, GRASPED, 1));
		Vector3f grip = Stance.at(right, arm, Stance.GRIP).lerp(hangs, ease(p, BEHIND, HUNG));
		// Turned on itself the way it will hang: the barrel tips over behind his head, not through it.
		Quaternionf up = quaternion(new Turn(-Mth.HALF_PI - 0.22f, 0, -0.1f)).rotateZ(-Mth.HALF_PI), slung = new Quaternionf(bodily).mul(quaternion(ACROSS)), turned = p < ASIDE ? quaternion(held).slerp(up, ease(p, 0, ASIDE)) : up.slerp(slung, ease(p, BEHIND - 0.06f, HUNG));
		Vector3f angles = turned.getEulerAnglesZYX(new Vector3f());
		return new Gesture(arm, hand, p >= HUNG, grip, new Turn(angles.x, angles.y, angles.z), p >= GRASPED, even(p, GRASPED, OUT), DOWN.to(rest.held(), ease(p, OUT - 0.04f, 1)));
	}

	private static float even(float p, float from, float to) {
		return Math.clamp((p - from) / (to - from), 0f, 1f);
	}

	private static float ease(float p, float from, float to) {
		return Stance.smooth(even(p, from, to));
	}

	private static float out(float p, float from, float to) {
		float left = 1 - even(p, from, to);
		return 1 - left * left;
	}

	static Quaternionf quaternion(Turn turn) {
		return new Quaternionf().rotationZYX(turn.z(), turn.y(), turn.x());
	}

	/** An arm towards that point without turning over on itself: for a hand that goes from front to back beside him. */
	static Turn swing(Vector3f shoulder, Vector3f point) {
		Vector3f way = new Vector3f(point).sub(shoulder).normalize();
		return new Turn((float) Math.asin(way.z), 0, (float) Math.atan2(-way.x, way.y));
	}
}
