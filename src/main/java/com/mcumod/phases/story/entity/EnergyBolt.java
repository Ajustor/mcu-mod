package com.mcumod.phases.story.entity;

import com.mcumod.core.energy.EnergyShot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A bolt of the energy HYDRA draws from the Tesseract, or a shot of S.H.I.E.L.D. */
public class EnergyBolt extends EnergyShot {

	public static final int TESSERACT = 0x57B8FF, SHIELD = 0xFFD27A;

	public EnergyBolt(EntityType<? extends EnergyBolt> type, Level level) {
		super(type, level);
	}

	/** @param blast how far it hurts around where it lands, 0 for a plain shot */
	public static EnergyBolt fire(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage, float blast, int colour) {
		EnergyBolt bolt = new EnergyBolt(StoryEntities.ENERGY_BOLT, level);
		bolt.let(level, owner, from, at, speed, damage, blast, colour);
		return bolt;
	}
}
