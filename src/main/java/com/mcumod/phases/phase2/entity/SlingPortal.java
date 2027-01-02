package com.mcumod.phases.phase2.entity;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.core.portal.PortalSight;
import com.mcumod.core.portal.Tilt;
import com.mcumod.phases.phase3.space.Benatar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One end of a sling ring portal. Crossing logic only: how it looks is the client's business.
 * <p>
 * Anything crossing the disc from its front (players, mobs, arrows, thrown weapons) leaves by the other end with its
 * momentum turned accordingly. Both ends keep the chunks around them loaded, so there is nothing to wait for.
 * Portals are never saved: a restart closes them.
 */
public class SlingPortal extends Entity {

	public static final double RADIUS = 1.35;
	public static final int LIFETIME = 600;
	private static final double WATCH = 5;
	/** How far from the middle of the ring someone going through may be, their speed included. */
	private static final double REACH = 7;
	/** How far from a walled up ring one may come out. */
	private static final int GAP = 5;
	private static final EntityDataAccessor<Optional<GlobalPos>> EXIT =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.OPTIONAL_GLOBAL_POS);
	private static final EntityDataAccessor<Float> EXIT_YAW =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> YAW =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.FLOAT);

	private static final EntityDataAccessor<Float> PITCH =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EXIT_PITCH =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.FLOAT);
	/** How far above the bottom of its block the other end is. */
	private static final EntityDataAccessor<Float> EXIT_LIFT =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.FLOAT);
	/** Middle of the ring above the entity: just over the ground, or low enough for the entity not to be all inside a ceiling. */
	private static final double ON_GROUND = 0.08, OVERHEAD = 1;

	/** Its ring is drawn: things may go through, and whoever comes across it later finds it so. */
	private static final EntityDataAccessor<Boolean> FORMED =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.BOOLEAN);
	private static final int FORMING = 12;
	/** What its edge is made of. */
	public enum Look {
		/** Of the sling ring. */
		SPARKS,
		/** Opened by the Space Stone: blue smoke. */
		SMOKE,
		/** To another universe: cold lights. */
		RIFT
	}

	private static final EntityDataAccessor<Integer> LOOK =
			SynchedEntityData.defineId(SlingPortal.class, EntityDataSerializers.INT);

	/** Open pair of each sorcerer: opening another one closes it. */
	private static final Map<UUID, SlingPortal> OPEN = new ConcurrentHashMap<>();

	private UUID owner;
	private SlingPortal partner;
	/** A machine keeps it open: no time takes it away. */
	private boolean held;
	private Map<Integer, Vec3> lastSeen = new HashMap<>();
	/** Came out of the ground here and still stand there: they must not fall back in. */
	private final Set<Integer> resting = new HashSet<>();

	/** One end to open. Its yaw is the direction one walks out, or faces when coming out of a flat one. */
	public record End(ServerLevel level, Vec3 at, float yaw, Tilt tilt) {

		/** @param middle where the middle of the ring goes */
		public static End flat(ServerLevel level, Vec3 middle, float yaw, Tilt tilt) {
			return new End(level, middle.subtract(0, offset(tilt.pitch), 0), yaw, tilt);
		}
	}

	public SlingPortal(EntityType<? extends SlingPortal> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	private static double offset(float pitch) {
		return pitch == 0 ? RADIUS : pitch < 0 ? ON_GROUND : OVERHEAD;
	}

	/** Opens both ends, upright. Yaws are the directions one walks out of each end. */
	public static void open(UUID owner, ServerLevel levelA, BlockPos a, float yawA, ServerLevel levelB, BlockPos b, float yawB) {
		open(owner, new End(levelA, Vec3.atBottomCenterOf(a), yawA, Tilt.UPRIGHT), new End(levelB, Vec3.atBottomCenterOf(b), yawB, Tilt.UPRIGHT));
	}

	public static void open(UUID owner, Look look, ServerLevel levelA, BlockPos a, float yawA, ServerLevel levelB, BlockPos b, float yawB) {
		open(owner, new End(levelA, Vec3.atBottomCenterOf(a), yawA, Tilt.UPRIGHT), new End(levelB, Vec3.atBottomCenterOf(b), yawB, Tilt.UPRIGHT), look);
	}

	public static void open(UUID owner, End a, End b) {
		open(owner, a, b, Look.SPARKS);
	}

	public static void open(UUID owner, End a, End b, Look look) {
		if (b.tilt() != a.tilt().opposite()) throw new IllegalArgumentException(a.tilt() + " does not go with " + b.tilt());
		close(owner);
		SlingPortal first = create(owner, a);
		SlingPortal second = create(owner, b);
		first.entityData.set(LOOK, look.ordinal());
		second.entityData.set(LOOK, look.ordinal());
		first.link(second);
		second.link(first);
		first.keepLoaded();
		second.keepLoaded();
		a.level().addFreshEntity(first);
		b.level().addFreshEntity(second);
		OPEN.put(owner, first);
	}

	/** Open until somebody closes it. */
	public static void hold(UUID owner) {
		SlingPortal open = OPEN.get(owner);
		if (open != null) open.held = open.partner.held = true;
	}

	public static boolean isOpen(UUID owner) {
		SlingPortal open = OPEN.get(owner);
		return open != null && !open.isRemoved();
	}

	public static boolean close(UUID owner) {
		SlingPortal open = OPEN.remove(owner);
		if (open == null || open.isRemoved()) return false;
		open.closeBoth();
		return true;
	}

	/** Closes the sorcerer's portal if they stand near one of its ends. */
	public static boolean closeNear(ServerPlayer player, double distance) {
		SlingPortal open = OPEN.get(player.getUUID());
		if (open == null || open.isRemoved()) return false;
		for (SlingPortal end : new SlingPortal[]{open, open.partner}) {
			if (end.level() == player.level() && end.distanceToSqr(player) < distance * distance) return close(player.getUUID());
		}
		return false;
	}

	/** Whether that block is within {@code range} of the player's eye by way of an open portal in front of them. */
	public static boolean reaches(Player player, BlockPos pos, double range) {
		Vec3 eye = player.getEyePosition();
		AABB block = new AABB(pos);
		for (SlingPortal portal : player.level().getEntitiesOfClass(SlingPortal.class, AABB.ofSize(eye, 1, 1, 1).inflate(range + RADIUS))) {
			GlobalPos exit = portal.exit().orElse(null);
			if (exit == null || !portal.isFormed() || !exit.dimension().equals(player.level().dimension())) continue;
			PortalFrame here = portal.frame(), there = portal.exitFrame().orElseThrow();
			if (here.side(eye) > 0 && there.side(block.getCenter()) > -1 && block.distanceToSqr(here.map(eye, there)) < range * range) return true;
		}
		return false;
	}

	/** Far ends, in the player's own dimension, of the portals around them. */
	public static List<Vec3> exitsNear(ServerPlayer player, double distance) {
		List<Vec3> exits = new ArrayList<>();
		for (SlingPortal open : OPEN.values()) {
			if (open.isRemoved() || open.partner == null || open.level() != player.level() || open.partner.level() != player.level()) continue;
			for (SlingPortal end : new SlingPortal[]{open, open.partner}) {
				if (end.distanceToSqr(player) < distance * distance) exits.add(end.partner.position());
			}
		}
		return List.copyOf(exits);
	}

	/** Far ends of the portals around the player that lie in other dimensions. */
	public static Map<ServerLevel, List<Vec3>> exitsElsewhere(ServerPlayer player, double distance) {
		Map<ServerLevel, List<Vec3>> exits = new HashMap<>();
		for (SlingPortal open : OPEN.values()) {
			if (open.isRemoved() || open.partner == null || open.level() == open.partner.level()) continue;
			for (SlingPortal end : new SlingPortal[]{open, open.partner}) {
				if (end.level() != player.level() || end.distanceToSqr(player) >= distance * distance) continue;
				exits.computeIfAbsent((ServerLevel) end.partner.level(), level -> new ArrayList<>()).add(end.partner.position());
			}
		}
		return exits;
	}

	public static boolean isAnyOpen() {
		return !OPEN.isEmpty();
	}

	/** How far the nearest end is that a player may be looking out of, being within {@code distance} of the other one; squared. */
	public static double nearestEyeSqr(Level level, Vec3 from, double distance) {
		double best = Double.MAX_VALUE;
		for (SlingPortal open : OPEN.values()) {
			for (SlingPortal end : new SlingPortal[]{open, open.partner}) {
				if (end == null || end.isRemoved() || end.partner == null || end.level() != level) continue;
				double away = end.distanceToSqr(from);
				if (away < best && end.partner.level().hasNearbyAlivePlayer(end.partner.getX(), end.partner.getY(), end.partner.getZ(), distance)) best = away;
			}
		}
		return best;
	}

	/** Forgets portals of a stopped server (single player: another world may be opened next). */
	public static void clear(MinecraftServer server) {
		OPEN.clear();
	}

	private static SlingPortal create(UUID owner, End end) {
		SlingPortal portal = new SlingPortal(Phase2Entities.SLING_PORTAL, end.level());
		portal.owner = owner;
		portal.snapTo(end.at());
		portal.entityData.set(YAW, end.yaw());
		portal.entityData.set(PITCH, end.tilt().pitch);
		return portal;
	}

	private void link(SlingPortal other) {
		partner = other;
		entityData.set(EXIT, Optional.of(GlobalPos.of(other.level().dimension(), other.blockPosition())));
		entityData.set(EXIT_YAW, other.entityData.get(YAW));
		entityData.set(EXIT_PITCH, other.entityData.get(PITCH));
		entityData.set(EXIT_LIFT, (float) (other.getY() - other.blockPosition().getY()));
	}

	public PortalFrame frame() {
		float pitch = entityData.get(PITCH);
		return new PortalFrame(position().add(0, offset(pitch), 0), entityData.get(YAW), pitch, RADIUS);
	}

	/** The other end, known by the client too (view through the portal). */
	public Optional<PortalFrame> exitFrame() {
		return entityData.get(EXIT).map(at -> new PortalFrame(
				Vec3.atBottomCenterOf(at.pos()).add(0, entityData.get(EXIT_LIFT) + offset(entityData.get(EXIT_PITCH)), 0),
				entityData.get(EXIT_YAW), entityData.get(EXIT_PITCH), RADIUS));
	}

	/**
	 * Where an entity standing at {@code feet} comes out: never lower than the foot of the exit. Out of a flat one, standing
	 * on it, or right under it with only the top ({@code eye} above the feet) still to come.
	 */
	public static Vec3 arrival(Vec3 feet, double eye, PortalFrame here, PortalFrame there) {
		Vec3 out = here.map(feet, there);
		if (!there.isUpright()) return new Vec3(out.x, there.center().y - (there.facesUp() ? ON_GROUND - 0.001 : eye + 0.06), out.z);
		return new Vec3(out.x, Math.max(out.y, there.center().y - RADIUS), out.z);
	}

	public boolean isSmoke() {
		return look() == Look.SMOKE;
	}

	public Look look() {
		return Look.values()[Math.clamp(entityData.get(LOOK), 0, Look.values().length - 1)];
	}

	public boolean isFormed() {
		return entityData.get(FORMED);
	}

	public Optional<GlobalPos> exit() {
		return entityData.get(EXIT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(EXIT, Optional.empty());
		builder.define(EXIT_YAW, 0f);
		builder.define(YAW, 0f);
		builder.define(PITCH, 0f);
		builder.define(EXIT_PITCH, 0f);
		builder.define(EXIT_LIFT, 0f);
		builder.define(FORMED, false);
		builder.define(LOOK, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			if (isSmoke()) smoulder();
			return;
		}
		if (tickCount > LIFETIME && !held || partner == null || partner.isRemoved()) {
			closeBoth();
			return;
		}
		if (tickCount % 100 == 0) keepLoaded();
		if (tickCount % 40 == 1) {
			level.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5f, 1.8f);
		}
		if (tickCount == FORMING) entityData.set(FORMED, true);
		if (isFormed()) carry(level);
	}

	/** Smoke rolling off the edge. Client only. */
	private void smoulder() {
		PortalFrame ring = frame();
		for (int i = 0; i < 5; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = RADIUS * (0.9 + random.nextDouble() * 0.25);
			Vec3 out = ring.right().scale(Math.cos(a)).add(ring.up().scale(Math.sin(a)));
			Vec3 at = ring.center().add(out.scale(r)).add(ring.normal().scale(random.nextGaussian() * 0.08));
			level().addParticle(new DustColorTransitionOptions(i == 0 ? 0xA8DCFF : 0x2E6BFF, 0x0A1440, 1.1f + random.nextFloat()), at.x, at.y, at.z, out.x * 0.05, 0.02, out.z * 0.05);
		}
	}

	private void carry(ServerLevel level) {
		PortalFrame here = frame();
		resting.removeIf(id -> !(level.getEntity(id) instanceof Entity e) || !here.above(e.position(), RADIUS));
		Map<Integer, Vec3> seen = new HashMap<>();
		for (Entity entity : level.getEntities(this, getBoundingBox().inflate(WATCH), e -> e.isAlive() && !e.isPassenger() && !(e instanceof SlingPortal) && !(e instanceof Benatar) && !stepsThrough(e))) {
			Vec3 now = middle(entity, entity.position());
			Vec3 before = lastSeen.getOrDefault(entity.getId(), middle(entity, entity.oldPosition()));
			boolean sinks = (entity instanceof LivingEntity || entity instanceof ItemEntity) && here.touches(entity.position()) && !resting.contains(entity.getId());
			if (sinks || here.crossed(before, now)) {
				PortalFrame there = partner.frame();
				Vec3 to = there.isUpright() ? here.map(entity.position(), there) : arrival(entity.position(), entity.getBbHeight(), here, there);
				if (entity instanceof LivingEntity) to = partner.free(entity, to);
				if (to != null) send(entity, here, to); // else walled up on the other side: they stay
			}
			else seen.put(entity.getId(), now);
		}
		lastSeen = seen;
	}

	/** Players on foot cross by themselves, in the very frame their eye does ({@link #stepThrough}). */
	private boolean stepsThrough(Entity entity) {
		return entity instanceof ServerPlayer && !entity.isVehicle();
	}

	/**
	 * A player's game says it went through this end and now stands at {@code to}. Refused, they are put back where the
	 * server knows them.
	 */
	public static void stepThrough(ServerPlayer player, int portalId, Vec3 to, float yaw, float pitch) {
		if (player.level().getEntity(portalId) instanceof SlingPortal portal && portal.allows(player, to)) {
			if (portal.partner.level() != player.level()) {
				portal.send(player, portal.frame(), portal.partner.free(player, to));
				return;
			}
			Vec3 free = portal.partner.free(player, to);
			player.absSnapTo(free.x, free.y, free.z, yaw, pitch);
			player.connection.resetPosition();
			if (free != to) player.connection.teleport(free.x, free.y, free.z, yaw, pitch);
			PortalSight.refresh(player);
			player.level().getChunkSource().move(player);
			player.resetFallDistance();
			player.level().playSound(player, to.x, to.y, to.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4f, 1.6f);
			return;
		}
		if (player.level().getEntity(portalId) instanceof SlingPortal portal && portal.partner != null && !portal.partner.isRemoved()
				&& portal.partner.free(player, portal.partner.position()) == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.portal_blocked"));
		}
		player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
	}

	private boolean allows(ServerPlayer player, Vec3 to) {
		if (partner == null || partner.isRemoved()) return false;
		if (!player.isAlive() || player.isPassenger() || !Double.isFinite(to.lengthSqr())) return false;
		PortalFrame here = frame(), there = partner.frame();
		return player.position().distanceTo(here.center()) < REACH && to.distanceTo(there.center()) < REACH
				&& here.map(player.position(), there).distanceTo(to) < REACH && (player.noPhysics || partner.free(player, to) != null);
	}

	/** Where someone coming out at {@code to} fits: there, or in front of the ring if something is in the way. Null if nowhere. */
	private Vec3 free(Entity player, Vec3 to) {
		if (player.noPhysics || fits(player, to)) return to;
		PortalFrame frame = frame();
		Vec3 out = frame.normal(), side = new Vec3(-out.z, 0, out.x);
		Vec3 best = null;
		if (!frame.isUpright()) {
			double from = frame.facesUp() ? getY() : frame.center().y - player.getBbHeight() - 0.06;
			for (double away : new double[]{0, 0.5, 1, 1.5}) for (double x : new double[]{0, -0.5, 0.5, -1, 1}) for (double z : new double[]{0, -0.5, 0.5, -1, 1}) {
				Vec3 at = new Vec3(getX() + x, from + out.y * away, getZ() + z);
				if ((best == null || at.distanceToSqr(to) < best.distanceToSqr(to)) && fits(player, at)) best = at;
			}
		}
		else for (double up : new double[]{0, 0.5, 1}) for (double ahead : new double[]{0.4, 0.8, 1.2, 0.1}) for (double aside : new double[]{0, -0.5, 0.5, -1, 1}) {
			Vec3 at = position().add(out.scale(ahead)).add(side.scale(aside)).add(0, up, 0);
			if ((best == null || at.distanceToSqr(to) < best.distanceToSqr(to)) && fits(player, at)) best = at;
		}
		if (best != null) return best;
		// The ring is caught in a wall: the nearest gap.
		for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-GAP, -GAP, -GAP), blockPosition().offset(GAP, GAP, GAP))) {
			Vec3 at = Vec3.atBottomCenterOf(pos);
			if ((best == null || at.distanceToSqr(position()) < best.distanceToSqr(position())) && fits(player, at)
					&& !level().getFluidState(pos).is(FluidTags.LAVA)) best = at;
		}
		return best;
	}

	private boolean fits(Entity player, Vec3 feet) {
		return level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(feet).deflate(0.05));
	}

	private static Vec3 middle(Entity entity, Vec3 position) {
		return position.add(0, Math.min(entity.getBbHeight() / 2, RADIUS), 0);
	}

	private void send(Entity entity, PortalFrame here, Vec3 out) {
		PortalFrame there = partner.frame();
		if (there.isUpright()) {
			double ahead = there.side(out);
			if (ahead < 0.15) out = out.add(there.normal().scale(0.15 - ahead));
			out = new Vec3(out.x, Math.max(out.y, partner.getY()), out.z);
		}
		// Rotation and momentum are sent as changes: the crossing player keeps their own look and speed.
		Entity arrived = entity.teleport(new TeleportTransition((ServerLevel) partner.level(), out, Vec3.ZERO,
				here.turn(there), 0f, Relative.union(Relative.DELTA, Relative.ROTATION), TeleportTransition.DO_NOTHING));
		if (arrived == null) return;
		arrived.resetFallDistance();
		partner.lastSeen.put(arrived.getId(), middle(arrived, out));
		if (there.facesUp()) partner.resting.add(arrived.getId());
		partner.level().playSound(null, out.x, out.y, out.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4f, 1.6f);
	}

	private void keepLoaded() {
		((ServerLevel) level()).getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(blockPosition()), PortalSight.RADIUS + 2);
	}

	private void closeBoth() {
		if (owner != null) OPEN.computeIfPresent(owner, (id, open) -> open == this || open == partner ? null : open);
		for (SlingPortal end : new SlingPortal[]{this, partner}) {
			if (end == null || end.isRemoved()) continue;
			end.level().playSound(null, end.getX(), end.getY(), end.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.2f);
			end.discard();
		}
		McuMod.LOGGER.debug("Sling portal closed after {} ticks", tickCount);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
