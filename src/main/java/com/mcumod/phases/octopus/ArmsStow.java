package com.mcumod.phases.octopus;

/**
 * Whether the arms are out or drawn into the harness, and how fast they go there. The server and everybody who looks count the same way, each on
 * their own: only what is wanted is sent. No Minecraft types, unit-tested.
 */
public enum ArmsStow {

	/** Out, at their ease; out, for they are needed now; and into the harness, where nothing of them shows nor does anything. */
	OUT(20), RUSH(6), IN(20);

	/** Shares of the way in: that during which the claws shut, that before the first arm slides, and from one pair of them to the next. */
	private static final float SHUTS = 0.25f, WAITS = 0.12f, APART = 0.09f;

	/** Ticks from one end to the other. */
	public final int ticks;

	ArmsStow(int ticks) {
		this.ticks = ticks;
	}

	public boolean isOut() {
		return this != IN;
	}

	/** Where they end up: 1 all out, 0 all in. */
	public float end() {
		return isOut() ? 1f : 0f;
	}

	/** One tick later. Turned back half way, they go on from there. */
	public float step(float out) {
		return isOut() ? Math.min(1f, out + 1f / ticks) : Math.max(0f, out - 1f / ticks);
	}

	/** How far the claws are shut. They are before their arm moves, and open once it is there. */
	static float shut(float out) {
		return ArmChain.smooth((1f - out) / SHUTS);
	}

	/** How much of that arm is in the harness: the shoulders first, the hips behind them. */
	static float drawn(int arm, float out) {
		float late = WAITS + (ArmChain.isUpper(arm) ? 0f : 2 * APART) + (ArmChain.side(arm) < 0 ? 0f : APART);
		return ArmChain.smooth((1f - out - late) / (1f - WAITS - 3 * APART));
	}
}
