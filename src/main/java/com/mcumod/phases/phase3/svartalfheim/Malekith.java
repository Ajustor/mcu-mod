package com.mcumod.phases.phase3.svartalfheim;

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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The lord of the Dark Elves. Once the Aether is in him it shows: in his veins, in his eyes, and around his arms. */
public class Malekith extends Outworlder {

	private static final EntityDataAccessor<Boolean> AETHER = SynchedEntityData.defineId(Malekith.class, EntityDataSerializers.BOOLEAN);

	public Malekith(EntityType<? extends Malekith> type, Level level) {
		super(type, level);
		xpReward = 80;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ARMOR, 12).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 10)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(AETHER, false);
	}

	/** Takes it in, or loses it. */
	public void setAether(boolean aether) {
		entityData.set(AETHER, aether);
	}

	public boolean hasAether() {
		return entityData.get(AETHER);
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Malekith || other instanceof DarkElf;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("aether", hasAether());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setAether(input.getBooleanOr("aether", false));
	}
}
