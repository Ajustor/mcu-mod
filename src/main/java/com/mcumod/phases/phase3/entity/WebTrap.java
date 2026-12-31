package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderGadgets;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A web strung between two walls: whoever goes through it and is not a friend of its owner is held there, and it goes on waiting for the next.
 * It breaks no block, what is as big as a room tears it, and it is never saved. Its yaw is the way from one wall to the other.
 */
public class WebTrap extends Entity {

	public static final int LIFE = 600, MOST = 2;
	public static final double WIDEST = 8, HEIGHT = 2.6;
	private static final double AIM = 20, NARROWEST = 1;
	private static final int HOLDS = 70, FREED = 40;
	private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(WebTrap.class, EntityDataSerializers.FLOAT);
	/** Somebody has just run into it. */
	private static final byte SHAKES = 60;

	private UUID owner;
	/** Until when each one it caught may still go through: held, then with time to get out. */
	private final Map<Entity, Long> caught = new WeakHashMap<>();
	private int shook = -100;

	public WebTrap(EntityType<? extends WebTrap> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Where that player looks, between the two walls that are there, or null. Across the view rather than along it. */
	public static WebTrap between(ServerPlayer player, ServerLevel level) {
		Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
		Vec3 aimed = Combat.lookEnd(player, AIM).subtract(player.getLookAngle().scale(0.4));
		Vec3 floor = hit(level, player, aimed.add(0, 0.2, 0), new Vec3(0, -4, 0));
		if (floor == null) return null;
		Vec3 middle = floor.add(0, 1, 0);
		for (int turn : new int[]{90, 60, 120, 30, 150, 0}) {
			Vec3 along = way.yRot(turn * Mth.DEG_TO_RAD);
			Vec3 a = hit(level, player, middle, along.scale(-WIDEST)), b = hit(level, player, middle, along.scale(WIDEST));
			if (a == null || b == null || a.distanceTo(b) > WIDEST || a.distanceTo(b) < NARROWEST) continue;
			WebTrap trap = new WebTrap(Phase3Entities.WEB_TRAP, level);
			Vec3 at = a.lerp(b, 0.5).with(net.minecraft.core.Direction.Axis.Y, floor.y);
			trap.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-along.x, along.z)), 0);
			trap.entityData.set(WIDTH, (float) a.distanceTo(b));
			trap.owner = player.getUUID();
			return trap;
		}
		return null;
	}

	private static Vec3 hit(ServerLevel level, ServerPlayer player, Vec3 from, Vec3 way) {
		BlockHitResult hit = level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK && !hit.isInside() ? hit.getLocation() : null;
	}

	/** Makes room for one more: the oldest go. */
	public static void limit(ServerPlayer player, ServerLevel level) {
		List<WebTrap> own = level.getEntities(Phase3Entities.WEB_TRAP, trap -> player.getUUID().equals(trap.owner)).stream().map(trap -> (WebTrap) trap).sorted(Comparator.comparingInt((WebTrap trap) -> -trap.tickCount)).toList();
		for (int i = 0; i <= own.size() - MOST; i++) own.get(i).tear(level);
	}

	/** Without its owner that world may no longer tick, and the web would be there when he comes back. */
	public static void forsaken(ServerPlayer player, ServerLevel level) {
		for (WebTrap trap : level.getEntities(Phase3Entities.WEB_TRAP, trap -> player.getUUID().equals(trap.owner))) trap.tear(level);
	}

	public float width() {
		return entityData.get(WIDTH);
	}

	/** From one wall to the other. */
	public Vec3 along() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	/** Ticks since somebody ran into it. */
	public int sinceShaken() {
		return tickCount - shook;
	}

	@Override
	public void handleEntityEvent(byte event) {
		if (event == SHAKES) shook = tickCount;
		else super.handleEntityEvent(event);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		boolean owned = level.getEntity(owner) instanceof ServerPlayer by && by.isAlive() && SpiderAbilities.armed(by) && HeroPowers.rank(by, SpiderTactics.TRAP.path()) > 0;
		if (!owned || tickCount > LIFE || !hangs(level)) {
			tear(level);
			return;
		}
		ServerPlayer player = (ServerPlayer) level.getEntity(owner);
		for (LivingEntity e : Combat.around(player, near())) {
			touches(level, player, e, new Vec3(e.xo, e.yo, e.zo));
			if (isRemoved()) return;
		}
	}

	/** A step of a player, wherever the tick takes them afterwards. */
	public static void crossed(ServerPlayer walker, Vec3 way) {
		ServerLevel level = walker.level();
		for (WebTrap trap : level.getEntities(Phase3Entities.WEB_TRAP, walker.getBoundingBox().inflate(WIDEST, HEIGHT, WIDEST), trap -> !trap.isRemoved())) {
			if (level.getEntity(trap.owner) instanceof ServerPlayer by && by.isAlive() && trap.near().intersects(walker.getBoundingBox()) && Combat.canHit(by, walker)) trap.touches(level, by, walker, walker.position().subtract(way));
		}
	}

	private AABB near() {
		return AABB.ofSize(position().add(0, HEIGHT / 2, 0), width() + 4, HEIGHT, width() + 4);
	}

	/** @param from where they were before */
	private void touches(ServerLevel level, ServerPlayer player, LivingEntity e, Vec3 from) {
		Vec3 along = along(), across = new Vec3(-along.z, 0, along.x);
		double side = e.position().subtract(position()).dot(across), before = from.subtract(position()).dot(across);
		boolean through = side > 0 != before > 0 && Math.abs(side - before) < 4;
		if (Math.abs(side) > 0.25 + e.getBbWidth() / 2 && !through) return;
		if (Math.abs(e.position().subtract(position()).dot(along)) > width() / 2 + e.getBbWidth() / 2 || caught.getOrDefault(e, 0L) > level.getGameTime()) return;
		if (Combat.isMassive(e)) {
			tear(level);
			return;
		}
		// Going fast it would be on the other side already.
		if (through) e.teleportTo(e.getX() - across.x * side, e.getY(), e.getZ() - across.z * side);
		else if (e instanceof ServerPlayer) e.teleportTo(e.getX(), e.getY(), e.getZ()); // the steps his game has already taken beyond it do not count
		int ticks = SpiderGadgets.hold(e instanceof Player, HOLDS);
		SpiderAbilities.bind(player, e, ticks);
		e.syncVelocity = true;
		caught.put(e, level.getGameTime() + ticks + FREED);
		level.broadcastEntityEvent(this, SHAKES);
		level.sendParticles(ParticleTypes.ITEM_COBWEB, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 30, 0.4, 0.5, 0.4, 0.05);
		level.playSound(null, e.blockPosition(), SoundEvents.COBWEB_PLACE, SoundSource.PLAYERS, 1, 0.7f);
	}

	/** Both walls are still there. */
	private boolean hangs(ServerLevel level) {
		Vec3 half = along().scale(width() / 2), middle = position().add(0, 1, 0);
		return !level.noCollision(AABB.ofSize(middle.add(half), 0.3, 0.3, 0.3)) && !level.noCollision(AABB.ofSize(middle.subtract(half), 0.3, 0.3, 0.3));
	}

	private void tear(ServerLevel level) {
		Vec3 along = along().scale(width() / 4);
		level.sendParticles(ParticleTypes.ITEM_COBWEB, getX(), getY() + HEIGHT / 2, getZ(), 40, 0.1 + Math.abs(along.x), HEIGHT / 4, 0.1 + Math.abs(along.z), 0.02);
		level.playSound(null, blockPosition(), SoundEvents.COBWEB_BREAK, SoundSource.PLAYERS, 0.8f, 1.1f);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(WIDTH, 4f);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
