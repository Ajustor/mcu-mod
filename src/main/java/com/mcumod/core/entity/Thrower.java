package com.mcumod.core.entity;

import net.minecraft.world.entity.Entity;

/** Somebody who is no player and throws a {@link ReturningWeapon}: nothing of it is ever left for others to pick up. */
public interface Thrower {

	/** It is back in their hand. */
	void caught();

	/** Whether it may strike that one. */
	boolean mayStrike(Entity target);
}
