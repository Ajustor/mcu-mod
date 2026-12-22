package com.mcumod.core.abilities.hooks;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/**
 * A temporary zone or anchor in the world: containment fields (v1/v2), reality zones and the Mirror Dimension
 * anchor (v2+). Pure data; the owning system decides what happens inside.
 *
 * @param id           stable id (save + network)
 * @param owner        caster UUID
 * @param dimension    dimension id string, e.g. {@code minecraft:overworld}
 * @param center       zone centre
 * @param radius       sphere radius in blocks
 * @param expiresAt    absolute game time when the zone must be cleaned up
 */
public record ProjectionZone(UUID id, UUID owner, String dimension, Vec3 center, double radius, long expiresAt) {

	public boolean contains(String dim, Vec3 pos) {
		return dimension.equals(dim) && center.distanceToSqr(pos) <= radius * radius;
	}

	public boolean isExpired(long now) {
		return now >= expiresAt;
	}
}
