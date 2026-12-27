package com.mcumod.phases.outriders.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.entity.Wakandan;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Who they are, and whom they fight: players and the guards of the city. They leave those who live there alone, and their animals. */
public final class Horde {

	private Horde() {
	}

	public static boolean isOne(Entity entity) {
		return entity instanceof Outrider || entity instanceof CullObsidian || entity instanceof Proxima;
	}

	/** Of those nobody of them may hurt, even by accident. */
	static boolean spares(Entity entity) {
		return isOne(entity) || entity instanceof AbstractVillager || entity instanceof Wakandan one && !one.isGuard();
	}

	public static boolean isFoe(LivingEntity by, LivingEntity one) {
		if (!one.isAlive() || !Combat.canHit(by, one)) return false;
		return one instanceof Player player ? Stories.takesPart(player) : one instanceof Wakandan guard && guard.isGuard();
	}

	static List<LivingEntity> foes(LivingEntity by, AABB box) {
		return by.level().getEntitiesOfClass(LivingEntity.class, box, e -> isFoe(by, e));
	}

	/** What an Outrider feels of a blow of that kind. */
	static float felt(DamageSource source, float amount) {
		return source.getEntity() instanceof Wakandan ? amount * OutriderNumbers.GUARDS : amount;
	}

	static boolean hurt(ServerLevel level, LivingEntity by, LivingEntity one, float damage) {
		return one.hurtServer(level, by.damageSources().mobAttack(by), damage);
	}
}
