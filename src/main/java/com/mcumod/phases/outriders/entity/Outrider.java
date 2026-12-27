package com.mcumod.phases.outriders.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.Besieger;
import com.mcumod.core.energy.EnergySphere;
import com.mcumod.phases.outriders.Assault;
import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.outriders.OutriderRules;
import com.mcumod.phases.story.entity.Trooper;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A beast with six limbs and no eyes. It runs on all fours, climbs whatever is in its way, crouches before it leaps. Against the dome of
 * the city it clings and tears; once there is a way in, it goes for whoever is there, or straight for the generator. It looks for no
 * path out in the open: that is what lets there be forty of them.
 */
public class Outrider extends Trooper implements Enemy, Besieger {

	/** Besides what {@link Trooper} knows. */
	public static final int SPRING = 80, LEAP = 81, CLAW = 82, CLING = 83;
	public static final int CLAW_LASTS = 20, VAULTS = 13;
	/** Between two blows on the dome, and on the generator. */
	private static final int BEATS = 20, DIGS = 34;
	/** Middle of the body, for one that hangs on the dome. */
	private static final double HANGS = 0.8;
	private static final EntityDataAccessor<Boolean> CLIMBS = SynchedEntityData.defineId(Outrider.class, EntityDataSerializers.BOOLEAN);

	private boolean enlisted, digs;
	/** Ticks into what it does; before the next leap; before the next blow; left on the dome. */
	private int clock, leaps = 20, rest, holds;
	private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	/** Whether the leap is towards the dome, and what it does with the claws: nobody, or the generator. */
	private boolean vaults, bites;
	private final Set<UUID> bitten = new HashSet<>();
	/** Where on the dome: which way from the middle, how high now and at most. */
	private double turn, high, most;
	/** Where it was a while ago, how often it had not moved since, and whether it meant to. */
	private Vec3 mark = Vec3.ZERO;
	private int stalls;
	private boolean goes;
	/** On the client: against a wall, or the dome. */
	private float upright, uprightBefore;

	public Outrider(EntityType<? extends Outrider> type, Level level) {
		super(type, level);
		xpReward = 6;
		if (!level.isClientSide()) goalSelector.addGoal(0, new FloatGoal(this));
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, OutriderNumbers.HEALTH).add(Attributes.ARMOR, 3).add(Attributes.MOVEMENT_SPEED, 0.33)
				.add(Attributes.ATTACK_DAMAGE, OutriderNumbers.CLAW).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(CLIMBS, false);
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
		return Horde.spares(other) || !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	/** Of what goes on in its level, and gone with it. @param digs whether it goes for the generator once it is in */
	public void enlist(boolean digs) {
		enlisted = true;
		this.digs = digs;
	}

	@Override
	public boolean isCounted() {
		return enlisted;
	}

	public boolean isClimbing() {
		return entityData.get(CLIMBS);
	}

	/** How upright it is, from 0 to 1, for whoever draws it. */
	public float climbs(float partialTick) {
		return Mth.lerp(partialTick, uprightBefore, upright);
	}

	@Override
	public boolean onClimbable() {
		return isClimbing();
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			uprightBefore = upright;
			upright = Mth.clamp(upright + (action() == CLING || isClimbing() && isAlive() ? 0.22f : -0.22f), 0, 1);
		}
		if (isRemoved() || !(level() instanceof ServerLevel level)) return;
		entityData.set(CLIMBS, horizontalCollision && action() == NONE && goes && !isInWater());
		if (enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Assaults.isEnlisted(level, getUUID())) discard();
		if (isDeadOrDying() && isNoGravity()) setNoGravity(false);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		clock++;
		leaps--;
		rest--;
		goes = false;
		Assault siege = enlisted ? Assaults.now(level) : null;
		switch (action()) {
			case LEAP -> leap(level, siege);
			case CLING -> cling(level, siege);
			case SPRING -> spring(level);
			case CLAW -> claw(level, siege);
			default -> think(level, siege);
		}
		if ((tickCount + getId()) % 40 == 0) unstick(level);
	}

	private void begin(int action) {
		clock = 0;
		bitten.clear();
		getNavigation().stop();
		act(action);
	}

	private void look(Vec3 at) {
		float yaw = (float) Math.toDegrees(Math.atan2(getX() - at.x, at.z - getZ()));
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	/** Straight there, over whatever stands in the way. */
	private void run(Vec3 at, double speed) {
		goes = true;
		if (!getNavigation().isDone()) getNavigation().stop();
		getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
		getLookControl().setLookAt(at.x, getEyeY(), at.z);
	}

	/** Between the houses it has to look for its way; when there is none, straight ahead. */
	private void find(Vec3 at, double speed) {
		goes = true;
		if ((tickCount + getId()) % 14 == 0 || getNavigation().isDone() && (tickCount + getId()) % 5 == 0) getNavigation().moveTo(at.x, at.y, at.z, speed);
		if (getNavigation().isDone()) getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
	}

	// ------------------------------------------------------------------------------------------------ what it wants

	private void think(ServerLevel level, Assault siege) {
		EnergySphere dome = siege == null ? null : siege.sphere();
		boolean in = dome != null && dome.holds(position()), open = siege != null && siege.isOpen();
		if ((tickCount + getId()) % 10 == 0 || !fits(getTarget(), dome, in, open)) {
			double sees = siege == null ? 40 : digs && open ? 5 : in ? 26 : 12;
			setTarget(Horde.foes(this, getBoundingBox().inflate(sees, 10, sees)).stream().filter(e -> fits(e, dome, in, open)).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
		}
		if (getTarget() != null) hunt(getTarget(), dome == null || !in);
		else if (siege == null) wander(level);
		else if (!open) besiege(level, dome);
		else if (!in) enter(siege);
		else if (digs || !pursue(level, dome)) dig(siege);
	}

	/** Whether it may be reached from here: not through the dome. */
	private boolean fits(LivingEntity one, EnergySphere dome, boolean in, boolean open) {
		return one != null && Horde.isFoe(this, one) && one.level() == level() && distanceToSqr(one) < 48 * 48 && (dome == null || open || dome.holds(one.position()) == in);
	}

	private void hunt(LivingEntity one, boolean plain) {
		double away = distanceTo(one);
		Vec3 at = one.position();
		getLookControl().setLookAt(one, 60, 60);
		if (rest <= 0 && away < 2.4 + one.getBbWidth() / 2 && Math.abs(one.getY() - getY()) < 2.2) {
			look(at);
			bites = false;
			begin(CLAW);
			playSound(SoundEvents.RAVAGER_ATTACK, 0.7f, 1.5f);
			return;
		}
		if (leaps <= 0 && onGround() && away > 4 && away < 11 && getSensing().hasLineOfSight(one)) {
			to = at;
			vaults = false;
			begin(SPRING);
			playSound(SoundEvents.WARDEN_ANGRY, 0.8f, 1.7f);
			return;
		}
		if (plain || away < 3) run(at, 1.15);
		else find(at, 1.15);
	}

	/** One that came by itself goes for the nearest of all. */
	private void wander(ServerLevel level) {
		ServerPlayer near = level.players().stream().filter(p -> Horde.isFoe(this, p) && distanceToSqr(p) < 96 * 96).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (near != null) run(near.position(), 1.1);
	}

	/** To its place in front of the dome, then onto it. */
	private void besiege(ServerLevel level, EnergySphere dome) {
		turn = OutriderRules.place(getId());
		double wide = Math.sqrt(Math.max(1, dome.radius() * dome.radius() - Math.pow(getY() - dome.centre().y, 2))) + 5;
		double way = Math.atan2(getX() - dome.centre().x, getZ() - dome.centre().z);
		Vec3 place = new Vec3(dome.centre().x + Math.sin(turn) * wide, getY(), dome.centre().z + Math.cos(turn) * wide);
		if (round(dome, turn, 30)) return;
		if (position().subtract(place).horizontalDistance() > 3.5) {
			run(place, 1.2);
			return;
		}
		if (leaps > 0 || !onGround()) return;
		turn = way;
		for (int i = 0; i < 5; i++) {
			double ground = getY() - dome.centre().y;
			high = ground + 1.6 + random.nextDouble() * 7;
			Vec3 at = hanging(dome);
			if (!level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) continue;
			most = high + 1 + random.nextDouble() * 5;
			to = at;
			vaults = true;
			holds = 150 + random.nextInt(170);
			begin(SPRING);
			return;
		}
		leaps = 30; // something stands there: from a little farther along
		run(new Vec3(dome.centre().x + Math.sin(turn + 0.1) * wide, getY(), dome.centre().z + Math.cos(turn + 0.1) * wide), 1);
	}

	/** The dome is round: whoever is on the wrong side of it goes around. @return whether it still has to */
	private boolean round(EnergySphere dome, double towards, double near) {
		double x = getX() - dome.centre().x, z = getZ() - dome.centre().z, way = Math.atan2(x, z), left = Mth.wrapDegrees(Math.toDegrees(towards - way));
		if (Math.abs(left) <= near) return false;
		double next = way + Math.toRadians(left > 0 ? 12 : -12), far = Math.max(Math.hypot(x, z), dome.radius() + 6);
		run(new Vec3(dome.centre().x + Math.sin(next) * far, getY(), dome.centre().z + Math.cos(next) * far), 1.2);
		return true;
	}

	/** Where its feet are when it hangs on the dome that high above the middle of the sphere. */
	private Vec3 hanging(EnergySphere dome) {
		double around = dome.radius() + HANGS, wide = Math.sqrt(Math.max(1, around * around - high * high));
		return new Vec3(dome.centre().x + Math.sin(turn) * wide, dome.centre().y + high - getBbHeight() / 2, dome.centre().z + Math.cos(turn) * wide);
	}

	/** Through the section that is open. */
	private void enter(Assault siege) {
		double side = (OutriderRules.place(getId()) / Math.toRadians(52)) * (OutriderRules.GAP - 3.5);
		Vec3 before = siege.at(side, OutriderRules.SHIP_FAR - 24), after = siege.at(side * 0.6, 62);
		if (round(siege.sphere(), 0, 13)) return;
		boolean ahead = Math.abs(getX() - before.x) < 9 && getZ() > after.z;
		run(ahead ? after : before, 1.2);
	}

	/** After whoever is under the dome, wherever they hide. @return false when nobody is */
	private boolean pursue(ServerLevel level, EnergySphere dome) {
		ServerPlayer near = level.players().stream().filter(p -> Horde.isFoe(this, p) && dome.holds(p.position())).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (near == null) return false;
		find(near.position(), 1.1);
		return true;
	}

	private void dig(Assault siege) {
		BlockPos generator = siege.generator();
		Vec3 at = Vec3.atBottomCenterOf(generator);
		double away = Math.hypot(at.x - getX(), at.z - getZ());
		if (away < 3.3 && Math.abs(getY() - at.y) < 4) {
			getNavigation().stop();
			look(at);
			if (rest > 0) return;
			bites = true;
			begin(CLAW);
			return;
		}
		// The gate, the plaza, then the door that looks at it.
		Vec3 gate = siege.at(0, 50), door = siege.at(-23.5, 0);
		find(getZ() > gate.z + 2 ? gate : getX() > door.x + 1.5 ? door : at, 1.1);
	}

	// ------------------------------------------------------------------------------------------------ what it does

	private void spring(ServerLevel level) {
		LivingEntity one = getTarget();
		if (!vaults && one != null && one.isAlive() && clock <= OutriderNumbers.LEAP_SIGN - OutriderNumbers.SET) to = one.position();
		look(to);
		if (clock < OutriderNumbers.LEAP_SIGN) return;
		from = position();
		begin(LEAP);
		playSound(SoundEvents.RAVAGER_STEP, 0.8f, 1.5f);
		if (vaults) {
			setNoGravity(true);
			setDeltaMovement(Vec3.ZERO);
		} else throwTo(to);
	}

	/** Thrown there: what the air takes from its speed is reckoned with. */
	private void throwTo(Vec3 at) {
		Vec3 flat = at.subtract(position()).multiply(1, 0, 1);
		double far = Math.clamp(flat.length() + 0.6, 0.5, 13), time = Math.clamp(far / 0.85, 7, 15), speed = far * 0.09 / (1 - Math.pow(0.91, time));
		Vec3 way = flat.lengthSqr() < 1e-4 ? Vec3.ZERO : flat.normalize().scale(speed);
		setDeltaMovement(way.x, Math.clamp((at.y - getY()) / time + 0.044 * time, 0.2, 1.0), way.z);
		needsSync = true;
	}

	/** Out of a ship, with that speed. */
	public void fall(Vec3 speed) {
		vaults = false;
		begin(LEAP);
		setDeltaMovement(speed);
	}

	private void leap(ServerLevel level, Assault siege) {
		fallDistance = 0;
		if (vaults) {
			if (siege == null || siege.isOpen()) {
				letGo(0.2);
				return;
			}
			double t = Math.min(1, clock / (double) VAULTS);
			Vec3 at = from.lerp(to, t).add(0, 5 * t * (1 - t), 0);
			setDeltaMovement(Vec3.ZERO);
			setPos(at.x, at.y, at.z);
			look(siege.sphere().centre());
			if (t < 1) return;
			begin(CLING);
			siege.batter(level, at.add(0, getBbHeight() / 2, 0), 1.5f);
			playSound(SoundEvents.RAVAGER_ATTACK, 0.9f, 1.3f);
			return;
		}
		if (clock > 1) for (LivingEntity e : Horde.foes(this, getBoundingBox().inflate(0.45))) {
			if (bitten.add(e.getUUID()) && Horde.hurt(level, this, e, OutriderNumbers.LEAP)) Combat.knock(e, getDeltaMovement(), 0.4, 0.2);
		}
		if (clock > 2 && onGround() || clock > 60 || isInWater()) {
			leaps = 60 + random.nextInt(50);
			rest = 8;
			begin(NONE);
		}
	}

	/** Held by its claws, it climbs, and strikes. */
	private void cling(ServerLevel level, Assault siege) {
		if (siege == null || siege.isOpen() || --holds <= 0) {
			letGo(0.35);
			return;
		}
		EnergySphere dome = siege.sphere();
		double before = high, side = turn;
		if (clock % 50 < 22) {
			if (high < most) high += 0.09;
			else turn += (getId() % 2 == 0 ? 1 : -1) * 0.07 / dome.radius();
		}
		Vec3 at = hanging(dome);
		if (!level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) {
			high = before;
			turn = side;
			at = hanging(dome);
		}
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		setPos(at.x, at.y, at.z);
		look(dome.centre());
		if ((clock + getId()) % BEATS == 0) siege.batter(level, dome.surface(at.add(0, getBbHeight() / 2, 0), 0), 0.7f);
	}

	private void letGo(double push) {
		setNoGravity(false);
		Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-push);
		vaults = false;
		begin(LEAP);
		setDeltaMovement(back.x, 0.15, back.z);
		leaps = 40;
	}

	private void claw(ServerLevel level, Assault siege) {
		if (clock < OutriderNumbers.CLAW_SIGN - 3 && !bites && getTarget() != null) look(getTarget().position());
		if (clock == OutriderNumbers.CLAW_SIGN) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.8f);
			if (bites) {
				if (siege != null) siege.bite(level, this);
			} else {
				Vec3 ahead = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.3));
				for (LivingEntity e : Horde.foes(this, getDimensions(getPose()).makeBoundingBox(ahead).inflate(0.55, 0.7, 0.55))) if (Horde.hurt(level, this, e, OutriderNumbers.CLAW)) Combat.knock(e, e.position().subtract(position()), 0.25, 0.08);
			}
		}
		if (clock < CLAW_LASTS) return;
		rest = bites ? DIGS - CLAW_LASTS : 10 + random.nextInt(10);
		begin(NONE);
	}

	// ------------------------------------------------------------------------------------------------ never in the way of a wave

	/** One that wants to go somewhere and does not get there leaps aside; if that is of no use, the wave goes on without it. */
	private void unstick(ServerLevel level) {
		stalls = goes && position().distanceTo(mark) < 1.6 ? stalls + 1 : 0;
		mark = position();
		if (stalls >= 7) perish(level);
		else if (stalls >= 2 && onGround()) {
			double angle = random.nextDouble() * Math.PI * 2;
			vaults = false;
			begin(LEAP);
			setDeltaMovement(Math.cos(angle) * 0.6, 0.62, Math.sin(angle) * 0.6);
		}
	}

	private void perish(ServerLevel level) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 14, 0.5, 0.4, 0.5, 0.02);
		if (enlisted) Assaults.fell(level, getUUID());
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, Horde.felt(source, amount));
		// A good blow and it loses its hold.
		if (hurt && isAlive() && action() == CLING && (amount >= 5 || random.nextInt(3) == 0)) letGo(0.45);
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Assaults.fell(level, getUUID());
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.SPIDER_STEP, 0.25f, 0.6f);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return random.nextInt(3) == 0 ? SoundEvents.RAVAGER_AMBIENT : null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.RAVAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.RAVAGER_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6f;
	}

	@Override
	public float getVoicePitch() {
		return 1.5f + random.nextFloat() * 0.2f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("digs", digs);
	}

	/** It takes up again on the ground: what it hung on may not be there any more. */
	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		digs = input.getBooleanOr("digs", false);
		setNoGravity(false);
	}
}
