package com.mcumod.core.assist;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What can be told of whoever a player looks at. On the server: the game of a player does not know all of it.
 *
 * @param armor  points of armour, as on the bar of the game
 * @param danger hostile by nature, or after this very player
 */
public record Scan(LivingEntity seen, float health, float maxHealth, int armor, boolean danger, double distance) {

	public static final double RANGE = 64;

	/** The nearest one in sight, friend or not; null if none. Who hides from the eyes is not there. */
	public static Scan of(Player player) {
		return past(player, e -> false);
	}

	/** The same, looking through some. */
	public static Scan past(Player player, Predicate<LivingEntity> through) {
		Vec3 eye = player.getEyePosition(), end = Combat.lookEnd(player, RANGE);
		LivingEntity seen = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity one : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
				e -> e != player && !through.test(e) && e.isAlive() && !e.isSpectator() && !e.isInvisibleTo(player) && !e.getAttachedOrElse(McuAttachments.STEALTH, false))) {
			AABB box = one.getBoundingBox().inflate(0.3);
			double away = one.distanceToSqr(player);
			if (away >= nearest || !box.contains(eye) && box.clip(eye, end).isEmpty()) continue;
			nearest = away;
			seen = one;
		}
		if (seen == null) return null;
		boolean danger = seen instanceof Enemy || seen instanceof Mob mob && mob.getTarget() == player;
		return new Scan(seen, seen.getHealth(), seen.getMaxHealth(), seen.getArmorValue(), danger, Math.sqrt(nearest));
	}
}
