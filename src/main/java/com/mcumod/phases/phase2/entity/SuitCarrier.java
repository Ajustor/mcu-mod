package com.mcumod.phases.phase2.entity;

import com.mcumod.core.abilities.hooks.TrajectorySolver;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Mark V suitcase opening at its owner's feet, or the Mark VII pod (or the bigger one of the
 * Hulkbuster) coming down from the sky. Once open it hands
 * the pieces over one by one ({@link FlyingSuitPiece}), then folds and goes. Like those, it holds the real items and
 * never loses them.
 */
public class SuitCarrier extends Entity {

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);

	private static final int CASE = 0, POD = 1, VERONICA = 2;
	private static final int OPENING = 8, BETWEEN_PIECES = 6, CLOSING = 24, LEAVING = 50;
	private static final int MAX_FLIGHT = 120;
	private static final double SPEED = 1.7;

	private UUID owner;
	private final List<ItemStack> pieces = new ArrayList<>();
	/** Ticks since it landed, or -1. */
	private int landed = -1;
	private int flown;

	public SuitCarrier(EntityType<? extends SuitCarrier> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Brings these pieces to their owner. */
	public static void deliver(ServerLevel level, Player owner, SuitDefinition suit, List<ItemStack> pieces) {
		SuitCarrier carrier = create(level, owner, suit);
		carrier.pieces.addAll(pieces);
		if (carrier.isPod()) {
			Vec3 back = Vec3.directionFromRotation(0f, owner.getYRot() + 25).scale(-22);
			carrier.snapTo(owner.position().add(back).add(0, 42, 0));
			carrier.entityData.set(FLYING, true);
			level.playSound(null, owner.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.8f);
		} else {
			carrier.land(level);
		}
		level.addFreshEntity(carrier);
	}

	/** The pieces are already stored: only shows the case folding, or the pod leaving. */
	public static void takeAway(ServerLevel level, Player owner, SuitDefinition suit) {
		takeAway(level, owner, suit, null);
	}

	/** @param at where the suit stood, or null in front of its owner */
	public static void takeAway(ServerLevel level, Player owner, SuitDefinition suit, Vec3 at) {
		SuitCarrier carrier = create(level, owner, suit);
		if (at != null) carrier.snapTo(at);
		carrier.land(level);
		level.addFreshEntity(carrier);
	}

	/** Everything on its way to a player who changes dimension goes with them. */
	public static void followOwner(Player player, ServerLevel from) {
		for (SuitCarrier carrier : List.copyOf(from.getEntities(Phase2Entities.SUIT_CARRIER, c -> player.getUUID().equals(c.owner)))) carrier.follow(player);
		for (FlyingSuitPiece piece : List.copyOf(from.getEntities(Phase2Entities.FLYING_SUIT_PIECE, p -> true))) piece.follow(player);
	}

	/** Pieces are still on their way to this player. */
	public static boolean isDelivering(Player player) {
		ServerLevel level = (ServerLevel) player.level();
		return !level.getEntities(Phase2Entities.SUIT_CARRIER, c -> player.getUUID().equals(c.owner) && !c.pieces.isEmpty()).isEmpty()
				|| !level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, p -> p.isComingTo(player)).isEmpty();
	}

	private void follow(Player target) {
		ServerLevel there = (ServerLevel) target.level();
		int wait = 5;
		for (ItemStack piece : pieces) {
			FlyingSuitPiece.unpack(there, target, piece, new Vec3(0, 0.4, 0), wait);
			wait += BETWEEN_PIECES;
		}
		pieces.clear();
	}

	private static SuitCarrier create(ServerLevel level, Player owner, SuitDefinition suit) {
		SuitCarrier carrier = new SuitCarrier(Phase2Entities.SUIT_CARRIER, level);
		carrier.owner = owner.getUUID();
		carrier.entityData.set(KIND, suit.equipMode() == SuitEquipMode.POD ? POD : suit.equipMode() == SuitEquipMode.ORBITAL ? VERONICA : CASE);
		carrier.snapTo(carrier.place(owner), owner.getYRot(), 0f);
		return carrier;
	}

	/** In front of the owner, as far as walls allow. */
	private Vec3 place(Player player) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		for (double d = isVeronica() ? 2.8 : isPod() ? 2.2 : 1.3; d > 0.4; d -= 0.3) {
			Vec3 at = player.position().add(ahead.scale(d));
			if (player.level().noCollision(player, player.getBoundingBox().move(ahead.scale(d)))) return at;
		}
		return player.position();
	}

	private void land(ServerLevel level) {
		landed = 0;
		entityData.set(FLYING, false);
		setDeltaMovement(Vec3.ZERO);
		level.playSound(null, blockPosition(), isPod() ? SoundEvents.ANVIL_LAND : SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, isPod() ? 0.7f : 1.2f);
	}

	public boolean isPod() {
		return entityData.get(KIND) != CASE;
	}

	/** The bigger pod, with the Hulkbuster in it. */
	public boolean isVeronica() {
		return entityData.get(KIND) == VERONICA;
	}

	public boolean isOpen() {
		return entityData.get(OPEN);
	}

	public boolean isFlying() {
		return entityData.get(FLYING);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, CASE);
		builder.define(OPEN, false);
		builder.define(FLYING, false);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			if (isFlying()) {
				for (int i = 0; i < 4; i++) {
					level().addParticle(i == 0 ? ParticleTypes.CLOUD : ParticleTypes.FLAME, getRandomX(0.4), getY(), getRandomZ(0.4), 0, -0.25, 0);
				}
			}
			return;
		}
		Player target = owner == null ? null : level.getPlayerInAnyDimension(owner);
		if (!pieces.isEmpty()) {
			if (target == null) return; // disconnected: waits here for its owner
			if (!target.isAlive()) {
				pieces.forEach(piece -> spawnAtLocation(level, piece));
				pieces.clear();
			} else if (target.level() != level) {
				follow(target);
			}
		}
		if (landed < 0) approach(level, target);
		else standing(level, target);
	}

	private void approach(ServerLevel level, Player target) {
		if (target == null || pieces.isEmpty()) {
			land(level);
			return;
		}
		Vec3 goal = place(target);
		Vec3 velocity = TrajectorySolver.homing(position(), goal, SPEED);
		// Brakes over the last blocks: it lands, it does not crash.
		double left = position().distanceTo(goal);
		if (left < 9) velocity = velocity.scale(Math.max(0.12, left / 9));
		setDeltaMovement(velocity);
		setPos(position().add(velocity));
		if (flown % 5 == 0) level.playSound(null, blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8f, 0.5f);
		if (left < 0.35 || ++flown > MAX_FLIGHT) {
			setPos(goal);
			setYRot(target.getYRot());
			land(level);
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 24, 0.8, 0.05, 0.8, 0.06);
		}
	}

	private void standing(ServerLevel level, Player target) {
		landed++;
		int close = OPENING + BETWEEN_PIECES * 4 + CLOSING;
		if (landed == OPENING) {
			entityData.set(OPEN, true);
			level.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 1.5f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 14, 0.3, 0.4, 0.3, 0.05);
		} else if (landed > OPENING && (landed - OPENING) % BETWEEN_PIECES == 0 && !pieces.isEmpty() && target != null) {
			release(level, target);
		} else if (landed >= close && pieces.isEmpty()) {
			if (landed == close) {
				entityData.set(OPEN, false);
				entityData.set(FLYING, isPod());
				level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.8f, 1.5f);
			}
			if (!isPod()) {
				if (landed > close + 6) discard();
				return;
			}
			setDeltaMovement(0, Math.min(1.6, (landed - close) * 0.06), 0);
			setPos(position().add(getDeltaMovement()));
			if (landed > close + LEAVING) discard();
		}
	}

	/** Boots first, helmet last. */
	private void release(ServerLevel level, Player target) {
		ItemStack piece = pieces.removeFirst();
		if (isPod()) { // out of one half, then out of the other
			Vec3 aside = Vec3.directionFromRotation(0f, getYRot() + (pieces.size() % 2 == 0 ? 90 : -90));
			FlyingSuitPiece.launch(level, target, piece, position().add(aside.scale(isVeronica() ? -0.72 : -0.5)).add(0, 1.5 - pieces.size() * 0.3, 0), aside.add(0, 0.2, 0), 0, true);
		} else {
			FlyingSuitPiece.launch(level, target, piece, position().add(0, 0.12, 0), new Vec3(0, 1.4, 0), 0, true);
		}
		level.playSound(null, blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1f, 1.3f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		pieces.clear();
		pieces.addAll(input.read("pieces", ItemStack.CODEC.listOf()).orElse(List.of()));
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		landed = input.getIntOr("landed", -1);
		entityData.set(KIND, input.getIntOr("pod", CASE));
		entityData.set(OPEN, landed >= OPENING);
		entityData.set(FLYING, landed < 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("pieces", ItemStack.CODEC.listOf(), List.copyOf(pieces));
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.putInt("landed", landed);
		output.putInt("pod", entityData.get(KIND));
	}
}
