package com.mcumod.core.combo;

/**
 * Something a player did that a combo may be made of: who, how, with what, on whom, where, when.
 *
 * @param who   the player, by whatever tells them apart
 * @param what  the ability, or the name of what is no ability
 * @param whom  who it was done to, or null
 * @param world where {@code x y z} are
 * @param turn  the same for all that comes of one gesture: six missiles of one salvo are one blow
 */
public record Deed(Object who, Way way, String what, Object whom, String world, double x, double y, double z, long when, long turn) {

	public enum Way {
		/** An ability took effect: a held one, once its charge is over. */
		CAST,
		/** It touched somebody. */
		HIT,
		/** It came down there, next to {@code whom} if anybody. */
		LANDS,
		/** It goes on as long as they want: true at the very moment it is asked. */
		STANDS,
		/** They jumped at somebody. */
		JUMPS,
		/** It holds somebody. */
		BINDS,
		/** It was meant to hurt, and whoever it touched kept it instead. */
		FEEDS,
		/** They let go of whoever they were carrying. */
		CARRIES
	}

	boolean isNear(Deed other, double reach) {
		double dx = x - other.x, dy = y - other.y, dz = z - other.z;
		return world.equals(other.world) && dx * dx + dy * dy + dz * dz <= reach * reach;
	}
}
