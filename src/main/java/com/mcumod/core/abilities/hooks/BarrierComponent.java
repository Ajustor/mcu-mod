package com.mcumod.core.abilities.hooks;

import net.minecraft.world.phys.Vec3;

/**
 * A barrier that absorbs incoming hits. v1: directional shield guard. v2: spherical runic mandalas reuse
 * the same contract with {@link Shape#SPHERE}.
 *
 * @param shape            directional (cone in front of the holder) or sphere (all around)
 * @param halfAngleDegrees half-aperture of the protected cone (ignored for spheres)
 * @param damageReduction  fraction of damage absorbed, 0..1
 * @param costPerHit       resource consumed per absorbed hit (STAMINA for the shield, MANA for mandalas)
 */
public record BarrierComponent(Shape shape, double halfAngleDegrees, float damageReduction, float costPerHit) {

	public enum Shape { DIRECTIONAL, SPHERE }

	/**
	 * @param facing       holder look direction (normalized)
	 * @param toAttacker   direction from holder to the damage source
	 * @return true if this barrier covers a hit coming from {@code toAttacker}
	 */
	public boolean covers(Vec3 facing, Vec3 toAttacker) {
		if (shape == Shape.SPHERE) return true;
		Vec3 a = facing.normalize();
		Vec3 b = toAttacker.normalize();
		double cos = a.dot(b);
		return cos >= Math.cos(Math.toRadians(halfAngleDegrees));
	}

	public float reduce(float damage) {
		return damage * (1f - damageReduction);
	}
}
