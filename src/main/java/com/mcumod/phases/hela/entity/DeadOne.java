package com.mcumod.phases.hela.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.hela.HelaItems;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A soldier of Asgard whom Hela raised. The warrior walks behind his shield, and opens it to strike; the archer keeps away and draws
 * slowly. Some of them do not care for whoever is there: they march on the observatory.
 */
public class DeadOne extends Trooper implements Enemy {

	public enum Kind {
		WARRIOR(26, 8, 0.27), ARCHER(18, 2, 0.29);

		private final double health, armour, speed;

		Kind(double health, double armour, double speed) {
			this.health = health;
			this.armour = armour;
			this.speed = speed;
		}

		AttributeSupplier.Builder attributes() {
			return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armour).add(Attributes.MOVEMENT_SPEED, speed)
					.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
		}
	}

	/** Besides what {@link Trooper} knows. */
	public static final int RISE = 60, GUARD = 61, CUT = 62, DRAW = 63, BREAK = 64;
	public static final int RISES = 36, CUT_SIGN = 14, CUT_LASTS = 26, DRAW_SIGN = 28, DRAW_SET = 7;
	public static final double SHOOTS = 24;
	private static final float BLOW = 5, ARROW = 4;
	/** A blow that breaks a guard at once, and how many smaller ones do. */
	private static final float HEAVY = 12;
	private static final int BLOWS = 3;

	private final Kind kind;
	private boolean enlisted, marches;
	private int provoked, parried;

	public DeadOne(EntityType<? extends DeadOne> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
		xpReward = 6;
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MarchGoal());
		goalSelector.addGoal(3, kind == Kind.WARRIOR ? new SwordGoal() : new BowGoal());
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, DeadOne.class, Fenris.class, Hela.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	public Kind kind() {
		return kind;
	}

	/** Of her army, herself included. */
	public static boolean isOne(Entity entity) {
		return entity instanceof DeadOne || entity instanceof Fenris || entity instanceof Hela;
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
		if (isOne(other)) return MindControl.masterOf(this) == null && MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	/** Of the Ragnarok of its level from now on. @param marches whether it goes for the observatory */
	public void enlist(boolean marches) {
		enlisted = true;
		this.marches = marches;
	}

	/** Out of the ground, where it stands. */
	public void rise() {
		act(RISE);
	}

	public boolean isRising() {
		return action() == RISE;
	}

	@Override
	public boolean isEffectiveAi() {
		return super.isEffectiveAi() && !isRising();
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved() || !(level() instanceof ServerLevel level)) return;
		if (enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Ragnaroks.isEnlisted(level, getUUID())) {
			discard();
			return;
		}
		if (provoked > 0) provoked--;
		if (isRising()) {
			if (actionTime() % 3 == 0) {
				BlockState under = level.getBlockState(getOnPos());
				if (!under.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), getX(), getY() + 0.1, getZ(), 6, 0.35, 0.05, 0.35, 0.05);
				level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.3f), getX(), getY() + 0.2, getZ(), 4, 0.35, 0.1, 0.35, 0);
			}
			if (actionTime() >= RISES) act(NONE);
		}
		// Thrown off the bridge, it is as good as fallen.
		if (enlisted && getY() < AsgardPlan.GROUND - 5 && !isDeadOrDying()) {
			level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 12, 0.3, 0.6, 0.3, 0.02);
			Ragnaroks.fell(level, getUUID());
			discard();
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Ragnaroks.fell(level, getUUID());
	}

	// ------------------------------------------------------------------------------------------------ what it takes

	/** From the front, on a raised shield: nothing goes through, until it gives. */
	private boolean parries(ServerLevel level, DamageSource source, float amount) {
		if (kind != Kind.WARRIOR || action() != GUARD || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Vec3 from = source.getSourcePosition();
		if (from == null) return false;
		Vec3 way = from.subtract(position()).multiply(1, 0, 1).normalize();
		if (way.dot(Vec3.directionFromRotation(0, yHeadRot)) < 0.35) return false;
		parried++;
		if (amount < HEAVY && parried < BLOWS) {
			playSound(SoundEvents.SHIELD_BLOCK.value(), 1f, 0.8f + random.nextFloat() * 0.2f);
			return true;
		}
		parried = 0;
		act(BREAK);
		playSound(SoundEvents.SHIELD_BREAK.value(), 1f, 0.8f);
		level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 12, 0.3, 0.3, 0.3, 0.2);
		return amount < HEAVY;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (parries(level, source, amount)) {
			if (source.getEntity() instanceof LivingEntity) provoked = 120;
			return false;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity) provoked = 120;
		return hurt;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return random.nextInt(3) == 0 ? SoundEvents.STRAY_AMBIENT : null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SKELETON_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SKELETON_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.75f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("marches", marches);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		marches = input.getBooleanOr("marches", false);
	}

	/** Turns all of it at once, for an arrow that goes where the body points. */
	private void aimAt(Vec3 at) {
		Vec3 to = at.subtract(getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setXRot((float) Math.toDegrees(Math.atan2(-to.y, to.horizontalDistance())));
		getLookControl().setLookAt(at.x, at.y, at.z, 360, 180);
	}

	/** Those who wear her antlers are of her blood, as far as they can tell: unless struck, they leave them alone. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return super.canAttack(target) && (enlisted || getLastHurtByMob() == target || !(target instanceof Player player) || !HelaItems.wearsHeaddress(player));
	}

	// ------------------------------------------------------------------------------------------------ what each does

	/** To the observatory, and at it, as long as nobody gets in the way. */
	private final class MarchGoal extends Goal {
		private static final int WINDS = 16, AGAIN = 44;
		private int clock;

		MarchGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return marches && enlisted && provoked == 0 && !(getTarget() instanceof Player near && near.isAlive() && distanceTo(near) < 4);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			clock = 0;
		}

		@Override
		public void stop() {
			if (action() == CUT) act(NONE);
			getNavigation().stop();
		}

		@Override
		public void tick() {
			BlockPos gate = Ragnaroks.GATE;
			Vec3 at = Vec3.atBottomCenterOf(gate);
			double away = Math.hypot(at.x - getX(), at.z - getZ());
			if (away > 3.4) {
				if (action() == CUT) act(NONE);
				clock = 0;
				// The way is long: one stretch of the bridge after the other.
				double x = Math.clamp(getX(), -2.5, 2.5), z = Math.min(at.z, getZ() + 14);
				if (tickCount % 10 == 0) getNavigation().moveTo(away < 16 ? at.x : x, at.y, away < 16 ? at.z : z, 1.0);
				return;
			}
			getNavigation().stop();
			aimAt(at.add(0, 1, 0));
			clock++;
			if (clock == 1) act(CUT);
			if (clock == WINDS) {
				swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
				Ragnaroks.strike((ServerLevel) level());
			}
			if (clock == WINDS + 10) act(NONE);
			if (clock >= AGAIN) clock = 0;
		}
	}

	/** Behind his shield, then one wide cut: he opens up to strike, and stays open a moment. */
	private final class SwordGoal extends Goal {
		private int rest = 10, time;

		SwordGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			getNavigation().stop();
			if (!isRising()) act(NONE);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) return;
			rest--;
			time++;
			double away = distanceTo(target);
			switch (action()) {
				case CUT -> {
					if (time <= CUT_SIGN - 5) getLookControl().setLookAt(target, 60, 60);
					if (time == CUT_SIGN) {
						playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.7f);
						for (LivingEntity e : Combat.inCone(DeadOne.this, 3, 55)) if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(DeadOne.this), BLOW)) Combat.knock(e, e.position().subtract(position()), 0.35, 0.1);
					}
					if (time >= CUT_LASTS) done(16);
				}
				case BREAK -> {
					getNavigation().stop();
					if (time > 60 || actionTime() >= 32) done(10);
				}
				default -> {
					getLookControl().setLookAt(target, 40, 40);
					act(rest <= 0 && away < 9 ? GUARD : NONE);
					if (rest <= 0 && away < 2.7) {
						getNavigation().stop();
						time = 0;
						act(CUT);
						playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.9f, 0.7f);
					} else if (tickCount % 8 == 0) getNavigation().moveTo(target, away < 7 ? 0.85 : 1.15);
				}
			}
		}

		private void done(int pause) {
			rest = pause;
			time = 0;
			act(NONE);
		}
	}

	/** Draws for long, and shoots where one was a moment before. */
	private final class BowGoal extends Goal {
		private int reload = 20, aiming = -1, lost, side = 1;
		private Vec3 at = Vec3.ZERO;

		BowGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return getTarget() != null && getTarget().isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			aiming = -1;
			if (!isRising()) act(NONE);
			getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) return;
			if (reload > 0) reload--;
			if (aiming >= 0) {
				loose(target);
				return;
			}
			boolean seen = getSensing().hasLineOfSight(target);
			lost = seen ? 0 : lost + 1;
			double away = distanceTo(target);
			getLookControl().setLookAt(target, 30, 30);
			if (seen && reload == 0 && away < SHOOTS - 3) {
				aiming = 0;
				getNavigation().stop();
				act(DRAW);
				playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 0.8f, 0.8f);
			} else if (away > 15 || lost > 10) {
				if (tickCount % 10 == 0) getNavigation().moveTo(target, 1.1);
			} else {
				getNavigation().stop();
				if (random.nextInt(40) == 0) side = -side;
				getMoveControl().strafe(away < 6 ? -0.7f : 0f, side * 0.4f);
			}
		}

		private void loose(LivingEntity target) {
			aiming++;
			if (aiming <= DRAW_SIGN - DRAW_SET) at = target.getBoundingBox().getCenter();
			aimAt(at);
			if (aiming < DRAW_SIGN) return;
			Vec3 from = getEyePosition().add(getViewVector(1f).scale(0.5)).add(0, -0.25, 0);
			FlyingBlade.shoot((ServerLevel) level(), DeadOne.this, from, at.subtract(from).normalize(), 1.6, ARROW);
			playSound(SoundEvents.SKELETON_SHOOT, 1f, 0.8f);
			aiming = -1;
			reload = 34 + random.nextInt(20);
			act(NONE);
		}
	}
}
