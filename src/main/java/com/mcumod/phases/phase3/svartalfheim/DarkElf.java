package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.phase3.entity.Outworlder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A soldier of Malekith behind a white mask: a long curved blade, or a rifle for some of them. */
public class DarkElf extends Outworlder {

	private static final EntityDataAccessor<Boolean> RIFLE = SynchedEntityData.defineId(DarkElf.class, EntityDataSerializers.BOOLEAN);
	/** One in how many comes with a rifle, when nobody says. */
	private static final int RIFLES = 3;

	public DarkElf(EntityType<? extends DarkElf> type, Level level) {
		super(type, level);
		xpReward = 6;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.ATTACK_DAMAGE, 6)
				.add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RIFLE, false);
	}

	/** A rifle in hand rather than a blade. */
	public void arm(boolean rifle) {
		entityData.set(RIFLE, rifle);
	}

	public boolean hasRifle() {
		return entityData.get(RIFLE);
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
		arm(random.nextInt(RIFLES) == 0);
		return super.finalizeSpawn(level, difficulty, reason, group);
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Malekith || other instanceof DarkElf;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("rifle", hasRifle());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		arm(input.getBooleanOr("rifle", false));
	}
}
