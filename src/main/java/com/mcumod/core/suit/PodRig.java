package com.mcumod.core.suit;

import com.mcumod.core.suit.CaseRig.Limb;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the Mark VII pod is made of, and where each of it is at any moment of {@link PodSequence}. Inside is the suit as it is worn, in groups
 * that never bend: each goes from its place in the pod to where the open suit has it, then to its limb, where the closed suit has it. Around
 * them a hull of eight shells, which opens like a flower, lets them out, gathers behind the back plate and slides into it; and four arms of
 * two bones that hold those groups until they have shut. Without a breastplate there is no back to go into: the hull waits behind, folds and
 * flies off. In pixels, y down, the front towards -z. "Of the pod" is the space of the torso once the pod is on the back.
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

	/** Depth, in the gathered hull, where the arms fold when there is no back plate. */
	private static final float IN_HULL = 7.4f;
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

	/**
	 * One arrival. @param pieces what there is of the suit in it @param up where the sky is, in the space of the torso of its owner
	 * @param turn how far the pod is still behind them as they turn, radians around that, see {@link PodHeading}
	 */
	public record Load(Set<SuitPiece> pieces, Vector3f up, float turn) {

		public static final Load WHOLE = new Load(EnumSet.allOf(SuitPiece.class), new Vector3f(0f, -1f, 0f), 0f);

		private boolean hasBack() {
			return pieces.contains(SuitPiece.CHEST);
		}

		/** An arm without anything to hold stays in the hull. */
		private boolean has(Holder holder) {
			return holder.holds.isArm() ? hasBack() : pieces.contains(SuitPiece.LEGS) || pieces.contains(SuitPiece.BOOTS);
		}
	}

	private PodRig() {
	}

	// ------------------------------------------------------------------------------------------------ the pod as a whole

	/** Nothing of the suit is seen before the hull is open enough, nor of the hull once it is in the back. */
	public static boolean isSuitSeen(float t) {
		return t >= PodSequence.UNFOLD + 2f;
	}

	public static boolean isSeen(Shell shell, float t, Load load) {
		return load.hasBack() ? t < stowed(shell) : t < PodSequence.LENGTH;
	}

	public static boolean isSeen(Holder holder, float t, Load load) {
		return load.has(holder) && isSuitSeen(t) && t < lets(holder) + 5f;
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

	/** The space of the pod around that body: it follows whoever turns a little late as it comes, and not at all once it touches them. */
	private static Matrix4f pod(float t, Matrix4f body, Load load) {
		float turn = load.turn * (1f - PodSequence.ease(t, PodSequence.PRESS, PodSequence.BACK));
		return new Matrix4f(body).rotate(turn, load.up).mul(pod(t));
	}

	/** Where a group is. @param limb where each limb of the body is */
	public static Matrix4f place(Group group, float t, Function<Limb, Matrix4f> limb, Load load) {
		float on = on(group, t);
		if (on >= 1f) return new Matrix4f(limb.apply(group.limb));
		Matrix4f pod = pod(t, limb.apply(Limb.BODY), load).mul(inPod(group, t));
		return on <= 0f ? pod : blend(pod, limb.apply(group.limb), on);
	}

	// ------------------------------------------------------------------------------------------------ the hull

	/** The shells are out of the way of what comes out; they gather behind the back plate; without one, they shut again and go. */
	private static final float APART = PodSequence.UNFOLD + 6.5f, GATHERED = PodSequence.PRESS + 0.5f, FOLDS = 50.5f, GOES = 54f;
	/** How far behind its place in the back a gathered shell is; how far behind the body the pod shuts again; how far it goes. */
	private static final float BEHIND = 7.4f, CLEAR = 12f, GONE = 320f;

	/** When a shell begins to slide into the back: those next to it first. */
	private static float stows(Shell shell) {
		return PodSequence.BACK + 0.4f * shell.ordinal();
	}

	private static float stowed(Shell shell) {
		return stows(shell) + 4.5f;
	}

	/** One over the other, across the back. @param in 0 behind it, 1 in it: no two of them ever have an edge or a face at the same place */
	private static Matrix4f across(Shell shell, float in) {
		int n = shell.ordinal();
		float s = shell.side, z = -4.11f - 0.027f * (n % 2 + (shell.upper ? 0 : 2)) + (BEHIND + 0.26f * n) * (1f - in);
		Matrix4f at = new Matrix4f().translation(-s * (shell.front ? 2 * WIDE - 4.2f : 1.83f) + 0.029f * n, (shell.upper ? 5f : -5f) + 0.041f * n, z);
		return shell.front ? at.mul(hinged(shell, 1f)) : at;
	}

	/** The front ones hang from the outer edge of the others, and end up beside them. */
	private static Matrix4f hinged(Shell shell, float part) {
		return new Matrix4f().translation(shell.side * WIDE, 0f, MIDDLE).rotateY(-shell.side * 2 * QUARTER * part).translate(-shell.side * WIDE, 0f, -MIDDLE);
	}

	/** Out of the way. */
	private static Matrix4f apart(Shell shell, float open, float hinge) {
		float s = shell.side, middle = shell.upper ? 1f : 11f;
		Matrix4f at = new Matrix4f().translation(s * (shell.upper ? 4.4f : 3.4f) * open, (shell.upper ? -8f : 7f) * open, (shell.upper ? 1.5f : 5f) * open)
				.translate(0f, middle, 0f).rotateZ(s * (shell.upper ? 0.5f : -0.24f) * open).translate(0f, -middle, 0f);
		return shell.front ? at.mul(hinged(shell, hinge)) : at;
	}

	/** From where the shut pod has it to where it is, both in the space of the torso. @param body where that is */
	public static Matrix4f place(Shell shell, float t, Matrix4f body, Load load) {
		float unfold = PodSequence.UNFOLD, gather = PodSequence.ease(t, APART - 0.8f, GATHERED);
		Matrix4f at = apart(shell, PodSequence.ease(t, unfold + 1f, APART), PodSequence.ease(t, unfold, APART - 0.5f));
		if (gather > 0f) at = passing(at, across(shell, 0f), gather, 5f);
		if (load.hasBack()) {
			if (t > stows(shell)) at = across(shell, PodSequence.ease(t, stows(shell), stowed(shell)));
		} else if (t > FOLDS) {
			// The very same way back, a little farther from them, then up.
			float shut = PodSequence.ease(t, FOLDS + 0.8f, GOES + 0.5f);
			at = off(t, load).mul(blend(across(shell, 0f), new Matrix4f(), shut));
			if (shell.front) at = off(t, load).mul(blend(across(shell, 0f).mul(hinged(shell, 1f).invert()), new Matrix4f(), shut)).mul(hinged(shell, 1f - shut));
		}
		return pod(t, body, load).mul(at);
	}

	/** The hull that nothing holds back: away from the body, its nose to the sky. */
	private static Matrix4f off(float t, Load load) {
		Quaternionf up = new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), load.up);
		float far = GONE * CaseSequence.easeIn(t, GOES, PodSequence.LENGTH);
		return new Matrix4f().translation(load.up.x * far, load.up.y * far, load.up.z * far + CLEAR * PodSequence.ease(t, FOLDS, GOES - 0.5f)).translate(0f, 6f, MIDDLE)
				.rotate(new Quaternionf().slerp(up, PodSequence.ease(t, FOLDS + 2f, GOES + 2.5f))).translate(0f, -6f, -MIDDLE);
	}

	// ------------------------------------------------------------------------------------------------ the mechanical arms

	/** When an arm lets go: what it held has shut. */
	public static float lets(Holder holder) {
		return holder.holds.isArm() ? PodSequence.inPlace(SuitPiece.CHEST) : PodSequence.inPlace(SuitPiece.LEGS);
	}

	/** What holds the helmet: two rails out of the back, that go down again with it. */
	public static boolean isRailSeen(float t, Load load) {
		return load.pieces.contains(SuitPiece.HELMET) && isSuitSeen(t) && t < PodSequence.MASK - 0.5f;
	}

	/** Its upper end is under the helmet, or in the torso for as long as the helmet is lower than that. Without a back it goes into the hull. */
	public static Matrix4f rail(float t, Function<Limb, Matrix4f> limb, Load load) {
		float up = inPod(Group.HELMET, t).m31() * (1f - on(Group.HELMET, t)), in = PodSequence.ease(t, PodSequence.HELMET + 0.5f, PodSequence.MASK - 1f);
		return pod(t, limb.apply(Limb.BODY), load).translate(0f, Math.min(up, 0.6f), 4.7f + (load.hasBack() ? -4.2f : IN_HULL - 4.7f) * in);
	}

	/** Two bones from the back to what they hold; before and after, folded in the pack. */
	public static Arm arm(Holder holder, float t, Function<Limb, Matrix4f> limb, Load load) {
		boolean upper = holder.holds.isArm(), boots = !load.pieces.contains(SuitPiece.LEGS);
		float s = holder.holds.side(), out = PodSequence.ease(t, PodSequence.UNFOLD + 3f, PodSequence.UNFOLD + 8.5f), back = PodSequence.ease(t, lets(holder), lets(holder) + 4.5f);
		Matrix4f pod = pod(t, limb.apply(Limb.BODY), load), held = place(boots && !upper ? Group.values()[holder.holds.ordinal() + 2] : holder.holds, t, limb, load);
		// Where it is folded once it is done: in the torso, or in the hull if that is not to be covered.
		float in = load.hasBack() ? 0f : IN_HULL * PodSequence.ease(t, PodSequence.PRESS - 2f, PodSequence.BACK);
		float reach = out * (1f - PodSequence.ease(t, lets(holder) + 0.5f, lets(holder) + 4.5f));
		Vector3f base = pod.transformPosition(new Vector3f(s * (1.2f + 2.7f * reach), upper ? 2.8f : 9.2f, Math.max(3.4f * reach, in - 1.6f * reach)));
		Vector3f grip = held.transformPosition(upper ? new Vector3f(s * 0.8f, 4.43f, 3.37f) : new Vector3f(0.04f, boots ? 9.03f : 5.03f, 3.23f));
		grip.lerp(pod.transformPosition(new Vector3f(s * 2.6f, upper ? 2.8f : 9.2f, in)), back);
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
