package com.mcumod.phases.octopus;

/** What the arms have to know of whoever wears them, on one tick. No Minecraft types. */
public final class ArmBody {

	/** In the world, and of its body in degrees. */
	public double x, y, z;
	public float yaw, scale = 1f;
	public boolean ground = true, crouches;
	/** Those who fly or swim lie on the air or in the water: how far from upright, in radians. */
	public float lies;
	/** How far they have walked, as the game counts it for their legs. */
	public float stride;
	/** How much room there is over them and behind them: 1 enough, 0 none. */
	public float room = 1f;
	/** Without energy they hang; it does not leave them at once, nor come back at once. */
	public boolean powered = true;
	float energy = 1f;
	/** In the harness or not, and how much of them is out: 1 all of it. */
	public ArmsStow stow = ArmsStow.OUT;
	float out = 1f;
	/** How long its arms may get, in pixels: see {@link GripPlanner#length}. */
	public float length = ArmChain.LENGTH;
	/** Deeper than any arm goes. */
	public static final float NO_FLOOR = 4000f;
	/** Behind the neck, see {@link ArmChain#socket}. */
	public float depth = ArmChain.SOCKET_BARE;

	void tick(boolean fresh) {
		energy = fresh ? powered ? 1f : 0f : powered ? Math.min(1f, energy + 0.05f) : Math.max(0f, energy - 0.1f);
		out = fresh ? stow.end() : stow.step(out);
	}

	/** How far down the ground is, in pixels from the neck. */
	float floor() {
		return ground ? BodyFrame.NECK - (crouches ? BodyFrame.CROUCH + BodyFrame.STOOP : 0f) : NO_FLOOR;
	}
}
