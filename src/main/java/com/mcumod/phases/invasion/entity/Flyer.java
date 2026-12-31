package com.mcumod.phases.invasion.entity;

import com.mcumod.phases.phase2.stone.MindControl;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What flies over the city. It keeps above what stands there by looking at the height of the land: walls do not stop it, it never goes near one. */
public abstract class Flyer extends PathfinderMob implements Enemy, Invader {

	/** What the body shows. The numbers only travel, they are not saved. */
	public static final int NONE = 0, WARN = 1, STRIKE = 2;
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Flyer.class, EntityDataSerializers.INT);
	/** Not further than that from where it began: an army does not leave its hole. */
	private static final double LEASH = 90;

	private int since;
	private BlockPos home;
	private boolean enlisted;
	/** Where it goes, a tick. */
	protected Vec3 way = Vec3.ZERO;

	protected Flyer(EntityType<? extends Flyer> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, NONE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (ACTION.equals(data)) since = tickCount;
	}

	public int action() {
		return entityData.get(ACTION);
	}

	public int actionTime() {
		return tickCount - since;
	}

	protected void act(int action) {
		if (action() == action) return;
		entityData.set(ACTION, action);
		since = tickCount;
	}

	@Override
	protected void registerGoals() {
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (Invader.isOne(other)) return MindControl.masterOf(this) == null && (!(other instanceof LivingEntity one) || MindControl.masterOf(one) == null);
		return super.considersEntityAsAlly(other);
	}

	// ------------------------------------------------------------------------------------------------ in the air

	protected Vec3 home() {
		if (home == null) home = blockPosition();
		return Vec3.atBottomCenterOf(home);
	}

	protected void home(BlockPos home) {
		this.home = home;
	}

	/** One step towards that place, and never through the roofs. @param clear blocks kept under it */
	protected void flyTo(Vec3 to, double speed, double turn, double clear) {
		Vec3 centre = home();
		if (Math.hypot(getX() - centre.x, getZ() - centre.z) > LEASH) to = new Vec3(centre.x, to.y, centre.z);
		way = Flight.steer(way, to.subtract(position()), speed, turn);
		Vec3 next = step(way, speed, clear);
		if (!((ServerLevel) level()).isPositionEntityTicking(BlockPos.containing(next))) {
			// The edge of the land that lives: turn round, or it would hang there.
			way = Flight.steer(way, centre.subtract(position()), speed, Math.PI);
			next = step(new Vec3(way.x, 0, way.z), speed, clear);
		}
		setPos(next.x, next.y, next.z);
		setYRot(Flight.yaw(way));
		setXRot(Flight.pitch(way));
		yBodyRot = yHeadRot = getYRot();
	}

	/** Where that way takes it in a tick, above what stands there. */
	protected Vec3 step(Vec3 way, double speed, double clear) {
		Vec3 next = position().add(way);
		double floor = Math.max(ground(next), ground(next.add(way.scale(5)))) + clear;
		return next.y < floor ? new Vec3(next.x, Math.min(floor, next.y + climb(speed)), next.z) : next;
	}

	protected static double climb(double speed) {
		return speed * 0.9 + 0.15;
	}

	protected double ground(Vec3 at) {
		return level().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
	}

	@Override
	public void travel(Vec3 input) {
		// flyTo does
	}

	@Override
	public void tick() {
		noPhysics = true;
		super.tick();
		if (!isRemoved()) rollCall(this);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 300 * 300;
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
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("enlisted", enlisted);
		output.storeNullable("home", BlockPos.CODEC, home);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enlisted = input.getBooleanOr("enlisted", false);
		home = input.read("home", BlockPos.CODEC).orElse(null);
	}
}
