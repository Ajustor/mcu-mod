package com.mcumod.phases.combo;

import com.mcumod.phases.phase1.ability.ShieldGuard;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The shield of Captain America, held up. */
public final class Shields {

	/** It covers sixty degrees on each side, as far as blows go. */
	private static final double COVERS = Math.cos(Math.toRadians(60));

	private Shields() {
	}

	/** Its middle. The same on both sides. */
	public static Vec3 front(Player bearer) {
		return front(bearer, bearer.position());
	}

	/** @param at where they are drawn */
	public static Vec3 front(Player bearer, Vec3 at) {
		return at.add(0, bearer.getEyeHeight() - 0.4 * bearer.getScale(), 0).add(bearer.getLookAngle().scale(0.7 * bearer.getScale()));
	}

	/** It is up, and turned to what comes from there. */
	static boolean faces(Player bearer, Vec3 from) {
		if (!ShieldGuard.isUp(bearer)) return false;
		Vec3 way = from.subtract(bearer.position()).horizontal(), look = bearer.getLookAngle().horizontal();
		return way.lengthSqr() < 1.0e-4 || look.lengthSqr() < 1.0e-4 || way.normalize().dot(look.normalize()) >= COVERS;
	}
}
