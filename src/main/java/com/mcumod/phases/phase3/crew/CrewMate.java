package com.mcumod.phases.phase3.crew;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.entity.ShieldTurret;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.CrewRules.Order;
import com.mcumod.phases.phase3.knowhere.FolkLook;
import com.mcumod.phases.phase3.knowhere.KnowhereEntities;
import com.mcumod.phases.phase3.knowhere.KnowhereItems;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.ShootGoal;
import com.mcumod.phases.story.entity.Trooper;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One of the crew of somebody, out with them. {@link Crews} says where they are to be; never saved on their own. */
public class CrewMate extends Trooper implements OwnableEntity {

	private static final EntityDataAccessor<Integer> MEMBER = SynchedEntityData.defineId(CrewMate.class, EntityDataSerializers.INT);
	private static final float[] HEALTH = {60, 60, 120, 60}, SHOT = {6, 4, 0, 4};
	private static final float BLOW = 8, GUN = 7, MENDS = 2;
	/** How far they look for trouble, and the gun of a ship with them. */
	private static final double WATCH = 14, GUN_RANGE = 44;
	private static final int TURRET_AGAIN = 600, ROOTS_AGAIN = 160, ROOTS = 50;

	private EntityReference<LivingEntity> owner;
	private int turret, roots;

	public CrewMate(EntityType<? extends CrewMate> type, Level level) {
		super(type, level);
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(4, new FollowGoal());
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	static CrewMate of(ServerLevel level, Player captain, Member member) {
		CrewMate one = new CrewMate(KnowhereEntities.CREW, level);
		one.owner = EntityReference.of(captain);
		one.become(member);
		one.setHealth(one.getMaxHealth());
		return one;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.ATTACK_DAMAGE, BLOW).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	private void become(Member member) {
		entityData.set(MEMBER, member.ordinal());
		if (level().isClientSide()) return;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH[member.ordinal()]);
		if (member == Member.BRUISER) goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
		else {
			hold(KnowhereItems.QUAD_BLASTER);
			goalSelector.addGoal(2, new ShootGoal(this, AIM, member == Member.PILOT ? 14 : 20, member == Member.PILOT ? 16 : 30, 1.1, member == Member.PILOT ? 22 : 16));
		}
	}

	public Member member() {
		return Member.values()[entityData.get(MEMBER)];
	}

	public FolkLook look() {
		return FolkLook.crew(entityData.get(MEMBER));
	}

	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return owner;
	}

	private ServerPlayer captain() {
		return level() instanceof ServerLevel level && owner != null ? level.getServer().getPlayerList().getPlayer(owner.getUUID()) : null;
	}

	private Order order() {
		ServerPlayer captain = captain();
		return captain == null ? Order.PORT : Crews.book(captain).order(member());
	}

	/** Into the ship with the captain; whoever guards a place stays there. */
	public boolean comesAboard() {
		return order() == Order.WITH;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MEMBER, 0);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.mcu.crew." + member().id);
	}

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
		if (other instanceof Player || other instanceof CrewMate || other instanceof OwnableEntity pet && pet.getOwner() != null) return true;
		return super.considersEntityAsAlly(other);
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof Player) && super.canAttack(target);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (player instanceof ServerPlayer one) {
			if (one == captain()) Crews.open(one);
			else one.sendOverlayMessage(Component.translatable("message.mcu.crew.not_yours", getName(), getOwner() == null ? Component.literal("?") : getOwner().getName()));
		}
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------------------------------------ what they do

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		ServerPlayer captain = captain();
		if (captain == null || !Crews.isTheOne(captain, this)) {
			leave(level);
			return;
		}
		if (tickCount % 40 == 0) heal(1);
		if (getVehicle() instanceof Benatar ship) {
			setTarget(null);
			if (ship.hasPassenger(captain)) aboard(level, ship);
			return;
		}
		if (tickCount % 10 == 0) watch(level, captain);
		switch (member()) {
			case MECHANIC -> {
				if (turret > 0) turret--;
				else if (getTarget() != null && distanceTo(getTarget()) < WATCH && !ShieldTurret.has(level, captain)) {
					ShieldTurret.set(level, captain, this);
					level.playSound(null, blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1f, 1.3f);
					turret = TURRET_AGAIN;
				}
			}
			case BRUISER -> {
				if (tickCount % 30 == 0) taunt(level, captain);
			}
			case HEALER -> {
				if (tickCount % 40 == 0) mend(level, level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8), one -> one == captain || one != this && one.isAlive() && Combat.isFriend(captain, one)));
				if (roots > 0) roots--;
				else if (getTarget() != null && hasLineOfSight(getTarget())) root(level, getTarget());
			}
			default -> {
			}
		}
	}

	private void aboard(ServerLevel level, Benatar ship) {
		switch (member()) {
			case MECHANIC -> {
				if (tickCount % 20 == 0) ship.mend(MENDS);
			}
			case HEALER -> {
				if (tickCount % 40 == 0) mend(level, ship.getPassengers().stream().filter(one -> one instanceof LivingEntity && one != this).map(one -> (LivingEntity) one).toList());
			}
			case BRUISER -> {
				if (tickCount % 15 == 0) fire(level, ship);
			}
			default -> {
			}
		}
	}

	/** Those who are after somebody of ours, or whom the captain has struck. Never somebody who only passes by. */
	private void watch(ServerLevel level, ServerPlayer captain) {
		LivingEntity now = getTarget(), struck = captain.getLastHurtMob();
		if (now != null && (!now.isAlive() || distanceTo(now) > 34 || order() == Order.WITH && captain.level() == level && distanceTo(captain) > 30)) setTarget(now = null);
		if (now != null) return;
		if (struck != null && struck.isAlive() && captain.tickCount - captain.getLastHurtMobTimestamp() < 100 && distanceTo(struck) < 24 && canAttack(struck) && isFoe(captain, struck)) {
			setTarget(struck);
			return;
		}
		level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(WATCH), one -> one.isAlive() && canAttack(one) && (isAfterUs(one) || order() == Order.GUARD && one instanceof Enemy) && hasLineOfSight(one)).stream()
				.min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(this::setTarget);
	}

	private static boolean isFoe(ServerPlayer captain, LivingEntity one) {
		return !(one instanceof Player) && Combat.canHit(captain, one);
	}

	private boolean isAfterUs(Mob one) {
		LivingEntity target = one.getTarget();
		return target != null && (target == this || target == getOwner() || target instanceof CrewMate mate && mate.getOwner() == getOwner() || target instanceof Player player && player == getOwner());
	}

	/** Whoever was after the captain is after him now. */
	private void taunt(ServerLevel level, ServerPlayer captain) {
		List<Mob> foes = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(10), one -> one.isAlive() && one.getTarget() == captain && !Combat.isMassive(one) && one.canAttack(this) && hasLineOfSight(one));
		if (foes.isEmpty()) return;
		foes.forEach(one -> one.setTarget(this));
		level.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7f, 1.3f);
		level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.3, getZ(), 3, 0.3, 0.1, 0.3, 0);
	}

	private void mend(ServerLevel level, List<LivingEntity> those) {
		for (LivingEntity one : those) {
			if (one.getHealth() >= one.getMaxHealth()) continue;
			one.heal(MENDS);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, one.getX(), one.getY() + 1, one.getZ(), 4, 0.3, 0.5, 0.3, 0);
		}
	}

	private void root(ServerLevel level, LivingEntity target) {
		roots = ROOTS_AGAIN;
		if (Combat.isMassive(target)) return;
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ROOTS, 6), this);
		level.sendParticles(ParticleTypes.COMPOSTER, target.getX(), target.getY() + 0.2, target.getZ(), 24, 0.4, 0.2, 0.4, 0);
		level.playSound(null, target.blockPosition(), SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.PLAYERS, 1f, 0.6f);
	}

	/** The gun of the ship, at whoever is after one of those aboard. */
	private void fire(ServerLevel level, Benatar ship) {
		Vec3 from = ship.position().add(0, 2.2, 0);
		Mob foe = level.getEntitiesOfClass(Mob.class, ship.getBoundingBox().inflate(GUN_RANGE), one -> one.isAlive() && one instanceof Enemy && one.getTarget() != null && ship.hasPassenger(one.getTarget()) && canAttack(one)
				&& level.clip(new ClipContext(from, one.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS).stream()
				.min(Comparator.comparingDouble(ship::distanceToSqr)).orElse(null);
		if (foe == null) return;
		Vec3 at = foe.getBoundingBox().getCenter().add(foe.getDeltaMovement().scale(4)), way = at.subtract(from).normalize();
		EnergyBolt.fire(level, this, from.add(way.scale(3.5)), at, 2.6, GUN, 0, 0xFF9A3C);
		level.playSound(null, ship.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.4f, 0.7f);
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		EnergyBolt.fire(level, this, muzzle(), at, 2, SHOT[member().ordinal()], 0, member() == Member.HEALER ? 0x9CF07A : 0xFF9A3C);
		playSound(SoundEvents.SHULKER_SHOOT, 0.8f, 1.5f);
	}

	// ------------------------------------------------------------------------------------------------ coming and going

	void guard(BlockPos post) {
		if (post == null) clearHome();
		else setHomeTo(post, 6);
	}

	/** Gone, until they are needed again. */
	void leave(ServerLevel level) {
		if (!isPassenger()) level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 10, 0.3, 0.6, 0.3, 0.01);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Player && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	/** They do not die of it: they make their way back to the port. */
	@Override
	public void die(DamageSource source) {
		ServerPlayer captain = captain();
		if (captain != null) Crews.fell(captain, this);
		if (level() instanceof ServerLevel level) leave(level);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	/** Only to go from one world to the other with the ship. */
	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("member", entityData.get(MEMBER));
		EntityReference.store(owner, output, "owner");
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		become(Member.values()[Math.clamp(input.getIntOr("member", 0), 0, Member.values().length - 1)]);
		owner = EntityReference.read(input, "owner");
	}

	private final class FollowGoal extends Goal {

		FollowGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		private boolean isFar(double away) {
			ServerPlayer captain = captain();
			return captain != null && captain.level() == level() && order() == Order.WITH && distanceTo(captain) > away;
		}

		@Override
		public boolean canUse() {
			return isFar(5);
		}

		@Override
		public boolean canContinueToUse() {
			return isFar(3);
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			ServerPlayer captain = captain();
			if (captain == null) return;
			getLookControl().setLookAt(captain, 10, getMaxHeadXRot());
			if (tickCount % 10 < 2) getNavigation().moveTo(captain, distanceTo(captain) > 10 ? 1.35 : 1.05);
		}
	}
}
