package com.mcumod.core.suit;

import com.mcumod.core.suit.CaseRig.Limb;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the Mark VII pod is made of, and where each of it is at any moment of {@link PodSequence}. Inside is the suit as it is worn, in groups
 * that never bend: each goes from its place in the pod to where the open suit has it, then to its limb, where the closed suit has it. Around
 * them a hull of eight shells, which opens like a flower behind them and slides into the back; and four arms of two bones that hold those
 * groups until they have shut. In pixels, y down, the front towards -z. "Of the pod" is the space of the torso once the pod is on the back.
 * No Minecraft types, unit-tested.
 */
public final class PodRig {

	/** How far arms and legs are held out for the suit to shut on them, radians; the open suit is made for that. */
	public static final float ARMS_OUT = 1.2f, LEGS_OUT = 0.3f;
	/** Depth both halves of the hull meet at, half its width; a bone of an arm. The same as in tools/gen_pod.py. */
	public static final float MIDDLE = 1.7f, WIDE = 6f, BONE = 6.5f;
	/** How far behind the body it unfolds. */
	public static final float AWAY = 17f;
	/** How much higher than the body: the boots stay off the ground. */
	private static final float LIFTED = 3f;

	private static final float QUARTER = (float) Math.PI / 2;

	/** What moves in one go: a limb of the suit, or half of one. Its plates open on their own hinges besides, see {@link PodSequence#open}. */
	public enum Group {
		TORSO(Limb.BODY, false), HELMET(Limb.HEAD, false),
		RIGHT_ARM(Limb.RIGHT_ARM, false), LEFT_ARM(Limb.LEFT_ARM, false), RIGHT_GLOVE(Limb.RIGHT_ARM, true), LEFT_GLOVE(Limb.LEFT_ARM, true),
		RIGHT_LEG(Limb.RIGHT_LEG, false), LEFT_LEG(Limb.LEFT_LEG, false), RIGHT_BOOT(Limb.RIGHT_LEG, true), LEFT_BOOT(Limb.LEFT_LEG, true);

		public final Limb limb;
		/** The end of a limb: it slides out of the other half. */
		public final boolean end;

		Group(Limb limb, boolean end) {
			this.limb = limb;
			this.end = end;
		}

		private boolean isArm() {
			return limb == Limb.RIGHT_ARM || limb == Limb.LEFT_ARM;
		}

		private float side() {
			return Math.signum(limb.x);
		}
	}

	/** Of the hull; its name is that of its boxes. */
	public enum Shell {
		RIGHT_UPPER_BACK, LEFT_UPPER_BACK, RIGHT_UPPER_FRONT, LEFT_UPPER_FRONT, RIGHT_LOWER_BACK, LEFT_LOWER_BACK, RIGHT_LOWER_FRONT, LEFT_LOWER_FRONT;

		public final int side = ordinal() % 2 == 0 ? -1 : 1;
		public final boolean upper = ordinal() < 4, front = ordinal() % 4 > 1;
	}

	/** One of the mechanical arms, by what it holds. */
	public enum Holder {
		RIGHT_ARM(Group.RIGHT_ARM), LEFT_ARM(Group.LEFT_ARM), RIGHT_LEG(Group.RIGHT_LEG), LEFT_LEG(Group.LEFT_LEG);

		public final Group holds;

		Holder(Group holds) {
			this.holds = holds;
		}
	}

	/** Its bones, from their joint along y, then its shoulder, its elbow and its claw. */
	public record Arm(Matrix4f bone, Matrix4f fore, Matrix4f shoulder, Matrix4f elbow, Matrix4f claw) {
	}

	private PodRig() {
	}

	// ------------------------------------------------------------------------------------------------ the pod as a whole

	/** Nothing of the suit is seen before the hull is open enough, nor of the hull once it is in the back. */
	public static boolean isSuitSeen(float t) {
		return t >= PodSequence.UNFOLD + 2f;
	}

	public static boolean isSeen(Shell shell, float t) {
		return t < stowed(shell);
	}

	public static boolean isSeen(Holder holder, float t) {
		return isSuitSeen(t) && t < lets(holder) + 5f;
	}

	/** From the space of the pod to that of the torso: it dives nose first from far behind and above, turns along the back, waits, then hits it. */
	public static Matrix4f pod(float t) {
		float comes = CaseSequence.easeOut(t, 0f, PodSequence.UNFOLD), turns = PodSequence.ease(t, PodSequence.MATCH - 4f, PodSequence.UNFOLD), press = CaseSequence.easeIn(t, PodSequence.PRESS, PodSequence.BACK);
		float left = (1f - comes) * (1f - comes * 0.35f);
		float z = (AWAY + 210f * left) * (1f - press), y = -70f * left - LIFTED * turns * (1f - press), x = 26f * left * (1f - left) * 2f;
		return new Matrix4f().translation(x, y, z).translate(0f, 6f, MIDDLE).rotateX(QUARTER * (1f - turns)).rotateY(-2.4f * left).translate(0f, -6f, -MIDDLE);
	}

	// ------------------------------------------------------------------------------------------------ the suit

	/** In the pod, which is shut. */
	private static Matrix4f folded(Group group) {
		float s = group.side();
		if (group == Group.TORSO) return new Matrix4f();
		if (group == Group.HELMET) return new Matrix4f().translation(0f, 9.5f, 1.2f);
		if (group.isArm()) return new Matrix4f().translation(s * 1.06f, group.end ? -1.2f : 3.8f, 0.4f + 0.1f * s);
		return new Matrix4f().translation(s * 2.4f, group.end ? 1.8f : 7.4f, 0.9f);
	}

	/** Around the open suit: spread out, a little farther than where the body will have them. */
	private static Matrix4f open(Group group) {
		float s = group.side();
		if (group == Group.TORSO) return new Matrix4f();
		if (group == Group.HELMET) return new Matrix4f().translation(0f, -11f, 1.5f);
		if (group.isArm()) return new Matrix4f().translation(s * 8.5f, 1.2f, 0f).rotateZ(-s * ARMS_OUT);
		return new Matrix4f().translation(s * 5.2f, 13.4f, 0f).rotateZ(-s * LEGS_OUT);
	}

	/** From the space of a group to that of the pod. */
	private static Matrix4f inPod(Group group, float t) {
		float from = PodSequence.UNFOLD + (group == Group.HELMET ? 2f : group.end ? 5f : 2.5f), out = PodSequence.ease(t, from, group.end ? from + 5f : from + 6f);
		if (!group.end) return passing(folded(group), open(group), out, group == Group.HELMET ? 0f : -5f);
		// Folded over the other half until that one is out, then it slides along it.
		Group whole = Group.values()[group.ordinal() - 2];
		Matrix4f slid = blend(folded(whole).invert().mul(folded(group)), open(whole).invert().mul(open(group)), out);
		return inPod(whole, t).mul(slid);
	}

	/** How far a group is on its limb rather than on the pod. */
	private static float on(Group group, float t) {
		if (group == Group.TORSO) return 0f; // the pod is that already
		return group == Group.HELMET ? PodSequence.ease(t, PodSequence.HELMET, PodSequence.MASK - 1f) : PodSequence.ease(t, PodSequence.PRESS + 1f, PodSequence.BACK + 1f);
	}

	/** Where a group is. @param limb where each limb of the body is */
	public static Matrix4f place(Group group, float t, Function<Limb, Matrix4f> limb) {
		float on = on(group, t);
		if (on >= 1f) return new Matrix4f(limb.apply(group.limb));
		Matrix4f pod = new Matrix4f(limb.apply(Limb.BODY)).mul(pod(t)).mul(inPod(group, t));
		return on <= 0f ? pod : blend(pod, limb.apply(group.limb), on);
	}

	// ------------------------------------------------------------------------------------------------ the hull

	/** When a shell begins to slide into the back: those next to it first, the others behind them. */
	private static float stows(Shell shell) {
		return PodSequence.BACK + (shell.front ? 1.5f : 0f) + (shell.upper ? 0f : 1f);
	}

	private static float stowed(Shell shell) {
		return stows(shell) + 7f;
	}

	/** From where the shut pod has it to where it is, both in the space of the torso. @param body where that is */
	public static Matrix4f place(Shell shell, float t, Matrix4f body) {
		float s = shell.side, unfold = PodSequence.UNFOLD;
		float open = PodSequence.ease(t, unfold + 1.5f, unfold + 8f), hinge = PodSequence.ease(t, unfold, unfold + 7f);
		float middle = shell.upper ? 1f : 11f;
		Matrix4f at = new Matrix4f().translation(s * (shell.upper ? 4.4f : 3.4f) * open, (shell.upper ? -8f : 7f) * open, (shell.upper ? 1.5f : 5f) * open)
				.translate(0f, middle, 0f).rotateZ(s * (shell.upper ? 0.5f : -0.24f) * open).translate(0f, -middle, 0f);
		// The front ones hang from the outer edge of the others, and end up beside them.
		if (shell.front) at.translate(s * WIDE, 0f, MIDDLE).rotateY(-s * 2 * QUARTER * hinge).translate(-s * WIDE, 0f, -MIDDLE);
		float in = PodSequence.ease(t, stows(shell), stowed(shell));
		if (in > 0f) {
			// Across the back, then into it; no two of them at the same depth.
			float y = shell.upper ? 5f : -5f, z = -4.11f - 0.027f * (shell.ordinal() % 2 + (shell.upper ? 0 : 2)) - 0.07f * shell.ordinal() * (1f - in);
			Matrix4f stowed = new Matrix4f().translation(-s * 1.8f, y, z);
			if (shell.front) stowed = new Matrix4f().translation(-s * (2 * WIDE - 4.2f), y, z).translate(s * WIDE, 0f, MIDDLE).rotateY(-s * 2 * QUARTER).translate(-s * WIDE, 0f, -MIDDLE);
			at = passing(at, stowed, in, 3f);
		}
		return new Matrix4f(body).mul(pod(t)).mul(at);
	}

	// ------------------------------------------------------------------------------------------------ the mechanical arms

	/** When an arm lets go: what it held has shut. */
	public static float lets(Holder holder) {
		return PodSequence.inPlace(SuitPiece.CHEST) - (holder.ordinal() < 2 ? 0f : -0.5f);
	}

	/** What holds the helmet: two rails out of the back, that go down again with it. */
	public static boolean isRailSeen(float t) {
		return isSuitSeen(t) && t < PodSequence.MASK - 0.5f;
	}

	/** Its upper end is under the helmet, or in the torso for as long as the helmet is lower than that. */
	public static Matrix4f rail(float t, Function<Limb, Matrix4f> limb) {
		float up = inPod(Group.HELMET, t).m31() * (1f - on(Group.HELMET, t)), in = PodSequence.ease(t, PodSequence.HELMET + 0.5f, PodSequence.MASK - 1f);
		return new Matrix4f(limb.apply(Limb.BODY)).mul(pod(t)).translate(0f, Math.min(up, 0.6f), 4.7f - 4.2f * in);
	}

	/** Two bones from the back to what they hold; before and after, folded in the pack. */
	public static Arm arm(Holder holder, float t, Function<Limb, Matrix4f> limb) {
		boolean upper = holder.ordinal() < 2;
		float s = holder.holds.side(), out = PodSequence.ease(t, PodSequence.UNFOLD + 3f, PodSequence.UNFOLD + 8.5f), back = PodSequence.ease(t, lets(holder), lets(holder) + 4.5f);
		Matrix4f pod = new Matrix4f(limb.apply(Limb.BODY)).mul(pod(t)), held = place(holder.holds, t, limb);
		float reach = out * (1f - PodSequence.ease(t, lets(holder) + 0.5f, lets(holder) + 4.5f));
		Vector3f base = pod.transformPosition(new Vector3f(s * (1.2f + 2.7f * reach), upper ? 2.8f : 9.2f, 3.4f * reach));
		Vector3f grip = held.transformPosition(upper ? new Vector3f(s * 0.8f, 4.43f, 3.37f) : new Vector3f(0.04f, 5.03f, 3.23f));
		grip.lerp(pod.transformPosition(new Vector3f(s * 2.6f, upper ? 2.8f : 9.2f, 0f)), back);
		// The elbow is behind; before, inside the pod; after, along the back, in the torso.
		Vector3f elbow = new Vector3f(s * 0.5f * reach, upper ? 0.5f - reach : 0.5f * reach - 0.6f, 1.2f * reach);
		if (t < lets(holder)) elbow.set(s * 0.5f, upper ? -0.5f : -0.1f, 1.2f).lerp(new Vector3f(-s, 0f, 0.6f + 0.12f * s), 1f - out);
		return bent(base, grip, pod.transformDirection(elbow.normalize()), held.getNormalizedRotation(new Quaternionf()));
	}

	private static Arm bent(Vector3f from, Vector3f to, Vector3f pole, Quaternionf held) {
		Vector3f line = to.sub(from, new Vector3f());
		float far = Math.max(line.length(), 0.01f), reach = Math.min(far, 2f * BONE - 0.02f);
		line.div(far);
		Vector3f out = pole.sub(line.mul(pole.dot(line), new Vector3f()), new Vector3f()).normalize();
		Vector3f elbow = new Vector3f(from).fma(reach / 2f, line).fma((float) Math.sqrt(BONE * BONE - reach * reach / 4f), out);
		Quaternionf upper = along(new Vector3f(elbow).sub(from), out), fore = along(new Vector3f(to).sub(elbow), out);
		return new Arm(new Matrix4f().translationRotate(from, upper), new Matrix4f().translationRotate(elbow, fore), new Matrix4f().translationRotate(from, upper),
				new Matrix4f().translationRotate(elbow, along(line, out)), new Matrix4f().translationRotate(to, held));
	}

	/** Its y along that, its z towards the outside of the elbow. */
	private static Quaternionf along(Vector3f way, Vector3f out) {
		Vector3f y = way.normalize(), x = y.cross(out, new Vector3f()).normalize(), z = x.cross(y, new Vector3f());
		return new Matrix4f(x.x, x.y, x.z, 0f, y.x, y.y, y.z, 0f, z.x, z.y, z.z, 0f, 0f, 0f, 0f, 1f).getNormalizedRotation(new Quaternionf());
	}

	// ------------------------------------------------------------------------------------------------ in between

	/** Slid and turned, never bent. */
	private static Matrix4f blend(Matrix4f from, Matrix4f to, float part) {
		return new Matrix4f().translationRotate(from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), part),
				from.getNormalizedRotation(new Quaternionf()).slerp(to.getNormalizedRotation(new Quaternionf()), part));
	}

	/** The same, going round something by that much in depth. */
	private static Matrix4f passing(Matrix4f from, Matrix4f to, float part, float z) {
		return new Matrix4f().translation(0f, 0f, z * (float) Math.sin(Math.PI * part)).mul(blend(from, to, part));
	}
}
