package com.mcumod.core.suit;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The pod of the Mark VII never jumps: when what says where it is changes its mind, or somebody else says it from now on, it goes on from where
 * it was seen and as fast, and the difference melts away. In blocks, in any space that keeps still. No Minecraft types, unit-tested.
 */
public final class PodCatchUp {

	/** Ticks it takes at least, and at most when it was on its way elsewhere; a difference beyond that many blocks is no delay. */
	public static final int TICKS = 10, LONGEST = 18;
	public static final float LEAP = 32f;
	/** Blocks a tick that its speed may change by in one, for that alone. */
	private static final float GENTLE = 1f;
	/** Blocks, or radians, that nobody sees. */
	private static final float TINY = 0.02f;

	private final Vector3f off = new Vector3f(), speed = new Vector3f();
	private final Quaternionf turned = new Quaternionf();
	private float since, ticks;

	/** From one to the other. */
	public static float blocks(Matrix4f from, Matrix4f to) {
		return PodFlight.middle(from).distance(PodFlight.middle(to));
	}

	public static boolean differs(Matrix4f from, Matrix4f to) {
		return blocks(from, to) > TINY || angle(between(from, to)) > TINY;
	}

	private static Quaternionf between(Matrix4f seen, Matrix4f should) {
		return PodFlight.turned(seen).mul(PodFlight.turned(should).conjugate());
	}

	private static float angle(Quaternionf turn) {
		return 2f * (float) Math.atan2(Math.sqrt(turn.x * turn.x + turn.y * turn.y + turn.z * turn.z), Math.abs(turn.w));
	}

	/** Ticks for it not to turn on the spot: the more it is off, and the faster it went elsewhere, the longer. */
	public static float takes(float off, float faster) {
		return Math.clamp((2f * faster + (float) Math.sqrt(4f * faster * faster + 6f * GENTLE * off)) / GENTLE, TICKS, LONGEST);
	}

	/**
	 * @param seen      where it has been seen last
	 * @param should    where it is said to be at that very moment
	 * @param faster    how much faster it went than it is said to, in blocks a tick
	 * @param takes     ticks until it is there
	 */
	public void begins(Matrix4f seen, Matrix4f should, Vector3f faster, float takes) {
		PodFlight.middle(seen).sub(PodFlight.middle(should), off);
		speed.set(faster);
		turned.set(between(seen, should));
		since = 0f;
		ticks = takes;
	}

	public void stops() {
		ticks = 0f;
	}

	public void tick() {
		if (++since >= ticks) ticks = 0f;
	}

	public boolean isOver() {
		return ticks <= 0f;
	}

	/** What is left of them. */
	public float left() {
		return isOver() ? 0f : ticks - since;
	}

	/** Where it is seen. @param should where it is said to be @param free how far it may be anywhere else, 0 to 1 */
	public Matrix4f seen(Matrix4f should, float partial, float free) {
		if (isOver() || free <= 0f) return new Matrix4f(should);
		float t = since + partial;
		Vector3f at = PodFlight.middle(should).add(free * left(t, off.x, speed.x), free * left(t, off.y, speed.y), free * left(t, off.z, speed.z));
		return PodFlight.place(at, new Quaternionf().slerp(turned, free * left(t, 1f, 0f)).mul(PodFlight.turned(should)), should.getScale(new Vector3f()).x);
	}

	private float left(float t, float over, float faster) {
		return PodFlight.slip(t, over, faster, ticks);
	}
}
