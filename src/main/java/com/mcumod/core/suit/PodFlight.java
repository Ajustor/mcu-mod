package com.mcumod.core.suit;

import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the pod of the Mark VII is between its ramp and its owner, with the clock of {@link PodLaunch}: off the ramp until
 * {@link PodLaunch#CLEAR}, then across, and into the first frame of {@link PodSequence}, at the same place, turned the same way and as fast.
 * Too far for that, it is lost in the sky, and comes out of it over there as it does without a ramp. Its shell is shut all along. All of it in
 * the space of the ramp, in blocks, y up, its front towards -z, for the pod as {@link PodRig} has it, in pixels. No Minecraft types, unit-tested.
 */
public final class PodFlight {

	/** Blocks from above its ramp to where the arrival begins: beyond, nobody sees it do both. */
	public static final float NEAR = 72f;
	/** When it is out of sight, if it goes farther than that. */
	public static final int AWAY = PodLaunch.LIFT + 52;
	/** Its middle, that it turns around: see {@link PodRig#pod}. */
	private static final Vector3f MIDDLE = new Vector3f(0f, 8f, 0f);
	/** Blocks a tick on the way across, and the ticks that takes at least. */
	private static final float PACE = 1.8f;
	private static final int SHORTEST = 16;
	/** How far it leans towards where it goes, against how fast it climbs, when it is lost in the sky. */
	private static final float LEANS = 0.8f;
	/** What of a tick is short enough to tell a speed. */
	private static final float MOMENT = 1f / 16f;

	private PodFlight() {
	}

	/** Shut, as it comes to its owner. @param body the torso of its owner, from pixels to the space of the ramp */
	private static Matrix4f arrives(float t, Matrix4f body, Load load) {
		return PodRig.place(Shell.HULL, t, body, load);
	}

	private static Vector3f middle(Matrix4f pod) {
		return pod.transformPosition(new Vector3f(MIDDLE));
	}

	private static Quaternionf turned(Matrix4f pod) {
		return pod.getUnnormalizedRotation(new Quaternionf());
	}

	private static Matrix4f place(Vector3f middle, Quaternionf turned, float size) {
		return new Matrix4f().translationRotateScale(middle, turned, size).translate(-MIDDLE.x, -MIDDLE.y, -MIDDLE.z);
	}

	/** On its ramp, or straight above it. */
	public static Matrix4f above(float t) {
		return new Matrix4f().translation(0f, PodLaunch.rise(t), 0f).mul(PodRamp.pod());
	}

	/** The same pod as {@link PodRig} draws it, shut, at 0: around which torso it would be there. @param hull where the pod is */
	public static Matrix4f around(Matrix4f hull) {
		return new Matrix4f(hull).mul(PodRig.pod(0f, Load.WHOLE).invert());
	}

	/** Ticks from above its ramp to the first frame of the arrival, for whoever leaves now; 0 when that is too far to be seen. */
	public static int crossing(Matrix4f body, Load load) {
		float far = middle(arrives(0f, body, load)).distance(middle(above(PodLaunch.CLEAR)));
		return far > NEAR ? 0 : Math.max(SHORTEST, Math.round(far / PACE));
	}

	/**
	 * On its way to somebody close enough.
	 *
	 * @param crossing see {@link #crossing}, the same all along
	 * @param body     where the torso of its owner is now, from pixels to the space of the ramp
	 * @param load     how far it is behind them, the same until the arrival begins
	 * @param pace     ticks of the arrival in one tick
	 */
	public static Matrix4f to(float t, int crossing, Matrix4f body, Load load, float pace) {
		if (t <= PodLaunch.CLEAR) return above(t);
		float left = crossing - (t - PodLaunch.CLEAR), k = 1f - left / crossing;
		if (left <= 0f) return arrives(-left * pace, body, load);
		Matrix4f from = above(PodLaunch.CLEAR), there = arrives(0f, body, load), next = arrives(MOMENT, body, load);
		Vector3f a = middle(from), b = middle(there), out = new Vector3f(0f, PodLaunch.SPEED * crossing, 0f), in = middle(next).sub(b).mul(crossing * pace / MOMENT);
		// One curve, that begins as it leaves the one and ends as it enters the other.
		Vector3f at = a.mul((1f + 2f * k) * (1f - k) * (1f - k)).fma(k * k * (3f - 2f * k), b).fma(k * (1f - k) * (1f - k), out).fma(k * k * (k - 1f), in);
		return place(at, turn(k, turned(from), turned(there), turned(next), crossing * pace / MOMENT), from.getScale(new Vector3f()).x * (1f - k) + there.getScale(new Vector3f()).x * k);
	}

	/** Its nose tips from one way to the other, and it ends up turning around itself as it does over there. */
	private static Quaternionf turn(float k, Quaternionf from, Quaternionf there, Quaternionf next, float often) {
		Vector3f nose = from.transform(new Vector3f(0f, -1f, 0f)), then = there.transform(new Vector3f(0f, -1f, 0f)), axis = nose.cross(then, new Vector3f());
		float tips = (float) Math.atan2(axis.length(), nose.dot(then)), part = k * k * (3f - 2f * k);
		if (axis.length() < 1e-3f) from.transform(axis.set(1f, 0f, 0f));
		axis.normalize();
		Quaternionf tipped = new Quaternionf().rotationAxis(tips, axis).mul(from);
		float around = around(tipped, there), spins = around(there, next) * often;
		return new Quaternionf().rotationAxis(tips * part, axis).mul(from).rotateY(around * part + spins * k * k * (k - 1f));
	}

	/** How far one is turned from the other around its length, radians. */
	private static float around(Quaternionf from, Quaternionf to) {
		Quaternionf turn = from.conjugate(new Quaternionf()).mul(to);
		float angle = 2f * (float) Math.atan2(turn.y, turn.w);
		return angle > Math.PI ? angle - 2f * (float) Math.PI : angle < -Math.PI ? angle + 2f * (float) Math.PI : angle;
	}

	/** On its way to somebody too far to be seen from there: up, faster and faster, its nose where it goes. @param x, z where that is */
	public static Matrix4f away(float t, float x, float z) {
		if (t <= PodLaunch.CLEAR) return above(t);
		float since = t - PodLaunch.LIFT, over = t - PodLaunch.CLEAR, climb = PodLaunch.CLEAR - PodLaunch.LIFT, far = Math.max(1e-3f, (float) Math.sqrt(x * x + z * z));
		float drift = LEANS * PodLaunch.HIGH * over * over * over / (climb * climb * climb), tips = (float) Math.atan2(LEANS * over * over, since * since);
		Matrix4f from = above(t);
		return place(middle(from).add(x / far * drift, 0f, z / far * drift), new Quaternionf().rotationAxis(tips, z / far, 0f, -x / far).mul(turned(from)), from.getScale(new Vector3f()).x);
	}
}
