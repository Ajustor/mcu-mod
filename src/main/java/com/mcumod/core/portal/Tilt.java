package com.mcumod.core.portal;

import net.minecraft.world.entity.player.Player;

/** Which way a portal opens. A pair is either two upright ends, or one on the ground and one overhead: down stays down. */
public enum Tilt {
	UPRIGHT(0f),
	/** Lies on the ground, entered from above. */
	FLOOR(-90f),
	/** Hangs overhead, entered from below. */
	CEILING(90f);

	/** Looking further down or up than this, one draws the circle at one's feet or overhead. */
	private static final float STEEP = 60f;

	/** Pitch of the direction one walks out to. */
	public final float pitch;

	Tilt(float pitch) {
		this.pitch = pitch;
	}

	/** The end that goes with this one. */
	public Tilt opposite() {
		return switch (this) {
			case UPRIGHT -> UPRIGHT;
			case FLOOR -> CEILING;
			case CEILING -> FLOOR;
		};
	}

	/** Also read by the client, to draw the gesture. */
	public static Tilt of(Player player) {
		return player.getXRot() >= STEEP ? FLOOR : player.getXRot() <= -STEEP ? CEILING : UPRIGHT;
	}
}
