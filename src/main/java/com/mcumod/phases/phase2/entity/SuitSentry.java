package com.mcumod.phases.phase2.entity;

import com.mcumod.core.McuSounds;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import com.mcumod.core.suit.WalkInSequence.Phase;
import com.mcumod.core.suit.WalkInSequence;
import net.minecraft.util.Prediction;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Mark 43 in sentry mode, or Mark 42 under remote control: the empty suit guards the place and shoots monsters. Its owner steps in by using it.
 * The Hulkbuster only stands there, wide open, until its owner climbs back in or sends it back to Veronica.
 * The pieces are its equipment, and always drop if it is destroyed.
 */
public class SuitSentry extends PathfinderMob implements RangedAttackMob {

	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** Who is stepping in or out, by entity id. */
	private static final EntityDataAccessor<Integer> RIDER = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** Its height, in blocks. */
	public static final double TALL = 1.95;
	private static final double REACH = 5;
	private static final double HULKBUSTER_HEALTH = 200;

	/** Ticks since the plates started to move. Counted on both sides, never saved: a suit is loaded closed, the Hulkbuster open. */
	private int clock;
	/** Where it turns to while it opens. Server only. */
	private float facing;

	private UUID owner;
	private boolean summoned;
	/** The station it stands in, and goes back into as soon as nobody is stepping in or out. Null for one on its own. */
	private BlockPos dock;

	public SuitSentry(EntityType<? extends SuitSentry> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	/** The wearer steps out: every worn piece moves to the sentry. */
	public static void stepOut(ServerLevel level, Player wearer) {
		SuitSentry sentry = new SuitSentry(Phase2Entities.SUIT_SENTRY, level);
		sentry.owner = wearer.getUUID();
		sentry.snapTo(wearer.position(), wearer.getYRot(), 0f);
		sentry.setYHeadRot(wearer.getYRot());
		sentry.setYBodyRot(wearer.getYRot());
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			sentry.setItemSlot(slot, wearer.getItemBySlot(slot).copy());
			sentry.setGuaranteedDrop(slot);
			wearer.setItemSlot(slot, ItemStack.EMPTY);
		}
		if (sentry.isHulkbuster()) {
			sentry.getAttribute(Attributes.SCALE).setBaseValue(1 + Hulkbuster.GROWTH);
			sentry.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HULKBUSTER_HEALTH);
			sentry.setHealth((float) HULKBUSTER_HEALTH);
			sentry.refreshDimensions();
			// The same tick: its wearer is a man in a Mark 43 again.
			UnderSuit.update((ServerPlayer) wearer);
			Hulkbuster.update((ServerPlayer) wearer);
		}
		sentry.begin(sentry.isHulkbuster() ? Phase.EXIT : Phase.LEAVE, wearer);
		level.addFreshEntity(sentry);
	}

	private static SuitSentry create(ServerLevel level, Player owner, List<ItemStack> pieces, Vec3 at, float yaw) {
		SuitSentry sentry = new SuitSentry(Phase2Entities.SUIT_SENTRY, level);
		sentry.owner = owner.getUUID();
		sentry.snapTo(at, yaw, 0f);
		sentry.setYHeadRot(yaw);
		sentry.setYBodyRot(yaw);
		for (ItemStack stack : pieces) {
			if (!(stack.getItem() instanceof MarkSuitPieceItem item)) continue;
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(item.piece());
			sentry.setItemSlot(slot, stack.copy());
			sentry.setGuaranteedDrop(slot);
		}
		return sentry;
	}

	/** A suit that has just landed, and walks up to its owner. @return whether it is in the world, and has the pieces */
	public static boolean stand(ServerLevel level, Player owner, List<ItemStack> pieces, Vec3 at, float yaw) {
		SuitSentry sentry = create(level, owner, pieces, at, yaw);
		if (!level.addFreshEntity(sentry)) return false;
		sentry.summon();
		return true;
	}

	/** The suit of a station opens for its owner. @return whether it has the pieces */
	public static boolean openFor(ServerLevel level, ServerPlayer player, SuitStationBlockEntity station, List<ItemStack> pieces) {
		if (isBolted(player)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.carrier_busy"));
			return false;
		}
		SuitSentry sentry = create(level, player, pieces, station.stand(), station.front().toYRot());
		sentry.dock = station.getBlockPos();
		sentry.begin(Phase.ENTER, player);
		return level.addFreshEntity(sentry);
	}

	/** The wearer steps out in front of a station, and the suit stays in it. Only that suit: what else they wear stays on them. */
	public static void stepOutInto(ServerLevel level, ServerPlayer wearer, SuitStationBlockEntity station) {
		List<ItemStack> pieces = new ArrayList<>();
		SuitDefinition suit = ((MarkSuitPieceItem) wearer.getItemBySlot(EquipmentSlot.CHEST).getItem()).suit();
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = wearer.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (worn.getItem() instanceof MarkSuitPieceItem item && item.suit() == suit) pieces.add(worn);
		}
		Vec3 at = station.stand();
		float yaw = station.front().toYRot();
		SuitSentry sentry = create(level, wearer, pieces, at, yaw);
		sentry.dock = station.getBlockPos();
		sentry.begin(Phase.LEAVE, wearer);
		if (!level.addFreshEntity(sentry)) return;
		for (ItemStack piece : pieces) wearer.setItemSlot(ArmorGantryBlockEntity.slotOf(((MarkSuitPieceItem) piece.getItem()).piece()), ItemStack.EMPTY);
		wearer.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0f, true);
	}

	/** Where a suit can come down next to that player, in sight of the sky if possible. Null if there is no such place. */
	public static Vec3 roomNextTo(ServerPlayer player, Collection<Vec3> taken) {
		ServerLevel level = player.level();
		Vec3 covered = null;
		for (double far : new double[]{3, 4.5, 6, 2}) {
			for (int turn = 0; turn < 12; turn++) {
				Vec3 beside = player.position().add(Vec3.directionFromRotation(0f, player.getYRot() + 30 * (turn % 2 == 0 ? turn / 2 : -(turn + 1) / 2)).scale(far));
				Vec3 at = ground(level, beside);
				if (at == null || taken.stream().anyMatch(other -> other.distanceToSqr(at) < 1.5)) continue;
				if (level.canSeeSky(BlockPos.containing(at))) return at;
				if (covered == null) covered = at;
			}
		}
		return covered;
	}

	/** Free ground above or below, the nearest first; far below too, under somebody who flies. */
	private static Vec3 ground(ServerLevel level, Vec3 at) {
		for (int i = 0; i <= 48; i++) {
			for (int side = i == 0 || i > 4 ? 1 : 0; side < 2; side++) {
				BlockPos below = BlockPos.containing(at.x, at.y - 1 + (side == 0 ? i : -i), at.z);
				VoxelShape floor = level.getBlockState(below).getCollisionShape(level, below);
				if (floor.isEmpty()) continue;
				Vec3 top = new Vec3(at.x, below.getY() + floor.max(Direction.Axis.Y), at.z);
				if (isRoom(level, top)) return top;
			}
		}
		return null;
	}

	/** Solid under the feet, dry, and nobody there. */
	public static boolean isRoom(ServerLevel level, Vec3 at) {
		AABB body = Phase2Entities.SUIT_SENTRY.getDimensions().makeBoundingBox(at.add(0, 0.01, 0));
		return level.noCollision(body) && !level.noCollision(body.move(0, -0.1, 0)) && !level.containsAnyLiquid(body) && !level.getBlockState(BlockPos.containing(at)).is(StarkBlocks.STATION)
				&& level.getEntitiesOfClass(LivingEntity.class, body, LivingEntity::isAlive).isEmpty();
	}

	/** The Hulkbuster this player left standing somewhere around, or null. */
	public static SuitSentry hulkbusterOf(ServerPlayer player) {
		return player.level().getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.isHulkbuster() && s.belongsTo(player)).stream().findFirst().orElse(null);
	}

	/** The one that stands there, or null. */
	public SuitDefinition suit() {
		for (SuitPiece piece : SuitPiece.values()) if (getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem item) return item.suit();
		return null;
	}

	/** What there is of it. */
	public Set<SuitPart> parts() {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPiece piece : SuitPiece.values()) parts.addAll(SuitParts.of(getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));
		return parts;
	}

	/** Its pieces, to be stored; it is gone. */
	public List<ItemStack> takeApart() {
		discard();
		return strip();
	}

	/** Its pieces. Nothing is left in it: whoever takes them makes it disappear. */
	public List<ItemStack> strip() {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			if (!getItemBySlot(slot).isEmpty()) pieces.add(getItemBySlot(slot).copy());
			setItemSlot(slot, ItemStack.EMPTY);
		}
		return pieces;
	}

	// ------------------------------------------------------------------------------------------------ stepping in and out

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 0);
		builder.define(RIDER, -1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (PHASE.equals(key)) clock = 0;
	}

	public Phase phase() {
		return Phase.values()[entityData.get(PHASE)];
	}

	/** Opening, open or closing: it does nothing else meanwhile. */
	public boolean isBusy() {
		return phase() != Phase.IDLE;
	}

	public int clock() {
		return clock;
	}

	public int riderId() {
		return entityData.get(RIDER);
	}

	public float openness(float partial) {
		return WalkInSequence.open(phase(), clock + partial);
	}

	private void begin(Phase phase, Player rider) {
		facing = getYRot();
		if (phase.isEntering() && dock == null) {
			Vec3 to = rider.position().subtract(position());
			if (to.horizontalDistanceSqr() > 0.01) facing = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		}
		clock = 0;
		entityData.set(RIDER, rider == null ? -1 : rider.getId());
		entityData.set(PHASE, phase.ordinal());
		setTarget(null);
		getNavigation().stop();
		summoned = false;
	}

	@Override
	public void tick() {
		super.tick();
		if (!isBusy()) {
			if (dock != null && level() instanceof ServerLevel level) park(level);
			return;
		}
		clock++;
		if (level() instanceof ServerLevel level) sequence(level);
		yBodyRot = yHeadRot = getYRot();
	}

	/** Back into its station, or on guard if that is not there any more. Within this tick the pieces are in one or the other. */
	private void park(ServerLevel level) {
		SuitStationBlockEntity station = level.getBlockEntity(dock) instanceof SuitStationBlockEntity there ? there : null;
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).copy());
		if (isRemoved() || station == null || !station.accept(owner, pieces)) dock = null;
		else takeApart();
	}

	private void sequence(ServerLevel level) {
		Phase phase = phase();
		if (phase == Phase.OPEN) return;
		if (clock <= WalkInSequence.PLATES && phase.isEntering()) setYRot(Mth.rotLerp(0.3f, getYRot(), facing));
		if (phase != Phase.SHUT && phase != Phase.EXIT && !(level.getEntity(riderId()) instanceof ServerPlayer rider && rider.isAlive() && !rider.isSpectator() && distanceTo(rider) < REACH)) {
			boolean moving = openness(0f) > 0f;
			// The Hulkbuster opens again if its plates had begun to close.
			if (isHulkbuster()) begin(openness(0f) < 1f ? Phase.EXIT : Phase.OPEN, null);
			else begin(moving ? Phase.SHUT : Phase.IDLE, null);
			return;
		}
		if (clock == 1 && phase != Phase.SHUT && phase != Phase.BOARD) {
			level.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 1.4f);
		} else if (phase != Phase.EXIT && clock == (phase == Phase.SHUT ? 1 : WalkInSequence.PLATES + WalkInSequence.STEP)) {
			level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.8f, 1.4f);
		}
		if (clock < WalkInSequence.length(phase)) return;
		if (phase.isEntering() && level.getEntity(riderId()) instanceof ServerPlayer rider) dress(level, rider);
		if (!isRemoved()) begin(isHulkbuster() ? phase == Phase.EXIT ? Phase.OPEN : Phase.EXIT : Phase.IDLE, null);
	}

	/** The plates are shut: the suit and its wearer are one. The only moment the pieces change hands. */
	private void dress(ServerLevel level, ServerPlayer player) {
		if (isRemoved() || isBolted(player)) return;
		boolean over = isHulkbuster();
		if (over && !canBoard(player)) return;
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack mine = getItemBySlot(slot).copy();
			if (mine.isEmpty()) continue;
			ItemStack before = player.getItemBySlot(slot).copy();
			player.setItemSlot(slot, mine);
			setItemSlot(slot, ItemStack.EMPTY);
			if (over && !before.isEmpty() && UnderSuit.keep(player, piece, before)) continue;
			if (!before.isEmpty() && !player.getInventory().add(before)) player.drop(before, true, Prediction.SERVER_ONLY);
		}
		if (over) Hulkbuster.update(player);
		if (player.distanceToSqr(this) > 0.01) player.teleportTo(getX(), getY(), getZ());
		if (dock != null && level.getBlockEntity(dock) instanceof SuitStationBlockEntity station) station.keep(player);
		level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.6f, 1.6f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 12, 0.35, 0.7, 0.35, 0.03);
		discard();
	}

	/** It closes over a complete Mark 43, and nothing else. */
	private static boolean canBoard(ServerPlayer player) {
		return Hulkbuster.wearsAll(player, Phase2Suits.MARK_43) && !UnderSuit.isFull(player) && HeroPowers.has(player, IronManAbilities.PATH);
	}

	/** Wears something only a gantry takes off. */
	private static boolean isBolted(Player player) {
		for (SuitPiece piece : SuitPiece.values()) {
			if (MarkSuitPieceItem.isStationOnly(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))) return true;
		}
		return false;
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || isBusy();
	}

	@Override
	public boolean isPushable() {
		return !isBusy() && super.isPushable();
	}

	@Override
	protected void doPush(Entity other) {
		if (!isBusy()) super.doPush(other);
	}

	public boolean belongsTo(Player player) {
		return player.getUUID().equals(owner);
	}

	public UUID owner() {
		return owner;
	}

	/** The station it stands in, or null. */
	public BlockPos dock() {
		return dock;
	}

	/** A Mark 42, steered from afar by {@code remote_suit}. */
	public boolean isRemote() {
		return isSuit(Phase2Suits.MARK_42);
	}

	/** Stands open, does nothing. */
	public boolean isHulkbuster() {
		return isSuit(Phase2Suits.HULKBUSTER);
	}

	private boolean isSuit(SuitDefinition suit) {
		return getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit;
	}

	/** Shoot this one, or go and stand there. A player only gets a few shots: it takes another order to go on. */
	public void order(LivingEntity enemy, Vec3 place) {
		summoned = false;
		shots = 0;
		setTarget(enemy);
		if (enemy == null) getNavigation().moveTo(place.x, place.y, place.z, 1.4);
		level().playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5f, 1.9f);
	}

	/** Comes apart: every part flies back onto its owner. */
	public void flyBack(ServerLevel level, Player player) {
		int wait = 0;
		for (SuitPart part : SuitPart.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(part.piece());
			ItemStack left = getItemBySlot(slot).copy();
			if (!SuitParts.of(left).contains(part)) continue;
			ItemStack taken = SuitParts.take(left, part);
			setItemSlot(slot, left);
			if (FlyingSuitPiece.launch(level, player, taken, part.place(position(), yBodyRot, TALL, 1), part.turned(this), SuitFlight.push(part, yBodyRot), wait, true, null) == null) spawnAtLocation(level, taken);
			wait += 3;
		}
		discard();
	}

	private static final int SHOTS_AT_PLAYERS = 2;
	/** Fired at a player since the last order. */
	private int shots;

	/** Called by its owner: walks up to them, then resumes its guard. */
	public void summon() {
		summoned = true;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, 25, 16f));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (target, level) -> target instanceof Enemy));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!summoned || owner == null) return;
		Player player = level.getPlayerByUUID(owner);
		if (player == null || distanceTo(player) < 2.2 || tickCount % 1200 == 0) {
			summoned = false;
			getNavigation().stop();
		} else if (tickCount % 10 == 0) {
			getNavigation().moveTo(player, 1.4);
		}
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		if (!(level() instanceof ServerLevel level)) return;
		if (target instanceof Player) {
			Player master = owner == null ? null : level.getPlayerByUUID(owner);
			if (master == null || !Combat.canHit(master, target) || ++shots > SHOTS_AT_PLAYERS) {
				setTarget(null);
				return;
			}
		}
		Vec3 from = getEyePosition().subtract(0, 0.4, 0);
		Vec3 to = target.getBoundingBox().getCenter();
		double length = to.distanceTo(from);
		for (double d = 0.6; d < length; d += 0.4) {
			Vec3 p = from.lerp(to, d / length);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, blockPosition(), McuSounds.REPULSOR, SoundSource.NEUTRAL, 0.8f, 1f);
		target.hurtServer(level, damageSources().mobAttack(this), 5f);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!belongsTo(player)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer server && !isRemoved() && (!isBusy() || phase() == Phase.OPEN) && getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem) {
			if (isBolted(player)) server.sendOverlayMessage(Component.translatable("message.mcu.carrier_busy"));
			else if (!isHulkbuster()) begin(Phase.ENTER, player);
			else if (canBoard(server)) begin(Phase.BOARD, player);
			else server.sendOverlayMessage(Component.translatable("message.mcu.carrier_mark43"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.storeNullable("dock", BlockPos.CODEC, dock);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		dock = input.read("dock", BlockPos.CODEC).orElse(null);
		if (isHulkbuster()) entityData.set(PHASE, Phase.OPEN.ordinal());
	}
}
