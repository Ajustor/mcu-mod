package com.mcumod.phases.dormammu.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.dormammu.Breaches;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.ShootGoal;
import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Those who follow Kaecilius. One kind fights with a blade of space in each hand, the other throws splinters of it from afar. */
public class Zealot extends Trooper implements Enemy {

	/** Besides what {@link Trooper} knows. */
	public static final int SLASH = 50, DASH = 51;
	/** Ticks one takes to step out of a rift. */
	public static final int STEPS_OUT = 26;
	public static final int SLASH_SIGN = 11, SLASH_AGAIN = 19, DASH_SIGN = 16, THROW_SIGN = 24;

	private final boolean adept;
	/** Sent by a breach, or called by somebody: gone when that is. */
	private boolean enlisted;
	private UUID master;

	public Zealot(EntityType<? extends Zealot> type, Level level, boolean adept) {
		super(type, level);
		this.adept = adept;
		xpReward = 7;
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, adept ? new ShootGoal(this, THROW, THROW_SIGN, 40, 1.05, 18) : new BladeGoal());
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Zealot.class, Kaecilius.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ShieldAgent.class, true));
	}

	static AttributeSupplier.Builder attributes(boolean adept) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, adept ? 20 : 26).add(Attributes.ARMOR, 2).add(Attributes.MOVEMENT_SPEED, adept ? 0.3 : 0.34)
				.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.1);
	}

	public boolean isAdept() {
		return adept;
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	public static boolean isOne(Entity entity) {
		return entity instanceof Zealot || entity instanceof Kaecilius;
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (isOne(other)) return MindControl.masterOf(this) == null && MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	/** Of the breach of its level from now on. */
	public void enlist() {
		enlisted = true;
	}

	/** Called by that one, and gone with him. */
	void follow(UUID master) {
		this.master = master;
	}

	/** Comes out of a rift: seen before anything else. */
	public void stepOut() {
		act(AWAKEN);
	}

	@Override
	public boolean isEffectiveAi() {
		return super.isEffectiveAi() && action() != AWAKEN;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		if (action() == AWAKEN) {
			if (tickCount % 4 == 0) level.sendParticles(new DustParticleOptions(0x7A2FD0, 1.4f), getX(), getY() + 1, getZ(), 8, 0.3, 0.7, 0.3, 0);
			if (actionTime() >= STEPS_OUT) act(NONE);
		}
		if (tickCount % 20 != 1 || isDeadOrDying()) return;
		boolean lost = enlisted && !Breaches.isEnlisted(level, getUUID()) || master != null && !(level.getEntity(master) instanceof Kaecilius one && one.isAlive());
		if (lost) vanish(level);
	}

	public void vanish(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(0x7A2FD0, 1.8f), getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0);
		playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8f, 0.6f);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (action() == AWAKEN && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		if (level() instanceof ServerLevel level) splinter(level, this, at);
	}

	static void splinter(ServerLevel level, LivingEntity by, Vec3 at) {
		Vec3 from = by.getEyePosition().add(by.getViewVector(1f).scale(0.8)).add(0, -0.1, 0);
		SpaceShard.hurl(level, by, from, at, 1.15, 5);
		by.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Breaches.fell(level, getUUID());
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.storeNullable("master", UUIDUtil.CODEC, master);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		master = input.read("master", UUIDUtil.CODEC).orElse(null);
	}

	/** Two cuts close by; from a few steps away, a dash along a line set before he leaves. */
	private final class BladeGoal extends Goal {

		private int time, rest, dash = 30;
		private Vec3 way = Vec3.ZERO;
		private boolean struck;

		BladeGoal() {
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
			if (action() != AWAKEN) act(NONE);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) return;
			rest--;
			dash--;
			time++;
			double away = distanceTo(target);
			switch (action()) {
				case SLASH -> {
					if (time < SLASH_SIGN - 3) getLookControl().setLookAt(target, 60, 60);
					if (time == SLASH_SIGN || time == SLASH_AGAIN) cut(4.5f);
					if (time > SLASH_AGAIN + 5) done(18);
				}
				case DASH -> {
					if (time <= DASH_SIGN - 5) way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
					Vec3 ahead = getEyePosition().add(way);
					getLookControl().setLookAt(ahead.x, ahead.y, ahead.z, 60, 60);
					if (time < DASH_SIGN) return;
					setDeltaMovement(way.x * 0.85, getDeltaMovement().y, way.z * 0.85);
					if (!struck) for (LivingEntity e : Combat.around(Zealot.this, getBoundingBox().inflate(0.7, 0.2, 0.7))) {
						struck = true;
						if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(Zealot.this), 6)) Combat.knock(e, way, 0.6, 0.25);
					}
					if (time > DASH_SIGN + 8 || struck || horizontalCollision && time > DASH_SIGN + 2) {
						dash = 90;
						done(16);
					}
				}
				default -> {
					getLookControl().setLookAt(target, 30, 30);
					boolean seen = getSensing().hasLineOfSight(target);
					if (away < 2.7 && rest <= 0 && seen) begin(SLASH);
					else if (away > 4 && away < 9 && dash <= 0 && rest <= 0 && seen && onGround()) {
						struck = false;
						begin(DASH);
						playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.6f);
					} else if (away > 2.2) {
						if (tickCount % 8 == 0) getNavigation().moveTo(target, 1.15);
					} else getNavigation().stop();
				}
			}
		}

		private void begin(int action) {
			time = 0;
			getNavigation().stop();
			act(action);
		}

		private void done(int pause) {
			rest = pause;
			act(NONE);
		}

		private void cut(float damage) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.7f);
			for (LivingEntity e : Combat.inCone(Zealot.this, 3, 55)) {
				e.damageCooldownTime = 0;
				if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(Zealot.this), damage)) Combat.knock(e, e.position().subtract(position()), 0.25, 0.08);
			}
		}
	}
}
