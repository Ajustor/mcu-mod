package com.mcumod.core.suit;

import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import java.util.function.IntToDoubleFunction;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the pod of the Mark VII is between its ramp and its owner, with the clock of {@link PodLaunch}: off the ramp until
 * {@link PodLaunch#CLEAR}, then across, and into the first frame of {@link PodSequence}, at the same place, turned the same way and as fast.
 * Too far for that, it is lost in the sky, and comes out of it over there as it does without a ramp. It goes home, or out to take a suit back,
 * nose first ({@link #home}, {@link #fetch}), from or into the frame of the arrival that is played there. Its shell is shut all along. All of it in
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
	/** Ticks it takes at least to turn round on the way; how far it may go then: it is well above its owner when it has put the suit on. */
	private static final int TURNS = 26;
	private static final float WIDE = NEAR + 32f;
	/** Blocks a tick as it dives after somebody who falls, at most; the ticks that takes at least, and at most. */
	private static final float DIVE = 2.5f, STEEPEST = 5f;
	private static final int SHORT = 10, LONG = 40;
	/** Parts of the way until its nose is where it goes, and from which it rights itself. */
	private static final float AHEAD = 0.4f, RIGHTS = 0.55f;
	/** How high the hips are, in blocks. */
	private static final float HIPS = 0.9f;
	/** Somebody who falls lies along the ground: the sky is behind them. */
	private static final Load LYING = new Load(Load.WHOLE.pieces(), new Vector3f(0f, 0f, 1f), 0f);
	/** What of a tick is short enough to tell a speed. */
	private static final float MOMENT = 1f / 16f;

	private PodFlight() {
	}

	/** The torso of somebody on their feet at the origin, turned that way: from the pixels of their suit to the axes of the world, as the game draws them. */
	public static Matrix4f standing(float yaw) {
		return new Matrix4f().rotateY((float) Math.toRadians(180f - yaw)).scale(-PlatformRig.PIXEL, -PlatformRig.PIXEL, PlatformRig.PIXEL).translate(0f, -24f, 0f);
	}

	/** The same face down in a fall, around their hips. */
	public static Matrix4f falling(float yaw) {
		return new Matrix4f().rotateY((float) Math.toRadians(180f - yaw)).translate(0f, HIPS, 0f).rotateX((float) -Math.PI / 2).translate(0f, -HIPS, 0f).scale(-PlatformRig.PIXEL, -PlatformRig.PIXEL, PlatformRig.PIXEL).translate(0f, -24f, 0f);
	}

	/** Shut, as it comes to its owner. @param body the torso of its owner, from pixels to the space of the ramp */
	private static Matrix4f arrives(float t, Matrix4f body, Load load) {
		return PodRig.place(Shell.HULL, t, body, load);
	}

	static Vector3f middle(Matrix4f pod) {
		return pod.transformPosition(new Vector3f(MIDDLE));
	}

	static Quaternionf turned(Matrix4f pod) {
		return pod.getUnnormalizedRotation(new Quaternionf());
	}

	static Matrix4f place(Vector3f middle, Quaternionf turned, float size) {
		return new Matrix4f().translationRotateScale(middle, turned, size).translate(-MIDDLE.x, -MIDDLE.y, -MIDDLE.z);
	}

	/**
	 * Told to go home while it still climbs: how far above its way down it is, so that it slows and sinks instead of turning on the spot.
	 *
	 * @param since ticks since it was told
	 * @param over  how far above it was then
	 * @param speed how fast it left that way then, up, in a tick
	 * @param ticks it has to be back on it
	 */
	public static float slip(float since, float over, float speed, float ticks) {
		float s = Math.clamp(since / ticks, 0f, 1f), left = (1f - s) * (1f - s);
		return left * (over * (1f + 2f * s) + speed * ticks * s);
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
		return to(t, crossing, body, load, pace, new Winding());
	}

	/** @param winding of this flight, the same all along */
	public static Matrix4f to(float t, int crossing, Matrix4f body, Load load, float pace, Winding winding) {
		if (t <= PodLaunch.CLEAR) return above(t);
		float left = crossing - (t - PodLaunch.CLEAR), k = 1f - left / crossing;
		if (left <= 0f) return arrives(-left * pace, body, load);
		Matrix4f from = above(PodLaunch.CLEAR), there = arrives(0f, body, load), next = arrives(MOMENT, body, load);
		Vector3f a = middle(from), b = middle(there), out = new Vector3f(0f, PodLaunch.SPEED * crossing, 0f), in = middle(next).sub(b).mul(crossing * pace / MOMENT);
		// One curve, that begins as it leaves the one and ends as it enters the other.
		Vector3f at = a.mul((1f + 2f * k) * (1f - k) * (1f - k)).fma(k * k * (3f - 2f * k), b).fma(k * (1f - k) * (1f - k), out).fma(k * k * (k - 1f), in);
		return place(at, turn(k, turned(from), turned(there), turned(next), crossing * pace / MOMENT, winding), from.getScale(new Vector3f()).x * (1f - k) + there.getScale(new Vector3f()).x * k);
	}

	/** Its nose tips from one way to the other, and it ends up turning around itself as it does over there. */
	private static Quaternionf turn(float k, Quaternionf from, Quaternionf there, Quaternionf next, float often, Winding winding) {
		Vector3f nose = from.transform(new Vector3f(0f, -1f, 0f)), then = there.transform(new Vector3f(0f, -1f, 0f)), axis = nose.cross(then, new Vector3f());
		float tips = (float) Math.atan2(axis.length(), nose.dot(then)), part = k * k * (3f - 2f * k);
		if (axis.length() < 1e-3f) from.transform(axis.set(1f, 0f, 0f));
		axis.normalize();
		Quaternionf tipped = new Quaternionf().rotationAxis(tips, axis).mul(from);
		float around = winding.of(around(tipped, there)), spins = around(there, next) * often;
		return new Quaternionf().rotationAxis(tips * part, axis).mul(from).rotateY(around * part + spins * k * k * (k - 1f));
	}

	/**
	 * How far it has to turn around itself on its way, that goes on from what it was a moment ago: whoever it goes to turns as well, and half a
	 * turn to the left is not to become half a turn to the right.
	 */
	public static final class Winding {
		private float last = Float.NaN;

		private float of(float angle) {
			float turn = 2f * (float) Math.PI;
			if (!Float.isNaN(last)) angle += turn * Math.round((last - angle) / turn);
			return last = angle;
		}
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

	// ------------------------------------------------------------------------------------------------ home, and out to take a suit back

	/**
	 * Where it is as somebody has just let go of it, or is about to take it over.
	 *
	 * @param speed blocks a tick; spin: radians a tick, around its length
	 */
	public record Moving(Matrix4f pod, Vector3f speed, float spin) {

		/** One that was there a tick ago, and is here now. */
		public static Moving between(Matrix4f before, Matrix4f now) {
			return new Moving(now, middle(now).sub(middle(before)), around(turned(before), turned(now)));
		}

		/** It goes on like that. */
		public Moving after(float ticks) {
			return new Moving(place(middle(pod).fma(ticks, speed), turned(pod).rotateY(spin * ticks), pod.getScale(new Vector3f()).x), speed, spin);
		}
	}

	/** @param way 1 as the arrival is played to put a suit on, -1 backwards to take one off */
	private static Moving moving(float t, int way, Matrix4f body, Load load) {
		float h = t <= 0f ? MOMENT : -MOMENT;
		Matrix4f at = arrives(t, body, load), next = arrives(t + h, body, load);
		return new Moving(at, middle(next).sub(middle(at)).mul(way / h), around(turned(at), turned(next)) * way / h);
	}

	/** It has just taken their suit back: the arrival, backwards, is over. */
	public static Moving stored(Matrix4f body, Load load) {
		return moving(0f, -1, body, load);
	}

	/** It has put the suit on somebody and is high above them, with nothing in it. */
	public static Moving left(Matrix4f body, Load load) {
		return moving(PodSequence.GONE, 1, body, load);
	}

	/** It comes down on somebody to take their suit back. */
	public static Moving comes(Matrix4f body, Load load) {
		return moving(PodSequence.GONE, -1, body, load);
	}

	/** Around somebody, at that moment of what is played there. @param way 1 to put a suit on, -1 to take one off */
	public static Moving serves(float t, int way, Matrix4f body, Load load) {
		return moving(Math.clamp(t, 0f, PodSequence.GONE), way, body, load);
	}

	/** Ticks between there and above its ramp, either way; 0 when that is too far to be seen. */
	public static int crossing(Moving there) {
		return far(there) > WIDE ? 0 : back(there);
	}

	/** The same for one that is in full view on its way: it turns round there, however far that is. */
	public static int back(Moving there) {
		return Math.max(TURNS, Math.round(far(there) / PACE));
	}

	private static float far(Moving there) {
		return middle(there.pod).distance(middle(above(PodLaunch.CLEAR)));
	}

	// ------------------------------------------------------------------------------------------------ after somebody who falls

	/**
	 * Ticks for a pod that is on its way there to catch up with somebody who has begun to fall; 0 when there is no time for it.
	 *
	 * @param body   where their torso is now, face down, from pixels to the space of the ramp
	 * @param fallen how many blocks they fall in so many ticks
	 * @param time   ticks there are for it
	 */
	public static int dive(Moving from, Matrix4f body, IntToDoubleFunction fallen, int time) {
		int ticks = SHORT;
		for (int i = 0; i < 4; i++) ticks = Math.clamp(Math.round(under(from, body, fallen, ticks) / DIVE), SHORT, LONG);
		ticks = Math.min(ticks, time);
		return ticks < SHORT || under(from, body, fallen, ticks) / ticks > STEEPEST ? 0 : ticks;
	}

	private static float under(Moving from, Matrix4f body, IntToDoubleFunction fallen, int ticks) {
		return middle(from.pod).distance(middle(arrives(0f, body, LYING)).sub(0f, (float) fallen.applyAsDouble(ticks), 0f));
	}

	/**
	 * It leaves its path from where it is, nose first, and catches up with them: into the first frame of the arrival, above their back.
	 *
	 * @param crossing see {@link #dive}
	 * @param body     where their torso is now, face down
	 * @param turn     see {@link Load#turn}
	 */
	public static Matrix4f dives(float t, int crossing, Moving from, Matrix4f body, float turn, Winding winding) {
		Load load = new Load(LYING.pieces(), LYING.up(), turn);
		return t >= crossing ? arrives(t - crossing, body, load) : across(t / crossing, crossing, from, moving(0f, 1, body, load), winding);
	}

	private static Moving clear(int way) {
		return new Moving(above(PodLaunch.CLEAR), new Vector3f(0f, way * PodLaunch.SPEED, 0f), 0f);
	}

	/** Home from there. @param t runs back to 0, from {@link PodLaunch#CLEAR} and that crossing */
	public static Matrix4f home(float t, int crossing, Moving from) {
		return t <= PodLaunch.CLEAR ? above(t) : across(1f - Math.min(1f, (t - PodLaunch.CLEAR) / crossing), crossing, from, clear(-1), new Winding());
	}

	/** Out to somebody whose suit it takes back. @param to where it has to be then, wherever they go meanwhile */
	public static Matrix4f fetch(float t, int crossing, Moving to) {
		return fetch(t, crossing, to, new Winding());
	}

	/** @param winding of this flight, the same all along */
	public static Matrix4f fetch(float t, int crossing, Moving to, Winding winding) {
		float over = t - PodLaunch.CLEAR - crossing;
		if (over > 0f) return to.after(over).pod(); // until what takes over is there
		return t <= PodLaunch.CLEAR ? above(t) : across((t - PodLaunch.CLEAR) / crossing, crossing, clear(1), to, winding);
	}

	/** One curve from the one into the other; its nose turns to where it goes, then to where it has to be. */
	private static Matrix4f across(float k, int ticks, Moving from, Moving to, Winding winding) {
		Vector3f a = middle(from.pod), b = middle(to.pod), goes = b.sub(a, new Vector3f());
		if (goes.length() < 1e-3f) goes = nose(turned(from.pod)); // there already
		goes.normalize();
		Vector3f at = a.mul((1f + 2f * k) * (1f - k) * (1f - k)).fma(k * k * (3f - 2f * k), b).fma(k * (1f - k) * (1f - k) * ticks, from.speed).fma(k * k * (k - 1f) * ticks, to.speed);
		Quaternionf first = turned(from.pod), last = turned(to.pod);
		Quaternionf ahead = tips(nose(first), goes, 1f, first).mul(first), there = tips(nose(last), goes, 1f, last).mul(last);
		float all = winding.of(around(ahead, there)), around = all * CaseSequence.ease(k, 0f, 1f) + ticks * k * (1f - k) * ((1f - k) * from.spin - k * to.spin);
		// Between the two it is the same said either way: its nose is where it goes.
		Quaternionf turned = k < RIGHTS ? tips(nose(first), goes, CaseSequence.ease(k, 0f, AHEAD), first).mul(first).rotateY(around)
				: tips(nose(last), goes, 1f - CaseSequence.ease(k, RIGHTS, 1f), last).mul(last).rotateY(around - all);
		return place(at, turned, from.pod.getScale(new Vector3f()).x * (1f - k) + to.pod.getScale(new Vector3f()).x * k);
	}

	private static Vector3f nose(Quaternionf turned) {
		return turned.transform(new Vector3f(0f, -1f, 0f));
	}

	/** Part of the way from one to the other; straight over its back when that is all the way round. */
	private static Quaternionf tips(Vector3f from, Vector3f to, float part, Quaternionf turned) {
		Vector3f axis = from.cross(to, new Vector3f());
		float angle = (float) Math.atan2(axis.length(), from.dot(to));
		if (axis.length() < 1e-3f) turned.transform(axis.set(1f, 0f, 0f));
		return new Quaternionf().rotationAxis(angle * part, axis.normalize());
	}
}
