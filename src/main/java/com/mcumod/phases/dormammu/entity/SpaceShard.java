package com.mcumod.phases.dormammu.entity;

import com.mcumod.core.energy.EnergyShot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A splinter of space, thrown by an adept: stopped by whatever stops a shot. */
public class SpaceShard extends EnergyShot {

	public static final int COLOUR = 0xC9B4FF;

	public SpaceShard(EntityType<? extends SpaceShard> type, Level level) {
		super(type, level);
	}

	static void hurl(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage) {
		new SpaceShard(DormammuEntities.SHARD, level).let(level, owner, from, at, speed, damage, 0, COLOUR);
	}
}
