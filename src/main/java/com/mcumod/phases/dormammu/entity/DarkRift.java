package com.mcumod.phases.dormammu.entity;

import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Garrison;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A tear in the world one can walk through, with or without the mystic arts. Only players go: into the mirror after Kaecilius, back out
 * of it, or into the Dark Dimension. The one that leads out of the mirror is also what he waits beside.
 */
public class DarkRift extends Entity {

	public enum Kind {
		/** Into the Mirror Dimension, where Kaecilius fled. */
		MIRROR(0xD8E6FF),
		/** Out of it. */
		BACK(0xFFC27A),
		/** Into the Dark Dimension. */
		DARK(0xC04CFF);

		public final int colour;

		Kind(int colour) {
			this.colour = colour;
		}
	}

	/** Ticks it stays: twenty minutes, or two for one that pages can open again. */
	public static final int LONG = 24000, SHORT = 2400;
	/** Of opening and of closing. */
	public static final int OPENS = 20;
	private static final int KEEPS = 24, MEETS = 60;
	/** Between the middles of two of them, so that nobody ever stands in both. */
	private static final double APART = 2.5;
	/** Ticks the land may take to come around who arrives. */
	private static final int ARRIVES = 400;

	private record Arrival(ResourceKey<Level> world, Vec3 at, int tick) {
	}

	private static final Map<ServerPlayer, Arrival> ARRIVED = new WeakHashMap<>();

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(DarkRift.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> CLOSING = SynchedEntityData.defineId(DarkRift.class, EntityDataSerializers.BOOLEAN);

	private int left = SHORT;
	private boolean beaten;
	/** Read from the save: whoever came back near it may have come back into it. */
	private boolean old;
	/** Those who arrived in it: they have to come out of it before it takes them. */
	private final Set<UUID> inside = new HashSet<>();

	public DarkRift(EntityType<? extends DarkRift> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** One of that kind there from now on; the one that is there already stays longer instead. */
	public static DarkRift open(ServerLevel level, Vec3 at, Kind kind, int lasts) {
		DarkRift one = find(level, at, kind, KEEPS);
		if (one != null) {
			one.left = Math.max(one.left, lasts);
			return one;
		}
		at = aside(level, at);
		one = new DarkRift(DormammuEntities.RIFT, level);
		one.entityData.set(KIND, kind.ordinal());
		one.left = lasts;
		one.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(one);
		if (kind == Kind.DARK) DarkDimension.prepare(level.getServer());
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2f, 0.4f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 0.35f, 1.4f);
		return one;
	}

	/** There, or beside it if another one stands there already: of two on the same spot, the older would take everybody. */
	private static Vec3 aside(ServerLevel level, Vec3 at) {
		for (int i = 0; i < 40; i++) {
			Vec3 spot = i == 0 ? at : Garrison.spot(level, at, APART, 7, 1);
			if (spot != null && level.getEntitiesOfClass(DarkRift.class, new AABB(spot, spot).inflate(APART, 3, APART), r -> r.position().subtract(spot).horizontalDistance() < APART).isEmpty()) return spot;
		}
		return at;
	}

	/** That player was just set down there, by something else than walking: a rift they stand in does not take them at once. */
	public static void arrived(ServerPlayer player) {
		ARRIVED.put(player, new Arrival(player.level().dimension(), player.position(), player.tickCount));
	}

	/** The land is still coming when one arrives, and this one with it: it is told where that was, whenever it wakes. */
	private boolean cameInto(ServerPlayer player) {
		Arrival last = ARRIVED.remove(player);
		int since = last == null ? -1 : player.tickCount - last.tick();
		return since >= 0 && since < ARRIVES && last.world() == level().dimension() && holds(player.getDimensions(player.getPose()).makeBoundingBox(last.at()));
	}

	private boolean holds(AABB body) {
		return body.intersects(getBoundingBox().inflate(-0.3, 0, -0.3));
	}

	static DarkRift find(ServerLevel level, Vec3 at, Kind kind, double within) {
		return level.getEntitiesOfClass(DarkRift.class, new AABB(at, at).inflate(within, 40, within), r -> r.kind() == kind && !r.isClosing()).stream().findFirst().orElse(null);
	}

	/** Kaecilius fell near there: nobody waits beside that one any more. */
	static void beaten(ServerLevel level, Vec3 at) {
		DarkRift one = find(level, at, Kind.BACK, 64);
		if (one != null) one.beaten = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
		builder.define(CLOSING, false);
	}

	public Kind kind() {
		return Kind.values()[Math.clamp(entityData.get(KIND), 0, Kind.values().length - 1)];
	}

	public boolean isClosing() {
		return entityData.get(CLOSING);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (--left <= OPENS && !isClosing()) entityData.set(CLOSING, true);
		if (left <= 0) {
			discard();
			return;
		}
		if (tickCount % 3 == 0) level.sendParticles(new DustParticleOptions(kind().colour, 1f), getX(), getY() + 1.5, getZ(), 2, 0.35, 0.8, 0.35, 0);
		if (tickCount % 80 == 10) level.playSound(null, blockPosition(), SoundEvents.PORTAL_AMBIENT, SoundSource.HOSTILE, 0.4f, 0.6f);
		if (kind() == Kind.BACK && !beaten && tickCount % MEETS == MEETS - 1 && level.getDifficulty() != Difficulty.PEACEFUL
				&& level.players().stream().anyMatch(p -> Stories.takesPart(p) && p.distanceTo(this) < 20)) Kaecilius.meet(level, position());
		if (isClosing()) return;
		boolean opening = tickCount < OPENS;
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!Stories.takesPart(player) || !holds(player.getBoundingBox())) continue;
			// In that order: what is known of an arrival serves once.
			boolean stays = cameInto(player) || inside.contains(player.getUUID());
			// Too soon after another passage: taken as soon as that is over, without having to step out and in again.
			if (!stays && (opening || player.isOnPortalCooldown())) continue;
			now.add(player.getUUID());
			if (!stays) take(level, player);
		}
		inside.clear();
		inside.addAll(now);
	}

	private void take(ServerLevel level, ServerPlayer player) {
		if (kind() != Kind.BACK && level.getDifficulty() == Difficulty.PEACEFUL) {
			player.sendOverlayMessage(Component.translatable("message.mcu.rift_peaceful"));
			return;
		}
		player.setPortalCooldown(60);
		switch (kind()) {
			case BACK -> MirrorDimension.exit(player);
			case DARK -> DarkDimension.enter(player);
			case MIRROR -> {
				if (!MirrorDimension.carry(player)) return;
				ServerLevel mirror = player.level();
				Vec3 behind = player.position().subtract(Vec3.directionFromRotation(0, player.getYRot()).scale(3));
				double ground = Footing.at(mirror, behind.x, behind.y, behind.z);
				DarkRift back = open(mirror, new Vec3(behind.x, Double.isNaN(ground) ? player.getY() : ground, behind.z), Kind.BACK, Math.max(left, SHORT));
				// Somebody else may have beaten him before they came.
				if (Stories.needs(player, Goal.deed(Goal.Kind.DEFEAT, "mcu:kaecilius")) && find(mirror, back.position(), Kind.DARK, 48) == null) back.beaten = false;
			}
		}
	}

	/** Stays longer, for whoever still has to go through. */
	public void keep(int ticks) {
		left = Math.max(left, ticks);
	}

	public void close() {
		left = Math.min(left, OPENS);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(KIND, input.getIntOr("kind", 0));
		left = input.getIntOr("left", SHORT);
		beaten = input.getBooleanOr("beaten", false);
		old = true;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("kind", kind().ordinal());
		output.putInt("left", left);
		output.putBoolean("beaten", beaten);
	}
}
