package com.mcumod.phases.invasion.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.invasion.InvasionItems;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.ShootGoal;
import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The foot soldiers of the Chitauri: one with a rifle, one with a lance. They fall out of the sky, and land on their feet. */
public class Chitauri extends Trooper implements Enemy, Invader {

	/** Besides what {@link Trooper} knows. */
	public static final int DIVE = 20, SLASH = 21, CROUCH = 22, LEAP = 23;
	public static final int LIGHT = 0x7C8CFF;
	/** Blocks a tick, falling. */
	private static final double FALL = 1.5;

	private final boolean lancer;
	private Vec3 landing;
	private boolean enlisted;

	public Chitauri(EntityType<? extends Chitauri> type, Level level, boolean lancer) {
		super(type, level);
		this.lancer = lancer;
		this.xpReward = 7;
		hold(lancer ? InvasionItems.CHITAURI_LANCE : InvasionItems.CHITAURI_RIFLE);
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, lancer ? new LanceGoal() : new ShootGoal(this, AIM, 18, 26, 1.1, 22));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Chitauri.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ShieldAgent.class, true));
	}

	static AttributeSupplier.Builder attributes(boolean lancer) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, lancer ? 30 : 24).add(Attributes.ARMOR, lancer ? 6 : 4).add(Attributes.MOVEMENT_SPEED, lancer ? 0.34 : 0.3)
				.add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
	}

	public boolean isLancer() {
		return lancer;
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
		if (Invader.isOne(other)) return MindControl.masterOf(this) == null && (!(other instanceof LivingEntity one) || MindControl.masterOf(one) == null);
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	// ------------------------------------------------------------------------------------------------ out of the sky

	/** From where it is, straight to that place. */
	public void fallTo(Vec3 landing) {
		this.landing = landing;
		act(DIVE);
	}

	public boolean isFalling() {
		return action() == DIVE;
	}

	@Override
	public boolean isEffectiveAi() {
		return super.isEffectiveAi() && !isFalling();
	}

	@Override
	public boolean isNoGravity() {
		return isFalling() || super.isNoGravity();
	}

	@Override
	public void tick() {
		noPhysics = isFalling();
		super.tick();
		if (isRemoved()) return;
		if (!level().isClientSide()) {
			rollCall(this);
			if (isFalling() && isAlive()) fall();
		} else if (isFalling()) for (int i = 0; i < 2; i++) level().addParticle(new DustParticleOptions(LIGHT, 1.3f), getX() + (random.nextDouble() - 0.5) * 0.6, getY() + 1 + random.nextDouble() * 1.5, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0, 0);
	}

	private void fall() {
		if (landing == null) {
			act(NONE);
			return;
		}
		Vec3 to = landing.subtract(position());
		double left = to.length(), step = Math.min(left, Math.max(0.35, Math.min(FALL, left * 0.16)));
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		if (left > 0.05) {
			Vec3 next = position().add(to.scale(step / left));
			setPos(next.x, next.y, next.z);
			if (to.horizontalDistance() > 0.5) setYRot(Flight.yaw(to));
			yHeadRot = yBodyRot = getYRot();
			return;
		}
		landing = null;
		act(NONE);
		((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 12, 0.5, 0.05, 0.5, 0.05);
		playSound(SoundEvents.MACE_SMASH_GROUND, 0.6f, 1.3f);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ in a fight

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (!(level() instanceof ServerLevel level)) return;
		at = at.add((random.nextFloat() - 0.5) * 0.4, (random.nextFloat() - 0.5) * 0.4, (random.nextFloat() - 0.5) * 0.4);
		EnergyBolt.fire(level, this, muzzle(), at, 1.4, 5, 0, LIGHT);
		level.playSound(null, blockPosition(), SoundEvents.SHULKER_SHOOT, getSoundSource(), 0.8f, 1.35f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
	}

	/** Runs, slashes, and jumps on whoever thinks they are far enough. Both are seen coming. */
	private final class LanceGoal extends Goal {
		private static final int DRAWS = 11, GATHERS = 15, FLIES = 16;
		private int rest, jump = 60, time;
		private Vec3 at;

		LanceGoal() {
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
			if (!isFalling()) act(NONE);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) return;
			rest--;
			jump--;
			time++;
			double away = distanceTo(target);
			switch (action()) {
				case SLASH -> {
					if (time <= DRAWS - 4) getLookControl().setLookAt(target, 60, 60);
					if (time == DRAWS) sweep();
					if (time > DRAWS + 5) done(24);
				}
				case CROUCH -> {
					if (time <= GATHERS - 4) at = target.position();
					getLookControl().setLookAt(at.x, at.y + 1, at.z, 60, 60);
					if (time < GATHERS) return;
					Vec3 to = at.subtract(position());
					setDeltaMovement(to.x / FLIES * 1.25, 0.55 + Math.clamp(to.y * 0.06, 0, 0.35), to.z / FLIES * 1.25);
					playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.4f);
					start(LEAP);
				}
				case LEAP -> {
					if (time < 4 || !onGround() && time < 40) return;
					for (LivingEntity e : Combat.inRadius(Chitauri.this, position(), 2.6)) {
						if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(Chitauri.this), 7)) Combat.knock(e, e.position().subtract(position()), 0.7, 0.3);
					}
					((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 14, 0.9, 0.05, 0.9, 0.05);
					playSound(SoundEvents.MACE_SMASH_GROUND, 0.7f, 1.1f);
					done(18);
				}
				default -> {
					getLookControl().setLookAt(target, 30, 30);
					if (rest <= 0 && away < 2.9) {
						getNavigation().stop();
						start(SLASH);
					} else if (jump <= 0 && onGround() && away > 6 && away < 14 && getSensing().hasLineOfSight(target)) {
						getNavigation().stop();
						at = target.position();
						jump = 160;
						playSound(SoundEvents.RAVAGER_AMBIENT, 0.6f, 1.6f);
						start(CROUCH);
					} else if (tickCount % 8 == 0) getNavigation().moveTo(target, 1.1);
				}
			}
		}

		private void start(int action) {
			time = 0;
			act(action);
		}

		private void done(int pause) {
			rest = pause;
			act(NONE);
		}

		private void sweep() {
			swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.8f);
			for (LivingEntity e : Combat.inCone(Chitauri.this, 3.2, 60)) {
				if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(Chitauri.this), 6)) Combat.knock(e, e.position().subtract(position()), 0.4, 0.1);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ of an army

	@Override
	public void enlist() {
		enlisted = true;
	}

	@Override
	public boolean isEnlisted() {
		return enlisted;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying()) struckOff(this);
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		if (reason.shouldDestroy()) struckOff(this);
		super.onRemoval(reason);
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return !enlisted && super.canUsePortal(ignorePassenger);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isFalling() ? null : SoundEvents.ENDERMITE_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PIGLIN_BRUTE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PIGLIN_BRUTE_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.65f + random.nextFloat() * 0.15f;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.storeNullable("landing", Vec3.CODEC, landing);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		landing = input.read("landing", Vec3.CODEC).orElse(null);
		if (landing != null) act(DIVE);
	}
}
