package com.mcumod.phases.story.entity;

import com.mcumod.phases.loki.TwinDaggers;
import com.mcumod.phases.story.item.StoryItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A dagger out of nowhere, and back there once it has struck. Those his doubles throw touch nobody. */
public class LokiDagger extends EnergyBolt implements ItemSupplier {

	private boolean real = true;

	public LokiDagger(EntityType<? extends LokiDagger> type, Level level) {
		super(type, level);
	}

	/** @param damage 0 for one that is not there */
	public static LokiDagger cast(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage) {
		LokiDagger dagger = new LokiDagger(StoryEntities.LOKI_DAGGER, level);
		dagger.real = damage > 0;
		dagger.let(level, owner, from, at, speed, damage, 0, Loki.GREEN);
		return dagger;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return real && super.canHitEntity(entity);
	}

	/** Wherever it ended. */
	@Override
	public void remove(RemovalReason reason) {
		if (real && reason == RemovalReason.DISCARDED && !isRemoved()) TwinDaggers.landed(this);
		super.remove(reason);
	}

	@Override
	public ItemStack getItem() {
		return new ItemStack(StoryItems.LOKI_DAGGER);
	}
}
