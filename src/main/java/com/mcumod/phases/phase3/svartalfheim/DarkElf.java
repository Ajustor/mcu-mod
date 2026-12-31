package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.phase3.entity.OutworldSoldier;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A soldier of Malekith behind a white mask: a long curved blade, or a rifle for some of them. */
public class DarkElf extends OutworldSoldier {

	private static final EntityDataAccessor<Boolean> RIFLE = SynchedEntityData.defineId(DarkElf.class, EntityDataSerializers.BOOLEAN);
	/** One in how many comes with a rifle, when nobody says. */
	private static final int RIFLES = 3;
	/** The light along their rifles. */
	private static final int EMBER = 0xFF7A52;
	private static final Rifle LONG_GUN = new Rifle(MalekithRules.BARREL, MalekithRules.AIM_SIGN, MalekithRules.AIM_REST, MalekithRules.AIM_RANGE, 1.0, MalekithRules.SHOT, EMBER);

	private final Lift lift = new Lift(this);
	/** One of those who came with him: gone with him. */
	private boolean enlisted, withdraws;

	public DarkElf(EntityType<? extends DarkElf> type, Level level) {
		super(type, level);
		xpReward = 6;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MalekithRules.ELF_HEALTH).add(Attributes.ARMOR, MalekithRules.ELF_ARMOUR).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.ATTACK_DAMAGE, MalekithRules.BLADE)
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
		ready();
	}

	public boolean hasRifle() {
		return entityData.get(RIFLE);
	}

	@Override
	protected Rifle rifle() {
		return hasRifle() ? LONG_GUN : null;
	}

	@Override
	protected float blow(boolean rifle) {
		return rifle ? MalekithRules.BUTT : MalekithRules.BLADE;
	}

	/** Those who came with him neither go down into the hall nor far from the field. */
	@Override
	protected boolean wants(LivingEntity one) {
		return !withdraws && (!enlisted || AetherWatch.isInField(one));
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

	// ------------------------------------------------------------------------------------------------ with him

	Lift lift() {
		return lift;
	}

	/** Comes down from the ship, for him. */
	void enlist() {
		enlisted = true;
		setHomeTo(Svartalfheim.FIELD, (int) MalekithRules.STANDS);
		lift.down();
	}

	/** Lowers its weapon and walks to where the ship takes it back. */
	void withdraw() {
		withdraws = true;
		setTarget(null);
		if (!lift.isOn() && tickCount % 10 == 0) getNavigation().moveTo(Svartalfheim.FIELD.getX() + 0.5, Svartalfheim.FIELD.getY(), Svartalfheim.FIELD.getZ() + 0.5, 1.2);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (isDeadOrDying()) {
			if (isNoAi()) setNoAi(false);
			return;
		}
		lift.tick();
		if (enlisted && tickCount % 20 == 1 && !AetherWatch.has(level, getUUID())) discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return (!lift.isOn() || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && level() instanceof ServerLevel level) AetherWatch.fell(level, getUUID());
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("rifle", hasRifle());
		output.putBoolean("enlisted", enlisted);
		lift.save(output);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		arm(input.getBooleanOr("rifle", false));
		enlisted = input.getBooleanOr("enlisted", false);
		lift.read(input);
	}
}
