package com.mcumod.core.suit;

import org.joml.Matrix4f;

/**
 * The launch ramp of the Mark VII pod: how the pod stands on it, and which model goes where at a moment of {@link PodLaunch}: whoever draws it,
 * the game or a preview, goes through this one list. In blocks from the middle of its foot, y up, its front towards -z. The models are those of
 * tools/gen_podstation.py. No Minecraft types.
 */
public final class PodRamp {

	/** Takes one model and where it goes. */
	public interface Painter {
		void draw(String model, Matrix4f at);
	}

	/** How many lamps say its charge, on either side. */
	public static final int LAMPS = 5;
	/** Of the pod: the lowest of it, and the middle of its two gold bands, in its own pixels. See tools/gen_pod.py. */
	private static final float LOWEST = 29.5f, UPPER_BAND = -4f, LOWER_BAND = 16f;
	/** How high the lowest of the pod is, off the grid. */
	private static final float OFF = 6f / 16f;
	/** Where an arm of a clamp turns, how long it is, how far it opens and how far its finger does, radians. As in tools/gen_podstation.py. */
	private static final float HINGE_X = 13.2f / 16f, HINGE_Z = 1.4f / 16f, ARM = 7.4f / 16f, ARM_OPENS = 0.1f, FINGER_OPENS = 1f;
	private static final float FIRST_LAMP = 21.9f / 16f, NEXT_LAMP = 2.6f / 16f;

	private PodRamp() {
	}

	/** Where the pod is, from its own pixels: at the size it has on its owner, its doors to the front. */
	public static Matrix4f pod() {
		return new Matrix4f().translation(0f, OFF + LOWEST * PlatformRig.PIXEL, 0f).scale(-PlatformRig.PIXEL, -PlatformRig.PIXEL, PlatformRig.PIXEL);
	}

	/** How high a pair of clamps is: on a gold band of the pod. */
	public static float grip(boolean upper) {
		return OFF + (LOWEST - (upper ? UPPER_BAND : LOWER_BAND)) * PlatformRig.PIXEL;
	}

	/** What never moves. Those are models of blocks, from a corner of the four: set back by a block, and the crown put on top. */
	public static void fixed(Painter to) {
		to.draw("base", new Matrix4f().translation(-1f, 0f, -1f));
		to.draw("frame", new Matrix4f().translation(-1f, 0f, -1f));
		to.draw("crown", new Matrix4f().translation(-1f, 2f, -1f));
	}

	/** Its clamps. @param t the moment, or {@link PodLaunch#LIFT} when there is no pod */
	public static void clamps(float t, Painter to) {
		for (int pair = 0; pair < 2; pair++) for (int side = -1; side <= 1; side += 2) {
			float open = PodLaunch.clamp(pair == 0, t);
			Matrix4f arm = new Matrix4f().translation(side * HINGE_X, grip(pair == 0), HINGE_Z);
			if (side < 0) arm.rotateZ((float) Math.PI); // the same one, the other way up
			to.draw("arm", arm.rotateY(-ARM_OPENS * open));
			to.draw("finger", new Matrix4f(arm).translate(0f, 0f, -ARM).rotateY(-FINGER_OPENS * open));
		}
	}

	/** How many lamps that charge lights, as on a charging station: at least one for a suit that has a battery. @param charge 0 to 1, less than 0 without one */
	public static int lamps(float charge) {
		return charge < 0f ? 0 : Math.max(1, (int) Math.ceil(charge * LAMPS - 0.001f));
	}

	/**
	 * Its lights, over what is dark in the other models.
	 *
	 * @param live   it has current: without, only what warns is lit
	 * @param charge of the suit in it, 0 to 1, less than 0 when it has no battery
	 * @param low    that is little
	 */
	public static void lights(float t, boolean live, float charge, boolean low, Painter to) {
		Matrix4f here = new Matrix4f().translation(-1f, 0f, -1f);
		if (live) {
			to.draw("veins", here);
			to.draw("veins_crown", new Matrix4f().translation(-1f, 2f, -1f));
		}
		if (PodLaunch.warns(t) && t % 6f < 3f) to.draw("beacon", new Matrix4f().translation(-1f, 2f, -1f));
		if (PodLaunch.smoke(t) > 0.1f) to.draw("blast", here);
		if (live) for (int lamp = 0; lamp < lamps(charge); lamp++) for (int side = -1; side <= 1; side += 2) {
			to.draw(low ? "lamp_low" : "lamp", new Matrix4f().translation(side * 14.2f / 16f, FIRST_LAMP + lamp * NEXT_LAMP, 0f));
		}
	}
}
