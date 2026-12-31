package com.mcumod.phases.octopus;

import org.joml.Vector3f;

/**
 * What one arm is asked for at a moment. In pixels of a body from its neck, as models are: x to its left, y down, z backwards. No Minecraft
 * types.
 */
public final class ArmPose {

	/** Where the palm is, and which way the claw looks. */
	public final Vector3f tip = new Vector3f(), aim = new Vector3f(0, 0, -1);
	/** Which way it leaves its socket, and which way it bulges in between: neither has to be of length one. */
	public final Vector3f out = new Vector3f(0, 0, 1), bend = new Vector3f();
	/** How far it is rolled up against the back, 0 to 1: then it does not matter much where the palm should be. */
	public float coil;
	/** The claw: 0 shut, 1 wide. */
	public float open;
	/** The light of the palm: 0 out, 1 full; and 0 amber, 1 red. */
	public float glow, anger;
	/** The claw around itself, in radians. */
	public float roll;
	/** How much of the arm is drawn into the harness, claw and all, along its own curve: 0 none, 1 all of it. */
	public float in;
	/** Of the arm, in pixels: it only gets longer than at rest to reach something far. */
	public float length = ArmChain.LENGTH;

	public ArmPose set(ArmPose from) {
		tip.set(from.tip);
		aim.set(from.aim);
		out.set(from.out);
		bend.set(from.bend);
		coil = from.coil;
		open = from.open;
		glow = from.glow;
		anger = from.anger;
		roll = from.roll;
		length = from.length;
		in = from.in;
		return this;
	}

	/** That share of the way to the other one. */
	public ArmPose glide(ArmPose to, float share) {
		tip.lerp(to.tip, share);
		length += (to.length - length) * share;
		return turn(to, share);
	}

	/** The same but for the place of the palm, and how long it takes to be there. */
	public ArmPose turn(ArmPose to, float share) {
		aim(to.aim, share);
		out.lerp(to.out, share);
		bend.lerp(to.bend, share);
		coil += (to.coil - coil) * share;
		open += (to.open - open) * share;
		glow += (to.glow - glow) * share;
		anger += (to.anger - anger) * share;
		roll += (to.roll - roll) * share;
		return this;
	}

	/** Always of length one, even half way to the opposite. */
	void aim(Vector3f to, float share) {
		float x = aim.x + (to.x - aim.x) * share, y = aim.y + (to.y - aim.y) * share, z = aim.z + (to.z - aim.z) * share, far = (float) Math.sqrt(x * x + y * y + z * z);
		if (far > 0.05f) aim.set(x / far, y / far, z / far);
		else aim.set(-aim.z, aim.x, aim.y).normalize(); // any other way will do to turn around
	}
}
