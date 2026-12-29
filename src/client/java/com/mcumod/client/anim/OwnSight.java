package com.mcumod.client.anim;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where one's own weapons are before one's own eyes. The hands are drawn through a lens of their own, always the same, and the world through
 * the one of the options: a point held in front of the eyes is not at the same place of the screen in both. Everything here is measured in
 * front of the camera, in blocks: x to the right, y up, z backwards.
 */
public final class OwnSight {

	/** How far ahead of the shoulders what floats or fires beside the head is brought: where it really is, nobody can see it. */
	public static final float STAGE = 1f;
	/** How far above the neck the eyes are, in pixels of the model. */
	public static final float EYES = 3.65f;
	/** Half the field of view of the hands, see {@code Camera.BASE_HUD_FOV}. */
	private static final double HANDS = Math.toRadians(35);
	/** Share of the way from a weapon to the middle of the screen that its light, or half of its beam, may cover. */
	private static final float GLOW = 0.6f, BEAM = 0.45f;
	/** The halo of a beam next to its width, see {@code BeamRenderer}. */
	private static final float HALO = 2.6f;

	/** A place something may leave from. */
	public enum Mount {
		/** Those two follow the arm itself. */
		RIGHT_HAND(1, 0, 0, 0), LEFT_HAND(-1, 0, 0, 0),
		RIGHT_SHOULDER(1, 0.85f, -0.1f, -STAGE), LEFT_SHOULDER(-1, -0.85f, -0.1f, -STAGE),
		/** The mouths of the four cannons the nanites make: the upper two, then the lower two. */
		SENTRY_1(1, 11, -5.5f), SENTRY_2(-1, -11, -5.5f), SENTRY_3(1, 13.5f, 3), SENTRY_4(-1, -13.5f, 3),
		/** What gathers between the palms; and the chest, under the edge of the screen. */
		BETWEEN(0, 0, -0.5f, -1.1f), CHEST(0, 0, -0.95f, -0.9f);

		public final int side;
		private final float x, y, z;

		Mount(int side, float x, float y, float z) {
			this.side = side;
			this.x = x;
			this.y = y;
			this.z = z;
		}

		/** @param across pixels to the right, @param down pixels under the neck, as in the model of these cannons */
		Mount(int side, float across, float down) {
			this(side, across / 16f, -(down + EYES) / 16f, -4.8f / 16f - STAGE);
		}

		public boolean isHand() {
			return this == RIGHT_HAND || this == LEFT_HAND;
		}

		public static Mount hand(int side) {
			return side < 0 ? LEFT_HAND : RIGHT_HAND;
		}

		public static Mount shoulder(int side) {
			return side < 0 ? LEFT_SHOULDER : RIGHT_SHOULDER;
		}

		public static Mount sentry(int i) {
			return values()[SENTRY_1.ordinal() + i % 4];
		}

		/** Where it is, for those that are not at the end of an arm. */
		public Vector3f place() {
			return new Vector3f(x, y, z);
		}
	}

	/** The arms that fire: {@code ONE} is the right one, or the left one for whoever only wears that gauntlet, as others see it. */
	enum Arms {
		NONE, ONE, RIGHT, LEFT, BOTH;

		boolean has(int side, boolean leftHanded) {
			return switch (this) {
				case NONE -> false;
				case ONE -> side < 0 == leftHanded;
				case RIGHT -> side > 0;
				case LEFT -> side < 0;
				case BOTH -> true;
			};
		}
	}

	private OwnSight() {
	}

	// ------------------------------------------------------------------------------------------------ the two lenses

	/** What the sides of something in the hands have to be multiplied by, for the world to show it at the same place. Both in degrees. */
	public static float lens(float world, float hands) {
		return (float) (Math.tan(Math.toRadians(world / 2)) / Math.tan(Math.toRadians(hands / 2)));
	}

	/**
	 * From the hands to the world.
	 *
	 * @param view what turns the world in front of the camera
	 * @param bob  how both of them are shaken by the steps
	 * @param at   in front of the camera, shaken
	 * @return from the camera, along the axes of the world
	 */
	public static Vector3f world(Matrix4fc view, Matrix4fc bob, Vector3fc at, float lens) {
		Vector3f there = new Vector3f(at.x() * lens, at.y() * lens, at.z());
		new Matrix4f(bob).invert().transformPosition(there);
		return new Matrix4f(view).invert().transformDirection(there);
	}

	/** How much nearer it has to be taken, on the same line, not to start inside of a wall one stands against: 1 when it is near enough. */
	public static float nearer(Vector3fc at, float reach) {
		float far = at.length();
		return far <= reach ? 1f : reach / far;
	}

	/** Where the hands' lens shows it: 0 0 in the middle, 1 up at the top edge; as many sideways, whatever the window. */
	public static Vector2f screen(Vector3fc at) {
		double far = -at.z() * Math.tan(HANDS);
		return new Vector2f((float) (at.x() / far), (float) (at.y() / far));
	}

	// ------------------------------------------------------------------------------------------------ never over the crosshair

	/** Half the side of a light at that place, small enough to stay away from the middle. */
	public static float glow(float size, Vector3fc at) {
		return Math.min(size, GLOW * aside(at));
	}

	/** The same for the width of the beginning of a beam, its halo included. */
	public static float beam(float width, Vector3fc at) {
		return Math.min(width, BEAM * aside(at) * 2 / HALO);
	}

	private static float aside(Vector3fc at) {
		return (float) Math.hypot(at.x(), at.y());
	}

	/** How near the middle of the screen something straight comes, as {@link #screen} measures it. What is not in front of the eyes does not count. */
	public static float clearance(Vector3fc from, Vector3fc to) {
		float nearest = Float.MAX_VALUE;
		for (int i = 0; i <= 64; i++) {
			Vector3f at = new Vector3f(from).lerp(to, i / 64f);
			if (at.z < -0.05f) nearest = Math.min(nearest, screen(at).length());
		}
		return nearest;
	}

	// ------------------------------------------------------------------------------------------------ the arm

	/** The arm as the game holds it up when nothing is in it. @param side 1 the right one, -1 the left one @param lowered 0 held up @param kick see {@link #KICK} */
	public static Matrix4f arm(int side, float lowered, float kick) {
		return new Matrix4f().translate(side * 0.64f, -0.6f - 0.6f * lowered, -0.72f).rotateY(rad(side * 45))
				.translate(-side, 3.6f, 3.5f).rotateZ(rad(side * 120)).rotateX(rad(200)).rotateY(rad(side * -135)).translate(side * 5.6f, 0, 0)
				.translate(0, -KICK * kick, 0)
				.translate(side * -5 / 16f, 2 / 16f, 0).rotateZ(side * 0.1f);
	}

	/** How far a shot throws it back along itself. */
	public static final float KICK = 0.22f;

	/** On the arm: that far from the shoulder, in pixels. The palm is at 10. */
	public static Vector3f along(int side, float reach) {
		return new Vector3f(-side / 16f, reach / 16f, 0);
	}

	private static float rad(float degrees) {
		return (float) Math.toRadians(degrees);
	}

	// ------------------------------------------------------------------------------------------------ in time

	/** Up in two ticks, down in four. */
	public static float raise(float now, boolean wanted) {
		return wanted ? Math.min(1f, now + 0.5f) : Math.max(0f, now - 0.25f);
	}

	/** 1 right after a shot, then back to 0. */
	public static float kick(float age) {
		return age < 0 || age > 7 ? 0f : (1 - age / 7) * (1 - age / 7);
	}

	/** The other way: a blow goes forward and comes back. */
	public static float blow(float age) {
		return age <= 0 || age >= 5 ? 0f : -(float) Math.sin(Math.PI * age / 5);
	}

	/** What is left, on that tick of its flight, of the way between where a shot is and the weapon one saw it leave. */
	public static float strays(float age) {
		float left = Math.clamp(1 - age / 8, 0f, 1f);
		return left * left;
	}
}
