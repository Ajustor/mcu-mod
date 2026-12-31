package com.mcumod.phases.wakanda.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.DomeGuard;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.outriders.TChallasCall;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.ShootGoal;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.wakanda.Grudges;
import com.mcumod.phases.wakanda.Ritual;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.WakandaPlan.Who;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.WakandaItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Those of Wakanda. The guards fight monsters, and whoever {@link Grudges} names, in the city and out of its dome, as far as {@link Sortie}
 * lets them, then walk back to their post; the king, his sister and the master of the circle cannot be harmed, except in the circle, where
 * nobody dies.
 */
public class Wakandan extends Trooper implements OwnableEntity, DomeGuard {

	/** Seated: on top of the poses all troopers have, far from their numbers. */
	public static final int SIT = 100;
	/** The cape that becomes a shield. */
	public static final EnergyShield.Kind CAPE = EnergyShield.Kind.front(75, 1.05f, EnergyDome.BLUE_VIOLET, new EnergyReserve.Rules(30, 0.15f, 60, 0.5f));

	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Wakandan.class, EntityDataSerializers.INT);
	private static final int LINES = 4, STRAYED = 60, LOST = 600;

	private int post = -1, radius, away;
	private float yaw;
	/** The king who called this guard, or null, and how long before she goes. */
	private EntityReference<LivingEntity> caller;
	private int leaves;

	public Wakandan(EntityType<? extends Wakandan> type, Level level) {
		super(type, level);
		if (isGuard()) hold(WakandaItems.SPEAR);
	}

	public static Wakandan of(ServerLevel level, Who who) {
		return new Wakandan(WakandaEntities.of(who), level);
	}

	/** Two guards at the sides of a king, one with a spear and one with a cape. Those he had called before go. */
	public static void called(ServerLevel level, ServerPlayer king, int ticks) {
		dismissed(level, king);
		for (int side = -1; side <= 1; side += 2) {
			Wakandan guard = of(level, side < 0 ? Who.SPEAR : Who.SHIELD);
			Vec3 aside = Vec3.directionFromRotation(0, king.getYRot() + 90 * side).scale(1.6);
			guard.snapTo(king.getX() + aside.x, king.getY(), king.getZ() + aside.z, king.getYRot(), 0);
			if (!level.noCollision(guard)) guard.snapTo(king.getX(), king.getY(), king.getZ(), king.getYRot(), 0);
			guard.setYHeadRot(king.getYRot());
			guard.setYBodyRot(king.getYRot());
			guard.caller = EntityReference.of(king);
			guard.leaves = ticks;
			guard.radius = 4;
			guard.setHomeTo(king.blockPosition(), 6);
			level.addFreshEntity(guard);
			guard.flash(level);
			level.playSound(null, guard.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 0.8f);
		}
	}

	/** Those a king has called in that world leave at once: without him there it may no longer tick, and they would wait. */
	public static void dismissed(ServerLevel level, ServerPlayer king) {
		for (EntityType<Wakandan> type : List.of(WakandaEntities.SPEAR_GUARD, WakandaEntities.SHIELD_GUARD)) {
			for (Wakandan guard : level.getEntities(type, guard -> guard.caller != null && guard.caller.getUUID().equals(king.getUUID()))) guard.leave(level);
		}
	}

	/** Only of a guard who was called. */
	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return caller;
	}

	/** For as long as her king is there, alive, and still a king. */
	private void serve(ServerLevel level) {
		ServerPlayer king = getOwner() instanceof ServerPlayer player && player.isAlive() && player.level() == level && HeroPowers.rank(player, PantherTactics.ROYAL_GUARD.path()) > 0 ? player : null;
		if (king == null || --leaves <= 0) {
			leave(level);
			return;
		}
		if (tickCount % 20 == 0) setHomeTo(king.blockPosition(), 6);
		if (tickCount % 10 != 0 || getTarget() != null) return;
		// Whatever he fights, or whatever fights him, but never another player.
		LivingEntity foe = king.getLastHurtMob() != null ? king.getLastHurtMob() : king.getLastHurtByMob();
		if (foe != null && !(foe instanceof Player) && foe.distanceTo(king) < 20 && Combat.canHit(king, foe) && canAttack(foe)) setTarget(foe);
	}

	private void leave(ServerLevel level) {
		flash(level);
		discard();
	}

	/** Only passing through: neither kept with the world, nor leaving anything behind. */
	@Override
	public boolean shouldBeSaved() {
		return caller == null && super.shouldBeSaved();
	}

	@Override
	protected boolean shouldDropLoot(ServerLevel level) {
		return caller == null && super.shouldDropLoot(level);
	}

	static AttributeSupplier.Builder attributes(double health, double strength) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.31)
				.add(Attributes.ATTACK_DAMAGE, strength).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	private boolean is(EntityType<Wakandan> type) {
		return getType() == type;
	}

	public boolean isGuard() {
		return is(WakandaEntities.SPEAR_GUARD) || is(WakandaEntities.SHIELD_GUARD);
	}

	/** Those there is only one of. */
	public boolean isNamed() {
		return is(WakandaEntities.TCHALLA) || is(WakandaEntities.SHURI) || is(WakandaEntities.MBAKU);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LOOK, 0);
	}

	/** Which of the ways to dress of their kind. */
	public int look() {
		return entityData.get(LOOK);
	}

	/** @param number of their post in the city */
	public void settle(BlockPos city, int number, BlockPos home, int radius, float yaw) {
		station(city, home, radius);
		this.post = number;
		this.radius = radius;
		this.yaw = yaw;
		entityData.set(LOOK, number % 4);
	}

	public int post() {
		return post;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		if (is(WakandaEntities.TCHALLA) || is(WakandaEntities.MBAKU)) goalSelector.addGoal(1, new DuelGoal(this));
		if (is(WakandaEntities.SPEAR_GUARD)) goalSelector.addGoal(2, new ShootGoal(this, AIM, 14, 26, 1.1, 16));
		if (is(WakandaEntities.SHIELD_GUARD)) goalSelector.addGoal(2, new CapeGoal(this));
		if (isGuard()) {
			goalSelector.addGoal(3, new RallyGoal(this));
			goalSelector.addGoal(4, new HomeGoal(this));
		}
		if (is(WakandaEntities.CITIZEN)) goalSelector.addGoal(2, new PanicGoal(this, 1.3));
		if (isGuard() || is(WakandaEntities.CITIZEN) || is(WakandaEntities.SHURI)) {
			goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
			goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
				@Override
				public boolean canUse() {
					return radius > 0 && super.canUse();
				}
			});
		}
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return radius > 0 && super.canUse();
			}
		});
		if (!isGuard()) return;
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (e, level) -> e instanceof Player player && Grudges.against(player)));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, true, (e, level) -> e instanceof Enemy));
	}

	// ------------------------------------------------------------------------------------------------ friends and foes

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		return other instanceof Wakandan || caller != null && other instanceof Player || super.considersEntityAsAlly(other);
	}

	/** Of the city it has a post in, not one a king has called. */
	@Override
	public boolean guards(EnergyDome dome) {
		return isGuard() && caller == null && base() != null && new WakandaCities.City(base(), 0).generator().equals(dome.source());
	}

	/** Neither it nor whoever it is after is too far from the city it guards. */
	private boolean isNear(LivingEntity target) {
		return !isGuard() || caller != null || base() == null || Sortie.reaches(base(), position()) && Sortie.reaches(base(), target.position());
	}

	/** A grudge that has passed ends the fight, and so does whoever leads a guard away from the city. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return super.canAttack(target) && isNear(target) && (!(target instanceof Player player) || caller == null && Grudges.against(player));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		if (Ritual.isFighting(this)) {
			float blow = Ritual.blow(this, source, amount);
			return blow > 0 && super.hurtServer(level, source, blow);
		}
		if (caller == null && source.getEntity() instanceof ServerPlayer attacker) {
			if (attacker.isCreative() && !isNamed()) return super.hurtServer(level, source, amount);
			// A shot gone astray in the middle of a fight against monsters is not an attack.
			if (source.getDirectEntity() == attacker || getTarget() == null) Grudges.blame(attacker, "attack");
		}
		return !isNamed() && super.hurtServer(level, source, amount);
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		EnergyShot.fire(level, this, muzzle(), at, new EnergyShot.Charge(1.7, 5, 0, EnergyDome.BLUE_VIOLET));
		level.playSound(null, blockPosition(), SoundEvents.SHULKER_SHOOT, getSoundSource(), 0.7f, 1.6f);
	}

	// ------------------------------------------------------------------------------------------------ at their post

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (caller != null) {
			serve(level);
			return;
		}
		if (post < 0 || Ritual.isFighting(this)) {
			away = 0;
			return;
		}
		if (getTarget() != null && !canAttack(getTarget())) setTarget(null);
		double far = position().distanceTo(Vec3.atBottomCenterOf(getHomePosition()));
		boolean rallies = isGuard() && Assaults.rally(level, base(), post) != null;
		boolean strayed = !rallies && getTarget() == null && far > (isNamed() ? radius + 1.5 : radius + 6);
		away = strayed ? away + 1 : 0;
		// Named ones are waited for; the others walk back, unless something keeps them from it.
		if (away > (isNamed() ? STRAYED : LOST)) {
			flash(level);
			Vec3 home = Vec3.atBottomCenterOf(getHomePosition());
			teleportTo(home.x, home.y, home.z);
			getNavigation().stop();
			flash(level);
			away = 0;
		}
		if (radius > 0 || getTarget() != null || far > 1.5) {
			if (action() == SIT) act(NONE);
			return;
		}
		if (is(WakandaEntities.TCHALLA)) act(SIT);
		setYRot(yaw);
		setYBodyRot(yaw);
	}

	private void flash(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(EnergyDome.BLUE_VIOLET, 1.2f), getX(), getY() + 1, getZ(), 30, 0.3, 0.6, 0.3, 0);
	}

	// ------------------------------------------------------------------------------------------------ what they say

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
		if (player instanceof ServerPlayer visitor) speak(visitor);
		return InteractionResult.SUCCESS;
	}

	/** To whoever won the challenge, once: something to hide a base of their own. */
	private boolean gives(ServerPlayer visitor) {
		if (!Ritual.hasWon(visitor) || !Stories.giveOnce(visitor, "mcu:base_dome_generator")) return false;
		for (int i = 0; i < 3; i++) Stories.hear(visitor, getDisplayName(), "message.mcu.wakanda.tchalla.dome." + i);
		visitor.getInventory().placeItemBackInInventory(new ItemStack(BaseDomes.ITEM), Prediction.SERVER_ONLY);
		level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 0.8f);
		return true;
	}

	private void speak(ServerPlayer visitor) {
		if (Ritual.isFighting(this)) return;
		boolean angry = Grudges.against(visitor);
		String who = is(WakandaEntities.TCHALLA) ? "tchalla" : is(WakandaEntities.SHURI) ? "shuri" : is(WakandaEntities.MBAKU) ? "mbaku" : isGuard() ? "guard" : "citizen";
		if (!isNamed()) {
			visitor.sendOverlayMessage(Component.translatable("message.mcu.wakanda." + who + (angry ? ".angry" : "." + random.nextInt(LINES))));
			return;
		}
		if (angry) {
			Stories.hear(visitor, getDisplayName(), "message.mcu.wakanda." + who + ".angry");
			return;
		}
		if (is(WakandaEntities.TCHALLA)) {
			Stories.used(visitor, "mcu:tchalla");
			if (gives(visitor) || TChallasCall.speaks(visitor, this)) return;
		}
		if (is(WakandaEntities.MBAKU) && Ritual.ask(visitor, this)) return;
		if (Stories.giveOnce(visitor, "mcu:met_" + who)) for (int i = 0; i < 3; i++) Stories.hear(visitor, getDisplayName(), "message.mcu.wakanda." + who + ".first." + i);
		else Stories.hear(visitor, getDisplayName(), "message.mcu.wakanda." + who + "." + random.nextInt(LINES));
	}

	// ------------------------------------------------------------------------------------------------ saved

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide()) Ritual.gone(this);
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("post", post);
		output.putInt("radius", radius);
		output.putFloat("post_yaw", yaw);
		output.putInt("look", look());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		post = input.getIntOr("post", -1);
		radius = input.getIntOr("radius", 0);
		yaw = input.getFloatOr("post_yaw", 0);
		entityData.set(LOOK, input.getIntOr("look", 0));
	}

	/** Raises or folds the cape. */
	void cape(boolean raised) {
		if (raised) EnergyShields.raise(this, CAPE);
		else EnergyShields.lower(this);
	}
}
