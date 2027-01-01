package com.mcumod.phases.phase3.knowhere;

import com.mcumod.phases.phase3.entity.Barrel;
import com.mcumod.phases.phase3.entity.OutworldSoldier;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Somebody with a price on their head, or one of theirs. There for one hunter only: see {@link Bounties}. Never saved. */
public class Outlaw extends OutworldSoldier {

	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Outlaw.class, EntityDataSerializers.INT);
	private static final Barrel BARREL = new Barrel(11, 3, 1);
	private static final int HENCHMAN = 24;

	private UUID hunter;
	/** From 0; -1 for one of theirs. */
	private int tier = -1;

	public Outlaw(EntityType<? extends Outlaw> type, Level level) {
		super(type, level);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(KnowhereItems.QUAD_BLASTER));
		setDropChance(EquipmentSlot.MAINHAND, 0);
		xpReward = 5;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HENCHMAN).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 5)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
	}

	/** @param tier -1 for one of theirs */
	void hunted(UUID hunter, int tier, int look, Component name) {
		this.hunter = hunter;
		this.tier = tier;
		entityData.set(LOOK, look);
		if (tier >= 0) {
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(BountyRules.health(tier));
			setCustomName(name);
			setCustomNameVisible(true);
			xpReward = 15 * (tier + 1);
		}
		setHealth(getMaxHealth());
		ready();
	}

	public boolean isWanted() {
		return tier >= 0;
	}

	public FolkLook look() {
		return FolkLook.outlaw(entityData.get(LOOK));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LOOK, 0);
	}

	@Override
	protected Rifle rifle() {
		return new Rifle(BARREL, tier < 0 ? 28 : 24, tier < 0 ? 46 : 34 - 4 * tier, 20, 1.05, tier < 0 ? 4 : BountyRules.shot(tier), 0xFF9A3C);
	}

	@Override
	protected float blow(boolean rifle) {
		return tier < 0 ? 4 : 5 + tier;
	}

	/** Passers-by are none of their business, unless they join in. */
	@Override
	protected boolean wants(LivingEntity one) {
		return one.getUUID().equals(hunter) || one == getLastHurtByMob();
	}

	@Override
	protected boolean isKin(Entity other) {
		return other instanceof Outlaw outlaw && java.util.Objects.equals(hunter, outlaw.hunter);
	}

	@Override
	protected SoundEvent shot() {
		return SoundEvents.SHULKER_SHOOT;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level && tickCount % 20 == 1 && !isDeadOrDying() && !Bounties.has(hunter, this)) leave(level);
	}

	/** Gone, before anyone can tell where. */
	void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 24, 0.3, 0.6, 0.3, 0.02);
		discard();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isWanted() && isDeadOrDying()) Bounties.fell(hunter, this);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}
}
