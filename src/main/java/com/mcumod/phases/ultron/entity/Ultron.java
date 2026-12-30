package com.mcumod.phases.ultron.entity;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.invasion.entity.Flight;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.ultron.Uprisings;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Two bodies and one mind. A ray that crosses at the height of the knees, stones that rise before they fall, a leap onto a ring, a
 * call for more of him. Half way his first body is done for: his mind flees into a drone, for all to see, and comes back in one of
 * vibranium, weaker if that drone was shot down in time.
 */
public class Ultron extends StoryBoss {

	public static final int SWEEP = 40, CALL = 41, MAGNET = 42, COIL = 43, BOUND = 44, HUSK = 45;
	public static final double REACH = 22;
	private static final int LIGHT = UltronDrone.RED;
	/** Client only: his ray, thin while it is only a threat. */
	public static BiConsumer<Ultron, Boolean> beam = (ultron, burning) -> { };

	private static final EntityDataAccessor<Boolean> VIBRANIUM = SynchedEntityData.defineId(Ultron.class, EntityDataSerializers.BOOLEAN);

	private boolean enlisted, caught;
	private int side = 1, swept, away;
	private float middle, tilt;
	private UUID host;
	private Vec3 from = Vec3.ZERO;
	private final Set<UUID> burnt = new HashSet<>();

	public Ultron(EntityType<? extends Ultron> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarColor.PURPLE);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, UltronRules.HEALTH).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, UltronRules.BOUND).add(Attributes.FOLLOW_RANGE, 36).add(Attributes.KNOCKBACK_RESISTANCE, 0.95).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(VIBRANIUM, false);
	}

	/** His second body. */
	public boolean isVibranium() {
		return entityData.get(VIBRANIUM);
	}

	/** Whether his mind is somewhere else. */
	public boolean isEmpty() {
		return action() == HUSK;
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
		if (UltronDrone.isOne(other)) return MindControl.masterOf((LivingEntity) other) == null;
		return !(other instanceof Trooper) && super.considersEntityAsAlly(other);
	}

	/** Of the uprising of its level, and gone with it. */
	public void enlist() {
		enlisted = true;
	}

	@Override
	protected String alerts() {
		return "ultron";
	}

	@Override
	protected int light() {
		return LIGHT;
	}

	@Override
	protected double healthFor(int players) {
		return UltronRules.health(players);
	}

	@Override
	protected int restNow() {
		return UltronRules.rest(second);
	}

	/** Whether somebody there is in the fight, for one who belongs on that square. */
	public static boolean sees(BlockPos square, Entity one) {
		Vec3 off = one.position().subtract(Vec3.atCenterOf(square));
		return off.horizontalDistance() < ARENA && Math.abs(one.getY() - square.getY()) < OPEN_AIR;
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < OPEN_AIR;
	}

	/** His leap, his stones and his drones go wherever there is somebody. */
	@Override
	protected boolean answers(Entity one) {
		return super.answers(one) || one instanceof LivingEntity somebody && inArena(somebody);
	}

	@Override
	protected void leaves(ServerPlayer player) {
		if (enlisted) player.sendOverlayMessage(Component.translatable("message.mcu.ultron_left"));
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void strike(double away) {
		int company = level().getEntitiesOfClass(UltronDrone.class, getBoundingBox().inflate(32), LivingEntity::isAlive).size();
		int next = UltronRules.choose(before, away, company, random.nextDouble());
		begin(next);
		playSound(sign(next), 1.3f, next == SWEEP ? 0.8f : next == COIL ? 0.7f : 1.1f);
	}

	private static SoundEvent sign(int attack) {
		return switch (attack) {
			case SWEEP -> SoundEvents.WARDEN_SONIC_CHARGE;
			case MAGNET -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
			case COIL -> SoundEvents.PISTON_CONTRACT;
			default -> SoundEvents.BEACON_ACTIVATE;
		};
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case SWEEP -> sweep(level, target);
			case CALL -> call(level, target);
			case MAGNET -> lift(level, here, target);
			case COIL, BOUND -> bound(level, target);
			default -> end();
		}
	}

	/** From one side to the other at the height of the knees: one jumps over it, or gets behind something. The second body comes back the other way. */
	private void sweep(ServerLevel level, LivingEntity target) {
		int sign = UltronRules.SWEEP_SIGN;
		if (clock == 1) {
			side = random.nextBoolean() ? 1 : -1;
			swept = 0;
			burnt.clear();
		}
		if (clock < sign - 10) {
			Vec3 to = target.position().add(0, 0.55, 0).subtract(getEyePosition());
			middle = Flight.yaw(to);
			tilt = (float) Math.toDegrees(Math.atan2(-to.y, Math.max(4, to.horizontalDistance())));
		}
		int since = clock - sign;
		float yaw = middle + (float) UltronRules.angle(since, side);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setXRot(tilt);
		Vec3 far = getEyePosition().add(Vec3.directionFromRotation(tilt, yaw).scale(16));
		getLookControl().setLookAt(far.x, far.y, far.z, 360, 180); // or it levels the ray
		if (since < 0) return;
		for (LivingEntity e : Combat.alongBeam(this, Combat.lookEnd(this, REACH), 0.15)) {
			if (burnt.add(e.getUUID()) && e.hurtServer(level, damageSources().mobAttack(this), UltronRules.SWEEP)) Combat.knock(e, getViewVector(1f), 0.4, 0.2);
		}
		if (clock % 5 == 0) playSound(SoundEvents.BEACON_AMBIENT, 1.5f, 1.8f);
		if (since < UltronRules.SWEEP_LASTS) return;
		if (second && swept++ == 0) {
			side = -side;
			burnt.clear();
			clock = sign - 12; // seen stopping, then coming back
			return;
		}
		end();
	}

	private void call(ServerLevel level, LivingEntity target) {
		face(target.getEyePosition());
		if (clock % 6 == 0) level.sendParticles(new DustParticleOptions(LIGHT, 1.6f), getX(), getY() + 2.8, getZ(), 12, 0.5, 0.5, 0.5, 0);
		if (clock < UltronRules.CALL_SIGN) return;
		Uprisings.call(level, this, target, UltronRules.calls(second, fighters()));
		playSound(SoundEvents.RAID_HORN.value(), 0.7f, 1.6f);
		end();
	}

	/** Stones leave the ground around him, and fall where everybody stood. */
	private void lift(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		face(target.getEyePosition());
		int count = UltronRules.debris(second, fighters());
		if (clock % 4 == 1 && clock / 4 < count) {
			int number = clock / 4;
			LivingEntity one = number < here.size() ? here.get(number) : target;
			Vec3 mark = one.position();
			// The first right on them, the others where they are likely to step.
			if (number >= Math.max(1, here.size())) {
				double angle = random.nextDouble() * Math.PI * 2, far = 2 + random.nextDouble() * 3.5;
				mark = mark.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
			}
			Debris.lift(level, this, mark, UltronRules.MAGNET_SIGN);
		}
		if (clock % 8 == 0) level.sendParticles(new DustParticleOptions(0x9A5CFF, 1.2f), getX(), getY() + 1.2, getZ(), 14, 1.6, 0.3, 1.6, 0);
		if (clock >= UltronRules.MAGNET_SIGN) end();
	}

	private void bound(ServerLevel level, LivingEntity target) {
		if (action() == COIL) {
			if (clock <= UltronRules.BOUND_SIGN - 9) aim = target.position();
			face(aim.add(0, 1.2, 0));
			if (clock % 3 == 0) UltronDrone.ring(level, aim, UltronRules.LANDS, 1 - clock / (double) UltronRules.BOUND_SIGN);
			if (clock < UltronRules.BOUND_SIGN) return;
			from = position();
			act(BOUND);
			clock = 0;
			playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.4f, 0.6f);
			return;
		}
		double t = Math.min(1, clock / (double) UltronRules.BOUND_LASTS);
		Vec3 at = from.lerp(aim, t).add(0, 4.4 * 4 * t * (1 - t) * 0.8, 0);
		if (clock % 3 == 0) UltronDrone.ring(level, aim, UltronRules.LANDS, 0);
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at).deflate(0.1)) || t >= 1) teleportTo(at.x, at.y, at.z);
		if (t < 1) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), UltronRules.LANDS, UltronRules.BOUND, 1, e -> { });
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.4, getZ(), 4, 1.2, 0.2, 1.2, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 14, 1.6, 0.1, 1.6, 0.01);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.3f, 0.7f);
		end();
	}

	// ------------------------------------------------------------------------------------------------ from one body to the other

	/** The drone he had fled into fell. */
	void caught() {
		caught = true;
	}

	/** While his mind is in a drone this body is only metal. It never takes longer than {@link UltronRules#AWAY}, whatever became of the drone. */
	@Override
	protected boolean absent(ServerLevel level) {
		if (!second || isVibranium()) return false;
		if (away == 0) flee(level);
		act(HUSK);
		getNavigation().stop();
		away++;
		bar.setProgress(Math.clamp(1 - away / (float) UltronRules.AWAY, 0f, 1f));
		if (caught || away >= UltronRules.AWAY) comeBack(level);
		return true;
	}

	private void flee(ServerLevel level) {
		Vec3 at = Garrison.spot(level, position(), 5, 10, 40);
		UltronDrone drone = UltronEntities.ULTRON_SENTINEL.create(level, EntitySpawnReason.EVENT);
		if (drone != null) {
			Vec3 there = at == null ? position() : at;
			drone.snapTo(there.x, there.y, there.z, random.nextFloat() * 360, 0);
			drone.carry(getUUID());
			drone.station(base(), hasHome() ? getHomePosition() : blockPosition(), 16);
			if (enlisted) Uprisings.enlist(level, drone, false);
			level.addFreshEntity(drone);
			host = drone.getUUID();
			// The way it went, for whoever was looking at him.
			Vec3 way = there.subtract(position());
			for (int i = 0; i <= 20; i++) level.sendParticles(new DustParticleOptions(LIGHT, 1.8f), true, true, getX() + way.x * i / 20, getY() + 1.3 + way.y * i / 20 + Math.sin(Math.PI * i / 20), getZ() + way.z * i / 20, 3, 0.08, 0.08, 0.08, 0);
		}
		playSound(SoundEvents.BEACON_DEACTIVATE, 1.6f, 0.6f);
	}

	private void comeBack(ServerLevel level) {
		if (host != null && level.getEntity(host) instanceof UltronDrone drone && drone.isAlive()) {
			level.sendParticles(new DustParticleOptions(LIGHT, 1.8f), drone.getX(), drone.getY() + 1, drone.getZ(), 40, 0.4, 0.8, 0.4, 0);
			drone.discard();
		}
		host = null;
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 3, 0.5, 0.5, 0.5, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.5, 0.8, 0.5, 0.03);
		entityData.set(VIBRANIUM, true);
		setHealth((float) (getMaxHealth() * UltronRules.returnsWith(caught)));
		Vec3 home = hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
		Vec3 to = Garrison.spot(level, home, 0, 4, 20);
		to = (to == null ? home : to).add(0, 10, 0);
		if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(to))) teleportTo(to.x, to.y, to.z);
		String key = caught ? "alert.mcu.ultron_caught" : "alert.mcu.ultron_back";
		Alerts.around(level, position(), ARENA + 14, new Alert(Component.translatable(key), Component.translatable(key + ".text"), LIGHT, SoundEvents.WITHER_SPAWN, 90));
		awaken();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (action() == SWEEP && isAlive()) beam.accept(this, actionTime() > UltronRules.SWEEP_SIGN);
			return;
		}
		if (action() == AWAKEN && !onGround()) {
			// On his thrusters, slowly: everybody has the time to see him come.
			setDeltaMovement(0, Math.max(getDeltaMovement().y, -0.24), 0);
			fallDistance = 0;
			if (tickCount % 2 == 0) ((ServerLevel) level()).sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 3, 0.15, 0, 0.15, 0.02);
		}
		if (enlisted && tickCount % 20 == 1 && !isDeadOrDying() && !Uprisings.isEnlisted((ServerLevel) level(), getUUID())) discard();
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (second && !isVibranium() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	/** A body without a mind is not a target for the eyes of those who aim by themselves. */
	@Override
	public boolean canBeSeenAsEnemy() {
		return !isEmpty() && super.canBeSeenAsEnemy();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (isDeadOrDying() && enlisted && level() instanceof ServerLevel level) Uprisings.beaten(level, getUUID());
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
		return isVibranium() ? 0.6f : 0.8f;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.putBoolean("vibranium", isVibranium());
		output.putInt("away", away);
		output.putBoolean("caught", caught);
		output.storeNullable("host", UUIDUtil.CODEC, host);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		entityData.set(VIBRANIUM, input.getBooleanOr("vibranium", false));
		away = input.getIntOr("away", 0);
		caught = input.getBooleanOr("caught", false);
		host = input.read("host", UUIDUtil.CODEC).orElse(null);
		if (isVibranium()) second = true; // he may have come back with more than half
	}
}
