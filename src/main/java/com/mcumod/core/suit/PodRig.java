package com.mcumod.core.suit;

import com.mcumod.core.suit.CaseRig.Limb;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the Mark VII pod is made of, and where each of it is at any moment of {@link PodSequence}. It is a container from beginning to end: a
 * hull, two doors and a cap, and in its hold the suit as it is worn, whole, at its full size, held by four arms of two bones. The arms bring
 * the suit out, open it, press it on the back of its owner and let go of each part once it has shut. In pixels, y down, the front towards
 * -z. "Of the pod" is the space of the torso of the suit in the hold, the middle of the pod at z = 0. No Minecraft types, unit-tested.
 */
public final class PodRig {

	/** How far arms and legs are held out for the suit to shut on them, radians; the open suit is made for that. */
	public static final float ARMS_OUT = 1.2f, LEGS_OUT = 0.3f;
	/** Half the width of the pod, how far in front of its middle its doors turn, the top of its hold; a bone of an arm. As in tools/gen_pod.py. */
	public static final float WIDE = 11f, HINGE = 1.5f, TOP = -9f, BONE = 14f;
	/** How far behind the body the pod keeps, and how much higher: its jets stay off the ground. */
	public static final float AWAY = 36f, LIFTED = 8f;
	/** Where the suit is once it is out, from the body; where it stands in the hold, from the middle of the pod. */
	private static final float OUT = 17f, HIGHER = 3f, STANDS = -3f;
	/** How far the pod goes as it leaves. */
	private static final float GONE = 520f;
	private static final float QUARTER = (float) Math.PI / 2;

	/** What moves in one go: a limb of the suit. Its plates open on their own hinges besides, see {@link PodSequence#open}. */
	public enum Group {
		TORSO(Limb.BODY, false), HELMET(Limb.HEAD, false),
		RIGHT_ARM(Limb.RIGHT_ARM, false), LEFT_ARM(Limb.LEFT_ARM, false), RIGHT_GLOVE(Limb.RIGHT_ARM, true), LEFT_GLOVE(Limb.LEFT_ARM, true),
		RIGHT_LEG(Limb.RIGHT_LEG, false), LEFT_LEG(Limb.LEFT_LEG, false), RIGHT_BOOT(Limb.RIGHT_LEG, true), LEFT_BOOT(Limb.LEFT_LEG, true);

		public final Limb limb;
		/** The end of a limb, which may be another piece of the suit. */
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

	/** Of the pod; its name is that of its boxes. */
	public enum Shell {
		HULL, RIGHT_DOOR, LEFT_DOOR, CAP
	}

	/** One of the mechanical arms, by what it holds. */
	public enum Holder {
		RIGHT_ARM(Group.RIGHT_ARM), LEFT_ARM(Group.LEFT_ARM), RIGHT_LEG(Group.RIGHT_LEG), LEFT_LEG(Group.LEFT_LEG);

		private final Group limb;

		Holder(Group limb) {
			this.limb = limb;
		}
	}

	/** Its bones, from their joint along y, then its shoulder, its elbow and its claw. */
	public record Arm(Matrix4f bone, Matrix4f fore, Matrix4f shoulder, Matrix4f elbow, Matrix4f claw) {
	}

	/**
	 * One arrival. @param pieces what there is of the suit in it @param up where the sky is, in the space of the torso of its owner
	 * @param turn how far the pod is still behind them as they turn, radians around that, see {@link PodHeading}
	 * @param late for a pod that is not yet where it should be, see {@link PodCatchUp}: from there, in the space of the torso; or null
	 */
	public record Load(Set<SuitPiece> pieces, Vector3f up, float turn, Matrix4f late) {

		public static final Load WHOLE = new Load(EnumSet.allOf(SuitPiece.class), new Vector3f(0f, -1f, 0f), 0f);

		public Load(Set<SuitPiece> pieces, Vector3f up, float turn) {
			this(pieces, up, turn, null);
		}

		/** What that arm has in its claw, or null: it stays in the hold then. Without a back to come up from, the helmet needs one of them. */
		public Group holds(Holder holder) {
			if (holder.limb.isArm()) {
				if (pieces.contains(SuitPiece.CHEST)) return holder.limb;
				return holder == Holder.RIGHT_ARM && pieces.contains(SuitPiece.HELMET) ? Group.HELMET : null;
			}
			return pieces.contains(SuitPiece.LEGS) || pieces.contains(SuitPiece.BOOTS) ? holder.limb : null;
		}
	}

	private PodRig() {
	}

	// ------------------------------------------------------------------------------------------------ the pod

	/** Nothing of what is inside is seen before the doors move, nor once they have shut. */
	public static boolean isOpen(float t) {
		return t > PodSequence.DOORS && t < PodSequence.LEAVES;
	}

	/** How far the pod may be somewhere else than right behind them: not at all once the suit touches them, and until it leaves. */
	public static float free(float t) {
		return 1f - PodSequence.ease(t, PodSequence.PRESS, PodSequence.BACK) * (1f - PodSequence.ease(t, PodSequence.LEAVES, PodSequence.LEAVES + 3f));
	}

	/** Around that body: it follows whoever turns a little late as it comes, and no more as it leaves. */
	private static Matrix4f around(float t, Matrix4f body, Load load) {
		Matrix4f at = new Matrix4f(body);
		if (load.late != null) at.mul(load.late);
		return at.rotate(load.turn * free(t), load.up);
	}

	/**
	 * Where the pod is, in the space of the torso: it dives nose first from far behind and above, turns along the back and keeps its place there.
	 * Then it goes: straight up from who stands; from who falls it is only left behind at first, and turns its nose to the sky.
	 */
	public static Matrix4f pod(float t, Load load) {
		float comes = CaseSequence.easeOut(t, 0f, PodSequence.THERE), turns = PodSequence.ease(t, PodSequence.MATCH - 4f, PodSequence.THERE), left = (1f - comes) * (1f - comes * 0.35f);
		Matrix4f at = new Matrix4f().translation(26f * left * (1f - left) * 2f, -70f * left - LIFTED * turns, AWAY + 210f * left);
		if (t > PodSequence.LEAVES) {
			float gone = (t - PodSequence.LEAVES) / (PodSequence.GONE - PodSequence.LEAVES), far = GONE * gone * gone;
			at.setTranslation(at.m30() + load.up.x * far, at.m31() + load.up.y * far, at.m32() + load.up.z * far);
			at.translate(0f, 8f, 0f).rotate(new Quaternionf().slerp(new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), load.up), PodSequence.ease(t, PodSequence.LEAVES + 2f, PodSequence.LEAVES + 11f))).translate(0f, -8f, 0f);
		}
		return at.translate(0f, 8f, 0f).rotateX(QUARTER * (1f - turns)).rotateY(-2.4f * left).translate(0f, -8f, 0f);
	}

	/** How far it is open. */
	private static float open(float t, float from) {
		return PodSequence.ease(t, from, from + 6f) * (1f - PodSequence.ease(t, PodSequence.SHUTS, PodSequence.SHUTS + 4f));
	}

	/** @param body where the torso of its owner is */
	public static Matrix4f place(Shell shell, float t, Matrix4f body, Load load) {
		Matrix4f pod = around(t, body, load).mul(pod(t, load));
		return switch (shell) {
			case HULL -> pod;
			// Folded back along the sides: they hide nothing.
			case RIGHT_DOOR -> pod.translate(-WIDE, 0f, -HINGE).rotateY(2.75f * open(t, PodSequence.DOORS));
			case LEFT_DOOR -> pod.translate(WIDE, 0f, -HINGE).rotateY(-2.75f * open(t, PodSequence.DOORS));
			case CAP -> {
				float up = open(t, PodSequence.DOORS - 0.5f);
				yield pod.translate(0f, TOP - 0.6f * up, 9f).rotateX(-1.25f * up).translate(0f, -TOP, -9f); // on the edge of the back
			}
		};
	}

	/**
	 * What holds the cap up, on each side: a tube from the hold and a rod from the cap, along their y, that slide in one another.
	 *
	 * @param s -1 for the right one
	 */
	public static Matrix4f[] strut(float s, float t, Matrix4f body, Load load) {
		Vector3f low = place(Shell.HULL, t, body, load).transformPosition(new Vector3f(s * 9.2f, TOP + 5f, 5.5f)), high = place(Shell.CAP, t, body, load).transformPosition(new Vector3f(s * 8.4f, TOP, 4.5f));
		Vector3f out = place(Shell.HULL, t, body, load).transformDirection(new Vector3f(0f, 0f, 1f)), way = high.sub(low, new Vector3f());
		return new Matrix4f[]{new Matrix4f().translationRotate(low, along(new Vector3f(way), out)), new Matrix4f().translationRotate(high, along(way.negate(), out))};
	}

	// ------------------------------------------------------------------------------------------------ the suit

	/** From the space of a limb to that of the torso, in the hold: as it is worn. */
	private static Matrix4f shut(Group group) {
		return new Matrix4f().translation(group.limb.x, group.limb.y, 0f);
	}

	/** Out of the pod: spread out, a little farther than where the body will have them. */
	private static Matrix4f open(Group group) {
		float s = group.side();
		if (group == Group.TORSO) return new Matrix4f();
		if (group == Group.HELMET) return new Matrix4f().translation(0f, -11f, 1.5f);
		if (group.isArm()) return new Matrix4f().translation(s * 8.5f, 1.2f, 0f).rotateZ(-s * ARMS_OUT);
		return new Matrix4f().translation(s * 5.2f, 13.4f, 0f).rotateZ(-s * LEGS_OUT);
	}

	/** Where the suit is, in the space of the torso of its owner: in the hold, out of it, against them. */
	private static Matrix4f suit(float t, Load load) {
		float press = CaseSequence.easeIn(t, PodSequence.PRESS, PodSequence.BACK);
		Matrix4f in = pod(t, load).translate(0f, 0f, STANDS);
		if (t <= PodSequence.OUT) return in;
		// Straight through the doors, then down to the height of the body.
		float out = PodSequence.ease(t, PodSequence.OUT, PodSequence.OUT + 7f), down = PodSequence.ease(t, PodSequence.OUT + 4f, PodSequence.OUT + 9f);
		return new Matrix4f().translation(0f, (-LIFTED + (LIFTED - HIGHER) * down) * (1f - press), (in.m32() + (OUT - in.m32()) * out) * (1f - press));
	}

	/** How far a group is on its limb rather than on what brings it. */
	private static float on(Group group, float t) {
		if (group == Group.TORSO) return t >= PodSequence.BACK ? 1f : 0f;
		return group == Group.HELMET ? PodSequence.ease(t, PodSequence.HELMET, PodSequence.MASK - 1f) : PodSequence.ease(t, PodSequence.PRESS + 1f, PodSequence.BACK);
	}

	/** Where a group is. @param limb where each limb of the body is */
	public static Matrix4f place(Group group, float t, Function<Limb, Matrix4f> limb, Load load) {
		float on = on(group, t);
		if (on >= 1f) return new Matrix4f(limb.apply(group.limb));
		float opens = PodSequence.ease(t, PodSequence.UNFOLD, PodSequence.UNFOLD + 5.5f);
		Matrix4f brought = around(t, limb.apply(Limb.BODY), load).mul(suit(t, load)).mul(blend(shut(group), open(group), opens));
		return on <= 0f ? brought : blend(brought, limb.apply(group.limb), on);
	}

	/** What holds the helmet up: two rails out of the back of the suit, that go down again with it. */
	public static boolean isRailSeen(float t, Load load) {
		return load.pieces.contains(SuitPiece.HELMET) && load.pieces.contains(SuitPiece.CHEST) && t > PodSequence.UNFOLD && t < PodSequence.MASK - 0.5f;
	}

	/** Its upper end is under the helmet, or in the torso for as long as the helmet is lower than that. */
	public static Matrix4f rail(float t, Function<Limb, Matrix4f> limb, Load load) {
		float raised = PodSequence.ease(t, PodSequence.UNFOLD, PodSequence.UNFOLD + 5.5f) * (1f - on(Group.HELMET, t));
		float in = 1f - PodSequence.ease(t, PodSequence.UNFOLD, PodSequence.UNFOLD + 1.5f) + PodSequence.ease(t, PodSequence.HELMET + 0.5f, PodSequence.MASK - 1f);
		return around(t, limb.apply(Limb.BODY), load).mul(suit(t, load)).translate(0f, Math.min(-11f * raised, 0.6f), 4.7f - 4.2f * in);
	}

	// ------------------------------------------------------------------------------------------------ the mechanical arms

	/** When an arm lets go: what it held has shut. */
	public static float lets(Holder holder, Load load) {
		Group held = load.holds(holder);
		if (held == null) return 0f;
		SuitPiece piece = held == Group.HELMET ? SuitPiece.HELMET : held.isArm() ? SuitPiece.CHEST : load.pieces.contains(SuitPiece.LEGS) ? SuitPiece.LEGS : SuitPiece.BOOTS;
		return piece == SuitPiece.HELMET ? PodSequence.MASK - 1f : PodSequence.inPlace(piece);
	}

	/** Two bones, out of the hold with what they bring; before and after, folded behind where the suit stands. */
	public static Arm arm(Holder holder, float t, Function<Limb, Matrix4f> limb, Load load) {
		Group held = load.holds(holder), usual = holder.limb;
		boolean upper = usual.isArm();
		float s = usual.side(), lets = lets(holder, load), back = held == null ? 1f : PodSequence.ease(t, lets, lets + LETS);
		float out = held == null ? 0f : PodSequence.ease(t, PodSequence.OUT, PodSequence.OUT + 6f) * (1f - PodSequence.ease(t, lets + 0.5f, lets + LETS));
		Matrix4f pod = around(t, limb.apply(Limb.BODY), load).mul(pod(t, load));
		Vector3f base = new Vector3f(s * (upper ? 6.4f : 2.5f), upper ? 6.8f : 17f, 5.5f - 13f * out);
		Matrix4f rest = new Matrix4f().translation(0f, 0f, STANDS).mul(shut(usual)), at = pod.mul(rest, new Matrix4f()), holds = held == null ? at : place(held, t, limb, load);
		Vector3f grip = holds.transformPosition(held == Group.HELMET ? new Vector3f(0f, -3.5f, 5.1f) : grip(upper)), stowed = at.transformPosition(grip(upper));
		grip.lerp(stowed, back);
		// Folded, the elbow is up along the back of the hold; it goes out to the side once it is through the doors.
		Vector3f middle = pod.invert(new Matrix4f()).transformPosition(new Vector3f(pod.transformPosition(new Vector3f(base))).lerp(grip, 0.5f));
		float free = PodSequence.ease(-middle.z, 0f, 13f);
		Vector3f elbow = new Vector3f(s * 0.95f * free, upper ? -1f + 0.55f * free : -1f + 0.8f * free, 0f);
		if (held == Group.HELMET) elbow.lerp(new Vector3f(-s * (0.9f - 0.7f * free), 0.5f - 1.5f * free, 0f), 1f - back); // that one reaches across: inside in the hold, from above out of it
		return bent(pod.transformPosition(base), grip, pod.transformDirection(elbow.normalize()), blend(holds, at, back).getNormalizedRotation(new Quaternionf()));
	}

	/** Ticks an arm takes to go back in the hold. */
	private static final float LETS = 6f;

	/** Where an arm holds a limb of the suit, from behind. */
	private static Vector3f grip(boolean upper) {
		return upper ? new Vector3f(0f, 4.43f, 3.37f) : new Vector3f(0.04f, 5.03f, 3.23f);
	}

	/**
	 * The arm that brings a sleeve before the eyes of its owner: it has it by its outer side, wherever that is.
	 *
	 * @param s     -1 for the right one
	 * @param from  where it comes from
	 * @param pole  where its elbow goes
	 * @param back  how far it has let go, 0 to 1
	 */
	public static Arm reach(float s, Vector3f from, Matrix4f sleeve, Vector3f pole, float back) {
		Vector3f grip = sleeve.transformPosition(new Vector3f(s * 3.6f, 9.2f, -1.2f)).lerp(from, 0.95f * back);
		return bent(from, grip, pole, new Matrix4f(sleeve).rotateY(s * (float) Math.PI / 2f).getNormalizedRotation(new Quaternionf()));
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

	/** Slid and turned, never bent. */
	private static Matrix4f blend(Matrix4f from, Matrix4f to, float part) {
		return new Matrix4f().translationRotate(from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), part),
				from.getNormalizedRotation(new Quaternionf()).slerp(to.getNormalizedRotation(new Quaternionf()), part));
	}
}
