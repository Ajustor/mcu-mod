package com.mcumod.phases.phase3.morag;

import com.mcumod.phases.phase3.entity.Outworlder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** The hunter who came to Morag for the orb: a heavy rifle, and two blades at his hips for those who come close. */
public class Korath extends Outworlder {

	/** Only what one sees: not saved. */
	private static final EntityDataAccessor<Boolean> BLADES = SynchedEntityData.defineId(Korath.class, EntityDataSerializers.BOOLEAN);

	public Korath(EntityType<? extends Korath> type, Level level) {
		super(type, level);
		xpReward = 60;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 8)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BLADES, false);
	}

	/** A blade in each hand and the rifle on his back, or the rifle in both and the blades at his hips. He strikes with the blades only. */
	public void draw(boolean blades) {
		entityData.set(BLADES, blades);
	}

	public boolean hasBlades() {
		return entityData.get(BLADES) || action() == STRIKE;
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Korath || other instanceof Sakaaran;
	}
}
