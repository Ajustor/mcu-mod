package com.mcumod.phases.ultron.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.invasion.entity.Flight;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.ultron.Uprisings;
import java.util.EnumSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The hostile bodies of Ultron, of three makes. They have nothing to do with those a player builds. Whatever they are about to do
 * is seen first: a palm that lights up, a crouch, a ring on the ground.
 */
public class UltronDrone extends Trooper implements Enemy {

	public enum Kind {
		/** Stands off, and fires from the palm of its hand. */
		SENTINEL(26, 6, 0.29),
		/** Runs, claws, jumps on somebody and holds on. */
		STRIKER(22, 3, 0.35),
		/** Flies, sets others down, then throws itself on whoever is under it. */
		CARRIER(46, 6, 0.3);

		final double health, armour, speed;

		Kind(double health, double armour, double speed) {
			this.health = health;
			this.armour = armour;
			this.speed = speed;
		}

		AttributeSupplier.Builder attributes() {
			return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armour).add(Attributes.MOVEMENT_SPEED, speed)
					.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, this == CARRIER ? 1 : 0.2);
		}
	}

	/** Besides what {@link Trooper} knows. */
	public static final int FLY = 30, PALM = 31, CLAW = 32, COIL = 33, POUNCE = 34, CLING = 35, BREAK = 36, DROP = 37, MARK = 38, DIVE = 39;
	public static final int RED = 0xFF3A2C;
	/** Ticks a palm lights up before it fires; the way is set for the last of them. */
	public static final int PALM_SIGN = 22, PALM_SET = 6, PALM_LASTS = 5;
	public static final double PALM_REACH = 22;
	private static final double SET_DOWN = 3;
	private static final int HOLDS = 50, DROPS = 2;

	/** Client only: its ray, thin while it is only a threat. */
	public static BiConsumer<UltronDrone, Boolean> ray = (drone, burning) -> { };
	/** Client only: what its feet and back give off. */
	public static BiConsumer<UltronDrone, Boolean> thrust = (drone, host) -> { };

	private static final EntityDataAccessor<Boolean> HOST = SynchedEntityData.defineId(UltronDrone.class, EntityDataSerializers.BOOLEAN);

	private final Kind kind;
	private Vec3 landing;
	private boolean enlisted, seeks;
	/** What it was sent for. */
	private BlockPos core;
	/** Whose mind is in it. */
	private UUID mind;
	/** Ticks for which it only has eyes for whoever struck it. */
	private int provoked;
	private int drops;
	/** Of one that flies. */
	private Vec3 way = Vec3.ZERO;

	public UltronDrone(EntityType<? extends UltronDrone> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
		xpReward = kind == Kind.CARRIER ? 14 : 7;
		if (kind == Kind.CARRIER) setNoGravity(true);
		if (level.isClientSide()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new FleeGoal());
		switch (kind) {
			case SENTINEL -> {
				goalSelector.addGoal(2, new CoreGoal());
				goalSelector.addGoal(3, new PalmGoal());
			}
			case STRIKER -> {
				goalSelector.addGoal(2, new CoreGoal());
				goalSelector.addGoal(3, new ClawGoal());
			}
			case CARRIER -> goalSelector.addGoal(2, new CarryGoal());
		}
		if (kind != Kind.CARRIER) {
			goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
			goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
			goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
			goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		}
		targetSelector.addGoal(1, new HurtByTargetGoal(this, UltronDrone.class, Ultron.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ShieldAgent.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HOST, false);
	}

	public Kind kind() {
		return kind;
	}

	/** One of his, whether it is he or a body he sent. */
	public static boolean isOne(Entity entity) {
		return entity instanceof UltronDrone || entity instanceof Ultron;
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

	// ------------------------------------------------------------------------------------------------ sent by somebody

	/** Belongs to the uprising of its level from now on. @param core what it goes for, null for whoever is there */
	public void enlist(BlockPos core) {
		enlisted = true;
		this.core = core;
		seeks = core != null;
	}

	public boolean isEnlisted() {
		return enlisted;
	}

	/** His mind is in this one: it shines, and runs. */
	public void carry(UUID mind) {
		this.mind = mind;
		entityData.set(HOST, true);
		provoked = 0;
	}

	public boolean isHost() {
		return entityData.get(HOST);
	}

	// ------------------------------------------------------------------------------------------------ on its way

	/** From where it is, on its thrusters, to that place. */
	public void flyTo(Vec3 landing) {
		this.landing = landing;
		act(FLY);
	}

	public boolean isArriving() {
		return action() == FLY;
	}

	private boolean flies() {
		return kind == Kind.CARRIER || isArriving();
	}

	@Override
	public boolean isEffectiveAi() {
		return super.isEffectiveAi() && !isArriving();
	}

	@Override
	public boolean isNoGravity() {
		return isArriving() || super.isNoGravity();
	}

	@Override
	public void travel(Vec3 input) {
		if (kind != Kind.CARRIER) super.travel(input);
	}

	@Override
	public void tick() {
		noPhysics = flies();
		super.tick();
		if (isRemoved()) return;
		if (level().isClientSide()) {
			if (!isAlive()) return;
			if (action() == PALM) ray.accept(this, actionTime() > PALM_SIGN);
			if (action() == BREAK && kind == Kind.SENTINEL) ray.accept(this, actionTime() > 16);
			if (flies() || isHost()) thrust.accept(this, isHost());
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Uprisings.isEnlisted(level, getUUID())) {
			discard();
			return;
		}
		if (provoked > 0) provoked--;
		if (isArriving() && isAlive()) arrive(level);
	}

	private void arrive(ServerLevel level) {
		if (landing == null) {
			act(NONE);
			return;
		}
		Vec3 to = landing.subtract(position());
		double left = to.length();
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		if (left > 0.05) {
			double step = Math.min(left, Math.clamp(left * 0.12, 0.25, 0.95));
			// Above the roofs first, down at the end.
			Vec3 aim = left > 14 ? landing.add(0, Math.min(10, left * 0.3), 0).subtract(position()) : to;
			Vec3 next = position().add(aim.normalize().scale(step));
			setPos(next.x, next.y, next.z);
			if (to.horizontalDistance() > 0.5) setYRot(Flight.yaw(to));
			yHeadRot = yBodyRot = getYRot();
			return;
		}
		landing = null;
		act(NONE);
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 10, 0.5, 0.05, 0.5, 0.05);
		playSound(SoundEvents.IRON_GOLEM_STEP, 1f, 0.8f);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	/** Shakes off, turns round, and forgets the core for a while. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity) provoked = 120;
		if (hurt && action() == CLING) release(0.5);
		return hurt;
	}

	private void release(double away) {
		act(NONE);
		Vec3 back = getTarget() == null ? Vec3.ZERO : position().subtract(getTarget().position()).multiply(1, 0, 1);
		if (back.lengthSqr() > 1.0e-4) setDeltaMovement(back.normalize().scale(away).add(0, 0.3, 0));
	}

	private void slash(LivingEntity target, float damage) {
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
		for (LivingEntity e : Combat.inCone(this, 2.9, 60)) if (e.hurtServer((ServerLevel) level(), damageSources().mobAttack(this), damage)) Combat.knock(e, e.position().subtract(position()), 0.35, 0.1);
	}

	/** Turns all of it at once, for a ray that goes where the body points. */
	private void aimAt(Vec3 at) {
		Vec3 to = at.subtract(getEyePosition());
		float yaw = Flight.yaw(to);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setXRot(Flight.pitch(to));
		getLookControl().setLookAt(at.x, at.y, at.z, 360, 180); // it would level the head again, and the ray with it
	}

	// ------------------------------------------------------------------------------------------------ what each does

	/** With his mind in it: away from everybody, and nothing else. */
	private final class FleeGoal extends Goal {
		FleeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return isHost();
		}

		@Override
		public void start() {
			act(NONE);
		}

		@Override
		public void tick() {
			ServerLevel level = (ServerLevel) level();
			Player near = level.getNearestPlayer(UltronDrone.this, 24);
			if (tickCount % 12 > 1 && !getNavigation().isDone()) return;
			Vec3 best = null;
			for (int i = 0; i < 5; i++) {
				Vec3 one = Garrison.spot(level, position(), 4, 10, 6);
				if (one == null || hasHome() && one.distanceTo(Vec3.atCenterOf(getHomePosition())) > 20) continue;
				if (best == null || near != null && one.distanceToSqr(near.position()) > best.distanceToSqr(near.position())) best = one;
			}
			if (best != null) getNavigation().moveTo(best.x, best.y, best.z, 1.15);
		}
	}

	/** Towards the core, and at it, as long as nobody gets in the way. */
	private final class CoreGoal extends Goal {
		private static final int WINDS = 16, AGAIN = 40;
		private int clock, lost;
		private double nearest;

		CoreGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return seeks && core != null && provoked == 0 && !isHost() && !(getTarget() instanceof Player near && near.isAlive() && distanceTo(near) < 3.5);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			clock = 0;
			lost = 0;
			nearest = Double.MAX_VALUE;
		}

		@Override
		public void stop() {
			if (action() == BREAK) act(NONE);
			getNavigation().stop();
		}

		@Override
		public void tick() {
			Vec3 at = Vec3.atCenterOf(core);
			double away = Math.hypot(at.x - getX(), at.z - getZ());
			boolean there = away < 2.4 && Math.abs(at.y - getY()) < 4 || kind == Kind.SENTINEL && away < 11 && seesCore(at);
			if (!there) {
				if (action() == BREAK) act(NONE);
				clock = 0;
				if (away < nearest - 0.5) {
					nearest = away;
					lost = 0;
				} else if (++lost > 160) seeks = false; // no way through: whoever is there, then
				if (tickCount % 10 == 0) getNavigation().moveTo(at.x, at.y, at.z, 1.1);
				return;
			}
			lost = 0;
			getNavigation().stop();
			aimAt(at);
			clock++;
			if (clock == 1) act(BREAK);
			if (clock == WINDS) {
				Uprisings.strike((ServerLevel) level(), UltronDrone.this);
				swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
			}
			if (clock == WINDS + 8) act(NONE);
			if (clock >= AGAIN) clock = 0;
		}

		private boolean seesCore(Vec3 at) {
			var hit = level().clip(new ClipContext(getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, UltronDrone.this));
			return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(core);
		}
	}

	/** Stops, raises a palm, fires where one was a moment before. */
	private final class PalmGoal extends Goal {
		private int reload = 20, aiming = -1, lost, side = 1;
		private Vec3 at = Vec3.ZERO;

		PalmGoal() {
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
			if (!isArriving()) act(NONE);
			getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) return;
			if (reload > 0) reload--;
			if (aiming >= 0) {
				fire(target);
				return;
			}
			boolean seen = getSensing().hasLineOfSight(target);
			lost = seen ? 0 : lost + 1;
			double away = distanceTo(target);
			getLookControl().setLookAt(target, 30, 30);
			if (seen && reload == 0 && away < PALM_REACH - 3) {
				aiming = 0;
				getNavigation().stop();
				act(PALM);
				playSound(SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.9f);
			} else if (away > 14 || lost > 10) {
				if (tickCount % 10 == 0) getNavigation().moveTo(target, 1.1);
			} else {
				getNavigation().stop();
				if (random.nextInt(40) == 0) side = -side;
				getMoveControl().strafe(away < 5 ? -0.6f : 0f, side * 0.4f);
			}
		}

		private void fire(LivingEntity target) {
			aiming++;
			if (aiming <= PALM_SIGN - PALM_SET) at = target.getBoundingBox().getCenter();
			aimAt(at);
			if (aiming == PALM_SIGN) {
				ServerLevel level = (ServerLevel) level();
				Vec3 end = Combat.lookEnd(UltronDrone.this, PALM_REACH);
				for (LivingEntity e : Combat.alongBeam(UltronDrone.this, end, 0.2)) if (e.hurtServer(level, damageSources().mobAttack(UltronDrone.this), 5)) Combat.knock(e, getViewVector(1f), 0.35, 0.1);
				level.sendParticles(new DustParticleOptions(RED, 1.2f), end.x, end.y, end.z, 10, 0.15, 0.15, 0.15, 0);
				playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.9f, 1.8f);
			}
			if (aiming < PALM_SIGN + PALM_LASTS) return;
			aiming = -1;
			reload = 34 + random.nextInt(14);
			act(NONE);
		}
	}

	/** Runs and claws; and from a few steps away jumps on somebody and holds on until struck, or until they crouch. */
	private final class ClawGoal extends Goal {
		private static final int DRAWS = 10, GATHERS = 17;
		private int rest, jump = 15, time;
		private Vec3 at = Vec3.ZERO, leap = Vec3.ZERO;

		ClawGoal() {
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
			if (!isArriving()) act(NONE);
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
				case CLAW -> {
					if (time <= DRAWS - 4) getLookControl().setLookAt(target, 60, 60);
					if (time == DRAWS) slash(target, 5);
					if (time <= DRAWS + 5) return;
					done(20);
					if (jump > 0) return;
					// Back a few steps, for the jump that comes next.
					Vec3 back = position().subtract(target.position()).multiply(1, 0, 1);
					if (back.lengthSqr() > 1.0e-4) setDeltaMovement(back.normalize().scale(1.1).add(0, 0.34, 0));
					rest = 45;
				}
				case COIL -> {
					if (time <= GATHERS - 5) at = target.position();
					getLookControl().setLookAt(at.x, at.y + 1, at.z, 60, 60);
					if (time < GATHERS) return;
					Vec3 to = at.subtract(position());
					leap = new Vec3(to.x / 11, 0, to.z / 11);
					setDeltaMovement(leap.x, 0.42 + Math.clamp(to.y * 0.08, 0, 0.4), leap.z);
					playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.7f);
					start(POUNCE);
				}
				case POUNCE -> {
					// As far as it aimed: neither the ground nor the air holds it back.
					setDeltaMovement(leap.x, getDeltaMovement().y, leap.z);
					if (time > 2 && getBoundingBox().inflate(0.35).intersects(target.getBoundingBox()) && target.hurtServer((ServerLevel) level(), damageSources().mobAttack(UltronDrone.this), 4)) {
						if (target instanceof ServerPlayer player && !isHeld(player)) {
							player.sendOverlayMessage(Component.translatable("message.mcu.drone_clings"));
							start(CLING);
						} else done(24);
					} else if (time > 4 && onGround() || time > 40) done(30);
				}
				case CLING -> hold(target);
				default -> {
					getLookControl().setLookAt(target, 30, 30);
					if (rest <= 0 && away < 2.6) {
						getNavigation().stop();
						start(CLAW);
					} else if (jump <= 0 && onGround() && away > 3.2 && away < 11 && getSensing().hasLineOfSight(target)) {
						getNavigation().stop();
						at = target.position();
						jump = 170;
						playSound(SoundEvents.SPIDER_AMBIENT, 0.8f, 0.6f);
						start(COIL);
					} else if (tickCount % 8 == 0) getNavigation().moveTo(target, 1.15);
				}
			}
		}

		/** One of them at a time is enough. */
		private boolean isHeld(Player player) {
			return !level().getEntitiesOfClass(UltronDrone.class, player.getBoundingBox().inflate(3), d -> d != UltronDrone.this && d.action() == CLING && d.getTarget() == player).isEmpty();
		}

		private void hold(LivingEntity target) {
			if (time > HOLDS || target.isShiftKeyDown() || !target.isAlive() || distanceTo(target) > 5 || target instanceof Player p && !Stories.takesPart(p)) {
				release(0.6);
				rest = 30;
				return;
			}
			Vec3 front = Vec3.directionFromRotation(0, target.getYRot()).scale(0.85);
			teleportTo(target.getX() + front.x, target.getY() + 0.25, target.getZ() + front.z);
			setDeltaMovement(Vec3.ZERO);
			fallDistance = 0;
			aimAt(target.getEyePosition());
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 1, true, false));
			if (time % 14 == 0) {
				target.hurtServer((ServerLevel) level(), damageSources().mobAttack(UltronDrone.this), 2);
				playSound(SoundEvents.IRON_GOLEM_DAMAGE, 0.6f, 1.6f);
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
	}

	/** Circles; sets two down, twice; then comes down on whoever is under it, and lies there for a moment. */
	private final class CarryGoal extends Goal {
		private static final int HOVERS = 34, MARKS = 32, LIES = 70;
		private int next = 70, time;
		private Vec3 mark = Vec3.ZERO;

		CarryGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			ServerLevel level = (ServerLevel) level();
			LivingEntity target = getTarget();
			Vec3 around = target != null ? target.position() : core != null ? Vec3.atCenterOf(core) : hasHome() ? Vec3.atCenterOf(getHomePosition()) : position();
			time++;
			switch (action()) {
				case DROP -> {
					drift(position().add(0, floor(position()) + 5 - getY(), 0), 0.12);
					if (time < HOVERS) return;
					drops++;
					Uprisings.drop(level, UltronDrone.this, 2);
					playSound(SoundEvents.PISTON_EXTEND, 1f, 0.6f);
					done(120);
				}
				case MARK -> {
					if (target != null && time < MARKS - 10) mark = target.position();
					drift(mark.add(0, 9, 0), 0.4);
					if (time % 3 == 0) ring(level, mark, SET_DOWN, 1 - time / (double) MARKS);
					if (time < MARKS) return;
					start(DIVE);
					playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1f, 0.6f);
				}
				case DIVE -> {
					Vec3 to = mark.subtract(position());
					if (time % 3 == 0) ring(level, mark, SET_DOWN, 0);
					double step = Math.min(to.length(), 0.95);
					if (step > 0.05) {
						Vec3 at = position().add(to.normalize().scale(step));
						setPos(at.x, at.y, at.z);
					}
					if (to.length() > 1 && time < 40) return;
					Combat.shockwave(UltronDrone.this, damageSources().mobAttack(UltronDrone.this), position(), SET_DOWN, 8, 0.9, e -> { });
					level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1, 0.2, 1, 0);
					playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f);
					start(DAZED);
				}
				case DAZED -> {
					// Within reach of a sword: nobody needs a bow for this one.
					way = Vec3.ZERO;
					if (time % 6 == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 2, 0.6, 0.2, 0.6, 0.01);
					if (time > LIES) done(110);
				}
				default -> {
					double turn = tickCount * 0.03 + getId();
					drift(around.add(Math.cos(turn) * 9, 0, Math.sin(turn) * 9).with(net.minecraft.core.Direction.Axis.Y, Math.max(floor(position()), around.y) + 8), 0.34);
					if (--next > 0 || position().distanceTo(around) > 24) return;
					if (drops < DROPS && Uprisings.hasRoom(level, UltronDrone.this)) {
						start(DROP);
						playSound(SoundEvents.PISTON_CONTRACT, 1f, 0.6f);
					} else if (target != null) {
						mark = target.position();
						start(MARK);
						playSound(SoundEvents.RAID_HORN.value(), 0.5f, 1.9f);
					}
				}
			}
		}

		private void drift(Vec3 to, double speed) {
			Vec3 gap = to.subtract(position());
			way = way.scale(0.86).add(gap.length() < 0.3 ? Vec3.ZERO : gap.normalize().scale(Math.min(speed, gap.length() * 0.2) * 0.14));
			Vec3 at = position().add(way);
			at = new Vec3(at.x, Math.max(at.y, Math.min(floor(at) + 3, getY() + 0.4)), at.z);
			if (!((ServerLevel) level()).isPositionEntityTicking(BlockPos.containing(at))) {
				way = way.reverse();
				return;
			}
			setPos(at.x, at.y, at.z);
			if (way.horizontalDistance() > 0.04) {
				float yaw = Flight.yaw(way);
				setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), yaw, 6));
				yBodyRot = yHeadRot = getYRot();
			}
		}

		private double floor(Vec3 at) {
			return level().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
		}

		private void start(int action) {
			time = 0;
			act(action);
		}

		private void done(int pause) {
			next = pause;
			start(NONE);
		}
	}

	/** Where something is about to come down. Forced: it is a warning, whatever the particle setting. */
	static void ring(ServerLevel level, Vec3 at, double radius, double rise) {
		for (int i = 0; i < 24; i++) {
			double angle = Math.PI * i / 12;
			level.sendParticles(new DustParticleOptions(RED, 1.3f), true, true, at.x + Math.cos(angle) * radius, at.y + 0.15 + (i % 3 == 0 ? rise * 1.6 : 0), at.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	// ------------------------------------------------------------------------------------------------ the end of it

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 20, 0.3, 0.5, 0.3, 0.15);
		if (enlisted) Uprisings.fell(level, getUUID());
		if (mind != null && level.getEntity(mind) instanceof Ultron his) his.caught();
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		if (enlisted && reason.shouldDestroy() && level() instanceof ServerLevel level) Uprisings.fell(level, getUUID());
		super.onRemoval(reason);
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return !enlisted && super.canUsePortal(ignorePassenger);
	}

	@Override
	public boolean isPushable() {
		return !flies() && super.isPushable();
	}

	@Override
	public boolean isInWall() {
		return !flies() && super.isInWall();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isArriving() ? null : SoundEvents.COPPER_GOLEM_SPIN;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.35f + random.nextFloat() * 0.2f;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("seeks", seeks);
		output.putInt("drops", drops);
		output.storeNullable("core", BlockPos.CODEC, core);
		output.storeNullable("landing", Vec3.CODEC, landing);
		output.storeNullable("mind", UUIDUtil.CODEC, mind);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		seeks = input.getBooleanOr("seeks", false);
		drops = input.getIntOr("drops", 0);
		core = input.read("core", BlockPos.CODEC).orElse(null);
		landing = input.read("landing", Vec3.CODEC).orElse(null);
		mind = input.read("mind", UUIDUtil.CODEC).orElse(null);
		entityData.set(HOST, mind != null);
		if (landing != null) act(FLY);
	}
}
