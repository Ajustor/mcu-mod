package com.mcumod.phases.stark.ward;

import net.minecraft.world.phys.Vec3;

/** The numbers of a suit that is given. */
final class GiftRules {

	/** Blocks between the two when it is offered, and when it is taken: they may have moved a little. */
	static final double REACH = 5, STAYS = 16;
	/** Ticks there are to answer. */
	static final int ANSWERS = 20 * 30;
	/** How straight one has to look at somebody: the cosine of the angle. */
	private static final double FACING = 0.94;

	private GiftRules() {
	}

	/** Whether somebody with those eyes looks at somebody there. */
	static boolean faces(Vec3 eyes, Vec3 look, Vec3 there) {
		Vec3 to = there.subtract(eyes);
		return to.length() <= REACH && to.normalize().dot(look.normalize()) >= FACING;
	}
}
