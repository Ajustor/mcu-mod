package com.mcumod.phases.hela.entity;

import com.mcumod.core.energy.EnergyShot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A blade out of Hela's hand, or the arrow of one of her dead: seen coming, stopped by a shield, gone once it has struck. */
public class FlyingBlade extends EnergyShot {

	public FlyingBlade(EntityType<? extends FlyingBlade> type, Level level) {
		super(type, level);
	}

	public static FlyingBlade cast(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 way, double speed, float damage) {
		return let(HelaEntities.THROWN_BLADE, level, owner, from, way, speed, damage);
	}

	static FlyingBlade shoot(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 way, double speed, float damage) {
		return let(HelaEntities.DEAD_ARROW, level, owner, from, way, speed, damage);
	}

	private static FlyingBlade let(EntityType<FlyingBlade> type, ServerLevel level, LivingEntity owner, Vec3 from, Vec3 way, double speed, float damage) {
		FlyingBlade one = new FlyingBlade(type, level);
		one.let(level, owner, from, from.add(way), speed, damage, 0, HelaBlade.GREEN);
		return one;
	}
}
