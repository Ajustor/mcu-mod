package com.mcumod.core.suit;

/**
 * How the Mark VII pod follows whoever turns while it comes: it is far behind them then, and a glance over the shoulder would throw it from
 * one side of the sky to the other. It turns with them, but late; the closer it is, the less so. {@link PodRig} leaves out what is left of
 * it as the open suit goes for the back: from the moment it touches them, it is exactly where they are. As it leaves it goes its own way. No Minecraft types, unit-tested.
 */
public final class PodHeading {

	/** Share of what is left that it makes up for in a tick, as it comes and once it is along the back. */
	private static final float FAR = 0.12f, NEAR = 0.5f;

	private float yaw, before;

	/** @param yaw of the body when it began, degrees */
	public PodHeading(float yaw) {
		this.yaw = before = yaw;
	}

	/** One tick. @param t of {@link PodSequence} */
	public void tick(float body, float t) {
		before = yaw;
		if (t > PodSequence.LEAVES) return;
		if (t > PodSequence.BACK) yaw = body;
		yaw += wrap(body - yaw) * (FAR + (NEAR - FAR) * PodSequence.ease(t, PodSequence.MATCH, PodSequence.THERE));
	}

	/** How far it is still behind, degrees. @param body the yaw of the body at that instant */
	public float behind(float body, float partial) {
		return wrap(before + (yaw - before) * partial - body);
	}

	private static float wrap(float degrees) {
		float turned = degrees % 360f;
		return turned >= 180f ? turned - 360f : turned < -180f ? turned + 360f : turned;
	}
}
