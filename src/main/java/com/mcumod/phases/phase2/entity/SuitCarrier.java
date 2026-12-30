package com.mcumod.phases.phase2.entity;

import com.mcumod.core.abilities.hooks.TrajectorySolver;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.PodFall;
import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.stark.SuitReactor;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The big pod of the Hulkbuster coming down from the sky: once open it hands the pieces over one by one ({@link FlyingSuitPiece}), then folds
 * and goes. Or the Mark V suitcase, which goes along with its owner while it becomes the armour, or the armour the suitcase
 * ({@link CaseSequence}), and the pod of the Mark VII, whose arms shut the suit on its owner, in a fall too ({@link PodSequence}): nothing but
 * the items and a clock then, whoever looks draws it on the owner. Like the pieces in the air, it holds the real items until they are worn and
 * never loses them.
 */
public class SuitCarrier extends Entity {

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);

	/** Of the suitcase: it goes back in it; whom it is on, -1 when they are away; its clock when that was last said, in ticks. */
	private static final EntityDataAccessor<Boolean> STORING = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> WEARER = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> CLOCK = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.INT);
	/** What there is of the suit (a bit each), what of it is enchanted (four more), then the arm that had the case, if any (two more), and its reactor, if any. */
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.INT);

	/** Of the pod of the Mark VII: ticks of its sequence in one tick, the same all along; whether its owner is falling, face down. */
	private static final EntityDataAccessor<Float> PACE = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> FALLING = SynchedEntityData.defineId(SuitCarrier.class, EntityDataSerializers.BOOLEAN);

	private static final int REACTOR = 10;
	private static final int CASE = 0, POD = 1, VERONICA = 2;
	/** Ticks its clock may be late by the time it is heard. */
	private static final int LATE = 10;
	private static final int OPENING = 8, BETWEEN_PIECES = 6, CLOSING = 24, LEAVING = 50;
	private static final int MAX_FLIGHT = 120;
	private static final double SPEED = 1.7;

	private UUID owner;
	private final List<ItemStack> pieces = new ArrayList<>();
	/** Ticks since it landed, or -1. */
	private int landed = -1;
	private int flown;
	/** Ticks since what is on somebody began, for whoever decides; and its age when it did, for whoever looks. */
	private int played, since;
	/** Its clock is said again a tick after it has begun: a pod, which its ramp has shown until then, would be ahead for that one. */
	private boolean fresh;
	/** The thrusters of the suit have lit up. */
	private boolean lit;

	public SuitCarrier(EntityType<? extends SuitCarrier> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Brings these pieces to their owner. @return what shows it, or null when they are simply put on */
	public static SuitCarrier deliver(ServerLevel level, Player owner, SuitDefinition suit, List<ItemStack> pieces) {
		SuitCarrier carrier = create(level, owner, suit);
		carrier.pieces.addAll(pieces);
		if (carrier.isVeronica()) {
			Vec3 back = Vec3.directionFromRotation(0f, owner.getYRot() + 25).scale(-22);
			carrier.snapTo(owner.position().add(back).add(0, 42, 0));
			carrier.entityData.set(FLYING, true);
			level.playSound(null, owner.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.8f);
		} else {
			if (carrier.isPod() && !carrier.reaches(owner)) { // nowhere to open: it is simply put on
				for (ItemStack piece : pieces) carrier.dress((ServerPlayer) owner, piece);
				return null;
			}
			carrier.plays(owner, pieces, false);
		}
		level.addFreshEntity(carrier);
		return carrier;
	}

	/** The pod of the Mark VII would shut a whole suit on them in their fall. */
	public static boolean falls(Player owner) {
		return PodReach.falls(owner);
	}

	/** The same if it only begins in so many ticks. */
	public static boolean falls(Player owner, int ticks) {
		return PodReach.spare(owner) >= ticks;
	}

	/** Ticks a pod that comes from there may take to catch up with them in that fall, 0 when the ground is too near for it. */
	public static int dive(Player owner, PodFlight.Moving from, Matrix4f body) {
		return PodFlight.dive(from, body, ticks -> PodReach.fallen(owner, ticks), PodReach.spare(owner));
	}

	/** It is still seen here, on its way in or out: from the server. */
	public boolean isPodAround() {
		return !isRemoved() && moment() < PodSequence.GONE;
	}

	/** Whether there is room for its pod around them, and how it is to come. */
	private boolean reaches(Player owner) {
		if (!PodReach.isFree(owner)) return false;
		float fall = PodReach.fall(owner);
		if (fall > 0f && pieces.stream().anyMatch(piece -> pieceOf(piece) == SuitPiece.BOOTS) && PodReach.hasRoom(owner, true)) {
			entityData.set(PACE, fall);
			entityData.set(FALLING, true);
			return true;
		}
		return PodReach.hasRoom(owner, false);
	}

	/** The suit goes back in its case, or its pod, on whoever wore it. The pieces are in there already: this only shows it. @return null when nothing is to be seen */
	public static SuitCarrier fold(ServerLevel level, Player owner, SuitDefinition suit, List<ItemStack> worn) {
		SuitCarrier carrier = create(level, owner, suit);
		// They came from their bag, or there is no room for all that.
		if (worn.isEmpty() || carrier.isPod() && !(PodReach.isFree(owner) && PodReach.hasRoom(owner, false))) {
			level.playSound(null, owner.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 1.2f);
			return null;
		}
		carrier.plays(owner, worn, true);
		level.addFreshEntity(carrier);
		return carrier;
	}

	/** The pieces are already stored: only shows the pod leaving. */
	public static void takeAway(ServerLevel level, Player owner, SuitDefinition suit) {
		SuitCarrier carrier = create(level, owner, suit);
		carrier.land(level);
		level.addFreshEntity(carrier);
	}

	/** The same for a suit that stood there on its own. @param pieces what it is made of */
	public static SuitCarrier takeAway(ServerLevel level, Player owner, SuitDefinition suit, SuitSentry standing, List<ItemStack> pieces) {
		SuitCarrier carrier = create(level, owner, suit);
		carrier.snapTo(standing.position(), standing.yBodyRot, 0f);
		if (carrier.isVeronica()) {
			carrier.land(level);
		} else if (carrier.isPod()) { // on nobody
			carrier.entityData.set(LOOK, look(pieces));
			carrier.entityData.set(STORING, true);
			carrier.entityData.set(CLOCK, 0, true); // said again once it is there, as for the one around somebody: whoever looks is on the same tick
		} else { // a suitcase leaves with nobody
			return fold(level, owner, suit, List.of());
		}
		level.addFreshEntity(carrier);
		return carrier;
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

	/** The suitcase is becoming the armour of this player, or its pod is shutting it on them, or the other way round. */
	public static boolean isPlaying(Player player) {
		return !((ServerLevel) player.level()).getEntities(Phase2Entities.SUIT_CARRIER, c -> c.isBusy() && player.getUUID().equals(c.owner)).isEmpty();
	}

	/** A pod that takes away a suit nobody is in. */
	public boolean isAlone() {
		return isPod() && isStoring() && entityData.get(WEARER) < 0;
	}

	/** Something of it is still to happen on that body: a pod that leaves with nothing in it does not count. */
	private boolean isBusy() {
		return !isVeronica() && !isAlone() && moment() < (!isPod() ? CaseSequence.LENGTH : isStoring() ? PodSequence.GONE : PodSequence.LENGTH);
	}

	private void follow(Player target) {
		ServerLevel there = (ServerLevel) target.level();
		if (!isVeronica()) {
			SuitCarrier next = new SuitCarrier(Phase2Entities.SUIT_CARRIER, there);
			next.owner = owner;
			next.played = played;
			next.lit = lit;
			next.entityData.set(KIND, entityData.get(KIND));
			next.entityData.set(PACE, pace());
			next.entityData.set(FALLING, isFalling());
			next.pieces.addAll(pieces);
			next.entityData.set(LOOK, entityData.get(LOOK));
			next.on(target);
			pieces.clear();
			discard();
			if (!isStoring()) there.addFreshEntity(next);
			return;
		}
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

	// ------------------------------------------------------------------------------------------------ on somebody

	private void plays(Player owner, List<ItemStack> suit, boolean storing) {
		int look = look(suit);
		boolean main = owner.getMainHandItem().is(Phase2Items.MARK_5_CASE);
		if (!isPod() && (main || owner.getOffhandItem().is(Phase2Items.MARK_5_CASE))) look |= (owner.getMainArm() == HumanoidArm.RIGHT == main ? 1 : 2) << 8;
		entityData.set(LOOK, look);
		entityData.set(STORING, storing);
		on(owner);
	}

	private static int look(List<ItemStack> suit) {
		int look = 0;
		for (ItemStack piece : suit) {
			look |= (piece.hasFoil() ? 17 : 1) << pieceOf(piece).ordinal();
			if (SuitReactor.get(piece) instanceof ArcReactor reactor) look |= reactor.ordinal() + 1 << REACTOR;
		}
		return look;
	}

	/** It goes on with them from there. */
	private void on(Player player) {
		entityData.set(CLOCK, played, true);
		entityData.set(WEARER, player.getId());
		snapTo(player.position(), player.getYRot(), 0f);
	}

	private static SuitPiece pieceOf(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece ? piece.piece() : SuitPiece.CHEST;
	}

	/** Each piece is worn once its last plate is in its place. */
	private void unfold(ServerLevel level) {
		if (isAlone()) {
			if (++played >= PodSequence.GONE + PodSequence.LINGER) discard();
			return;
		}
		Player target = owner == null ? null : level.getPlayerInAnyDimension(owner);
		if (pieces.isEmpty() && (target == null || !target.isAlive() || target.level() != level)) {
			discard();
			return;
		}
		if (target == null) { // disconnected: waits here for its owner
			entityData.set(WEARER, -1);
			return;
		}
		if (!target.isAlive()) {
			discard();
			return;
		}
		if (target.level() != level) {
			follow(target);
			return;
		}
		if (entityData.get(WEARER) != target.getId()) on(target);
		setPos(target.position());
		played++;
		if (isPod()) {
			shut((ServerPlayer) target);
			return;
		}
		for (ItemStack piece : List.copyOf(pieces)) if (played >= Math.min(CaseSequence.LENGTH, CaseSequence.inPlace(pieceOf(piece)))) dress((ServerPlayer) target, piece);
		if (played >= CaseSequence.LENGTH + CaseSequence.LINGER) discard();
	}

	/** Its arms shut the suit on them, wherever they go meanwhile; the ground may come first. */
	private void shut(ServerPlayer target) {
		if (isFalling() && PodReach.isHeld(target)) {
			entityData.set(FALLING, false);
			if (target.getAbilities().flying && moment() >= PodSequence.THRUST) lit = true;
		}
		if (isStoring() && !PodReach.isFree(target)) {
			discard();
			return;
		}
		if (moment() < PodSequence.LENGTH && !PodReach.isFree(target)) { // seated, for one: what is left of it is put on at once
			played = (int) Math.ceil(PodSequence.LENGTH / pace());
			entityData.set(CLOCK, played, true);
			lit = true;
		}
		for (ItemStack piece : List.copyOf(pieces)) if (moment() >= PodSequence.inPlace(pieceOf(piece))) dress(target, piece);
		if (!isStoring() && !lit && moment() >= PodSequence.THRUST) {
			lit = true;
			if (isFalling() && HoverFlight.takeOff(target)) target.resetFallDistance();
		}
		if (moment() >= PodSequence.GONE + PodSequence.LINGER) discard();
	}

	/** Ticks of its sequence since it began, for whoever decides. */
	private float moment() {
		return played * pace();
	}

	/** Ticks of its sequence in one tick. */
	public float pace() {
		return entityData.get(PACE);
	}

	/** Its owner is face down in the air, and it shuts on them there. */
	public boolean isFalling() {
		return entityData.get(FALLING);
	}

	private void dress(ServerPlayer player, ItemStack piece) {
		pieces.removeIf(one -> one == piece);
		EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(pieceOf(piece));
		ItemStack before = player.getItemBySlot(slot);
		player.setItemSlot(slot, piece);
		if (before.isEmpty() || !before.is(piece.getItem()) && UnderSuit.goesOver(piece) && UnderSuit.keep(player, pieceOf(piece), before)) return;
		if (!player.getInventory().add(before)) player.spawnAtLocation(player.level(), before);
	}

	/** Whatever destroys it, what it holds is worn at once, or falls where it is. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && !isVeronica() && !pieces.isEmpty() && level() instanceof ServerLevel level) {
			ServerPlayer target = owner != null && level.getPlayerInAnyDimension(owner) instanceof ServerPlayer player && player.isAlive() ? player : null;
			for (ItemStack piece : List.copyOf(pieces)) {
				if (target != null) dress(target, piece);
				else spawnAtLocation(level, piece);
			}
			pieces.clear();
		}
		super.remove(reason);
	}

	/** Nothing to save of what only shows a suit being stored, nor of a pod that leaves. */
	@Override
	public boolean shouldBeSaved() {
		return !isStoring() && !(isPod() && pieces.isEmpty()) && super.shouldBeSaved();
	}

	public boolean isStoring() {
		return entityData.get(STORING);
	}

	/** Entity id of whom the suitcase is on, or -1. */
	public int wearerId() {
		return entityData.get(KIND) == CASE ? entityData.get(WEARER) : -1;
	}

	/** Entity id of whom the pod of the Mark VII is around, or -1. */
	public int podWearerId() {
		return isPod() ? entityData.get(WEARER) : -1;
	}

	/** What the suit it shows is made of. */
	public Set<SuitPiece> pieces() {
		return pieces(0);
	}

	/** The real items it still has. */
	public List<ItemStack> held() {
		return List.copyOf(pieces);
	}

	public Set<SuitPiece> enchanted() {
		return pieces(4);
	}

	private Set<SuitPiece> pieces(int from) {
		Set<SuitPiece> some = EnumSet.noneOf(SuitPiece.class);
		for (SuitPiece piece : SuitPiece.values()) if ((entityData.get(LOOK) >> from + piece.ordinal() & 1) != 0) some.add(piece);
		return some;
	}

	/** The arm that had the case, or null: it comes from their back then, and goes there. */
	public HumanoidArm arm() {
		return switch (entityData.get(LOOK) >> 8 & 3) {
			case 1 -> HumanoidArm.RIGHT;
			case 2 -> HumanoidArm.LEFT;
			default -> null;
		};
	}

	/** That of the suit itself, or null. */
	public ArcReactor reactor() {
		int reactor = entityData.get(LOOK) >> REACTOR;
		return reactor == 0 ? null : ArcReactor.at(reactor - 1);
	}

	/** Ticks since it began, for whoever looks. */
	public float played(float partial) {
		return tickCount + partial - since - (fresh && isPod() ? 1 : 0);
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracked) {
		return new ClientboundAddEntityPacket(this, tracked, played);
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		since = -packet.getData();
		fresh = since == 0;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		// What comes with it when it comes into view was said a while ago.
		if (CLOCK.equals(key) && level().isClientSide() && tickCount > 0) {
			int said = entityData.get(CLOCK), shown = Math.round(played(0f));
			fresh = false;
			// Said late, it is a little behind what is already seen: that goes on, it does not go back.
			since = tickCount - (shown > said && shown <= said + LATE ? shown : said);
		}
	}

	// ------------------------------------------------------------------------------------------------ the big pod

	/** In front of the owner, as far as walls allow. */
	private Vec3 place(Player player) {
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		for (double d = 2.8; d > 0.4; d -= 0.3) {
			Vec3 at = player.position().add(ahead.scale(d));
			if (player.level().noCollision(player, player.getBoundingBox().move(ahead.scale(d)))) return at;
		}
		return player.position();
	}

	private void land(ServerLevel level) {
		landed = 0;
		entityData.set(FLYING, false);
		setDeltaMovement(Vec3.ZERO);
		level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 0.7f);
	}

	/** That of the Mark VII. */
	public boolean isPod() {
		return entityData.get(KIND) == POD;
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
		builder.define(STORING, false);
		builder.define(WEARER, -1);
		builder.define(CLOCK, 0);
		builder.define(LOOK, 0);
		builder.define(PACE, 1f);
		builder.define(FALLING, false);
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
		if (!isVeronica()) {
			unfold(level);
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
				entityData.set(FLYING, true);
				level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.8f, 1.5f);
			}
			setDeltaMovement(0, Math.min(1.6, (landed - close) * 0.06), 0);
			setPos(position().add(getDeltaMovement()));
			if (landed > close + LEAVING) discard();
		}
	}

	/** Boots first, helmet last. */
	private void release(ServerLevel level, Player target) {
		ItemStack piece = pieces.removeFirst();
		Vec3 aside = Vec3.directionFromRotation(0f, getYRot() + (pieces.size() % 2 == 0 ? 90 : -90)); // out of one half, then out of the other
		FlyingSuitPiece.launch(level, target, piece, position().add(aside.scale(-0.72)).add(0, 1.5 - pieces.size() * 0.3, 0), aside.add(0, 0.2, 0), 0, true);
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
		entityData.set(PACE, Math.clamp(input.getFloatOr("pace", 1f), 1f, PodFall.FASTEST));
		entityData.set(FALLING, input.getBooleanOr("falling", false));
		played = pieces.isEmpty() ? isPod() ? PodSequence.GONE : CaseSequence.LENGTH : input.getIntOr("played", 0);
		int look = input.getIntOr("look", 0);
		entityData.set(LOOK, look != 0 ? look : look(pieces)); // the pod of an older version had landed, or not
		entityData.set(OPEN, isVeronica() && landed >= OPENING);
		entityData.set(FLYING, isVeronica() && landed < 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("pieces", ItemStack.CODEC.listOf(), List.copyOf(pieces));
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.putInt("landed", landed);
		output.putInt("pod", entityData.get(KIND));
		output.putInt("played", played);
		output.putInt("look", entityData.get(LOOK));
		output.putFloat("pace", pace());
		output.putBoolean("falling", isFalling());
	}
}
