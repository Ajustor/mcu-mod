package com.mcumod.phases.phase2.entity;

import com.mcumod.McuMod;
import com.mcumod.core.McuSounds;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitStance;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitSwarm;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.ward.Legion;
import com.mcumod.phases.stark.ward.Wards;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityDataRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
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
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.core.suit.SuitDefinition;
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
import java.util.stream.Stream;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An empty suit that goes on its own: it stands guard, walks, flies and fights, on its own battery, and does the one {@link SuitTask} it has been
 * given last. Its owner steps in by using it. Without power it stands there and waits for them. The Hulkbuster only stands there, wide open, until
 * its owner climbs back in or sends it back to Veronica.
 * The pieces are its equipment whatever it does, in parts on its way too: those are only a picture. They always drop if it is destroyed.
 */
public class SuitSentry extends PathfinderMob {

	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** Who is stepping in or out, by entity id. */
	private static final EntityDataAccessor<Integer> RIDER = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** Whom it stretches its arm at, by entity id. */
	private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** How many times it has fired. */
	private static final EntityDataAccessor<Integer> SHOTS = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.INT);
	/** Out of power. */
	private static final EntityDataAccessor<Boolean> DARK = SynchedEntityData.defineId(SuitSentry.class, EntityDataSerializers.BOOLEAN);

	private static final StreamCodec<ByteBuf, List<Vec3>> WAY = Vec3.STREAM_CODEC.apply(ByteBufCodecs.list());
	private static final EntityDataSerializer<SuitSwarm.Plan> PLANS = EntityDataSerializer.forValueType(StreamCodec.<RegistryFriendlyByteBuf, SuitSwarm.Plan>of((buf, plan) -> {
		WAY.encode(buf, plan.way());
		for (float room : plan.room()) buf.writeFloat(room);
		Vec3.STREAM_CODEC.encode(buf, plan.from());
		Vec3.STREAM_CODEC.encode(buf, plan.to());
		buf.writeFloat(plan.yaw()).writeFloat(plan.turned()).writeBoolean(plan.loose()).writeBoolean(plan.gathers()).writeInt(plan.parts()).writeFloat(plan.pace());
	}, buf -> {
		List<Vec3> way = WAY.decode(buf);
		List<Float> room = new ArrayList<>();
		for (int i = 0; i < way.size(); i++) room.add(buf.readFloat());
		Vec3 from = Vec3.STREAM_CODEC.decode(buf), to = Vec3.STREAM_CODEC.decode(buf);
		return new SuitSwarm.Plan(way, room, from, buf.readFloat(), to, buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readFloat());
	}));

	static {
		FabricEntityDataRegistry.register(McuMod.id("suit_swarm"), PLANS);
	}

	/** Its parts on their way, when it is in as many. */
	private static final EntityDataAccessor<SuitSwarm.Plan> SWARM = SynchedEntityData.defineId(SuitSentry.class, PLANS);
	/** So small that it goes wherever one of its parts does. */
	private static final EntityDimensions APART = EntityDimensions.scalable(0.6f, 0.6f);

	/** Its height, in blocks. */
	public static final double TALL = 1.95;
	private static final double REACH = 5;
	/** Blocks between two that land together. */
	private static final double SPREAD = 2.4;
	private static final double HULKBUSTER_HEALTH = 200;

	/** Ticks since the plates started to move. Counted on both sides, never saved: a suit is loaded closed, the Hulkbuster open. */
	private int clock;
	/** Where it turns to while it opens. Server only. */
	private float facing;

	private UUID owner;
	private final SentryMind mind = new SentryMind(this);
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
		}
		// The same tick: what was underneath is worn again, the Mark 43 of a Hulkbuster for one.
		UnderSuit.update((ServerPlayer) wearer);
		if (sentry.isHulkbuster()) Hulkbuster.update((ServerPlayer) wearer);
		sentry.begin(sentry.isHulkbuster() ? Phase.EXIT : Phase.LEAVE, wearer);
		level.addFreshEntity(sentry);
	}

	private static SuitSentry create(ServerLevel level, UUID owner, List<ItemStack> pieces, Vec3 at, float yaw) {
		SuitSentry sentry = new SuitSentry(Phase2Entities.SUIT_SENTRY, level);
		sentry.owner = owner;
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

	/** A suit that has just landed, and comes up to its owner. @return whether it is in the world, and has the pieces */
	public static boolean stand(ServerLevel level, Player owner, List<ItemStack> pieces, Vec3 at, float yaw) {
		return stand(level, owner.getUUID(), pieces, at, yaw, SuitTask.come(owner.getUUID()));
	}

	/** The same with something to do. */
	public static boolean stand(ServerLevel level, UUID owner, List<ItemStack> pieces, Vec3 at, float yaw, SuitTask task) {
		SuitSentry sentry = create(level, owner, pieces, at, yaw);
		if (!level.addFreshEntity(sentry)) return false;
		sentry.told(task);
		return true;
	}

	/**
	 * It has just come off somebody it was lent to.
	 *
	 * @param wearer whoever steps out of it, or null when they are not there any more
	 * @param then   what it does once it is shut
	 * @param aloft  there is no ground under it: it stays up while they get out, and flies afterwards
	 */
	public static void vacate(ServerLevel level, UUID owner, List<ItemStack> pieces, Vec3 at, float yaw, ServerPlayer wearer, SuitTask then, boolean aloft) {
		SuitSentry sentry = create(level, owner, pieces, at, yaw);
		sentry.setNoGravity(aloft);
		sentry.mind.become(then);
		sentry.begin(wearer == null ? Phase.SHUT : Phase.LEAVE, wearer);
		level.addFreshEntity(sentry);
	}

	/** The suit of a station opens for its owner. @return whether it has the pieces */
	public static boolean openFor(ServerLevel level, ServerPlayer player, SuitStationBlockEntity station, List<ItemStack> pieces) {
		if (isBolted(player)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.carrier_busy"));
			return false;
		}
		SuitSentry sentry = create(level, player.getUUID(), pieces, station.stand(), station.front().toYRot());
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
		SuitSentry sentry = create(level, wearer.getUUID(), pieces, at, yaw);
		sentry.dock = station.getBlockPos();
		sentry.begin(Phase.LEAVE, wearer);
		if (!level.addFreshEntity(sentry)) return;
		for (ItemStack piece : pieces) wearer.setItemSlot(ArmorGantryBlockEntity.slotOf(((MarkSuitPieceItem) piece.getItem()).piece()), ItemStack.EMPTY);
		UnderSuit.update(wearer);
		wearer.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0f, true);
	}

	/** Where a suit can come down next to that player, in sight of the sky if possible. Null if there is no such place. */
	public static Vec3 roomNextTo(LivingEntity player, Collection<Vec3> taken) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 covered = null;
		for (double far : new double[]{3, 4.5, 6, 2}) {
			for (int turn = 0; turn < 12; turn++) {
				Vec3 beside = player.position().add(Vec3.directionFromRotation(0f, player.getYRot() + 30 * (turn % 2 == 0 ? turn / 2 : -(turn + 1) / 2)).scale(far));
				Vec3 at = ground(level, beside, null);
				if (at == null || taken.stream().anyMatch(other -> other.distanceToSqr(at) < 1.5)) continue;
				if (level.canSeeSky(BlockPos.containing(at))) return at;
				if (covered == null) covered = at;
			}
		}
		return covered;
	}

	/** The same for one of several that come together: all around that player, with room to move between them, other suits that stand there included. */
	public static Vec3 roomAround(LivingEntity player, Collection<Vec3> taken) {
		ServerLevel level = (ServerLevel) player.level();
		List<Vec3> all = new ArrayList<>(taken);
		for (SuitSentry other : level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(12))) all.add(other.position());
		for (double far : new double[]{5, 7.5, 10}) {
			for (int turn = 0; turn < 12; turn++) { // one on each side, then between those
				Vec3 at = ground(level, player.position().add(Vec3.directionFromRotation(0f, player.getYRot() + 45 + 90 * turn + 30 * (turn / 4)).scale(far)), null);
				if (at != null && level.canSeeSky(BlockPos.containing(at)) && all.stream().noneMatch(other -> other.distanceToSqr(at) < SPREAD * SPREAD)) return at;
			}
		}
		return roomNextTo(player, all);
	}

	/** Free ground above or below, the nearest first; far below too, under somebody who flies. @param but whoever may be in the way, or null */
	static Vec3 ground(ServerLevel level, Vec3 at, Entity but) {
		for (int i = 0; i <= 48; i++) {
			for (int side = i == 0 || i > 4 ? 1 : 0; side < 2; side++) {
				BlockPos below = BlockPos.containing(at.x, at.y - 1 + (side == 0 ? i : -i), at.z);
				VoxelShape floor = level.getBlockState(below).getCollisionShape(level, below);
				if (floor.isEmpty()) continue;
				Vec3 top = new Vec3(at.x, below.getY() + floor.max(Direction.Axis.Y), at.z);
				if (isRoom(level, top, but)) return top;
			}
		}
		return null;
	}

	/** Solid under the feet, dry, and nobody there. */
	public static boolean isRoom(ServerLevel level, Vec3 at) {
		return isRoom(level, at, null);
	}

	static boolean isRoom(ServerLevel level, Vec3 at, Entity but) {
		AABB body = Phase2Entities.SUIT_SENTRY.getDimensions().makeBoundingBox(at.add(0, 0.01, 0));
		return level.noCollision(body) && !level.noCollision(body.move(0, -0.1, 0)) && !level.containsAnyLiquid(body) && !level.getBlockState(BlockPos.containing(at)).is(StarkBlocks.STATION)
				&& level.getEntitiesOfClass(LivingEntity.class, body, e -> e != but && e.isAlive()).isEmpty();
	}

	/** The Hulkbuster this player left standing somewhere around, or null. */
	public static SuitSentry hulkbusterOf(ServerPlayer player) {
		return left(player, Phase2Suits.HULKBUSTER);
	}

	/** That suit, which this player left standing somewhere around, or null. */
	public static SuitSentry left(ServerPlayer player, SuitDefinition suit) {
		return player.level().getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.isSuit(suit) && s.belongsTo(player)).stream().findFirst().orElse(null);
	}

	/** The one that stands there, or null. */
	public SuitDefinition suit() {
		for (SuitPiece piece : SuitPiece.values()) if (getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem item) return item.suit();
		return null;
	}

	/** The suit it is. */
	@Override
	public Component getTypeName() {
		return suit() == null ? super.getTypeName() : Component.translatable("suit.mcu." + suit().id());
	}

	/** What there is of it. */
	public Set<SuitPart> parts() {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPiece piece : SuitPiece.values()) parts.addAll(SuitParts.of(getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));
		return parts;
	}

	/** Its pieces, still on it. */
	public List<ItemStack> worn() {
		return Stream.of(SuitPiece.values()).map(piece -> getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))).toList();
	}

	/** Its pieces, to be stored; it is gone. */
	public List<ItemStack> takeApart() {
		discard();
		return strip();
	}

	/** Its pieces. Nothing is left in it: whoever takes them makes it disappear. */
	public List<ItemStack> strip() {
		mind.settle();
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
		builder.define(MODE, 0);
		builder.define(AIM, -1);
		builder.define(SHOTS, 0);
		builder.define(DARK, false);
		builder.define(SWARM, SuitSwarm.Plan.NONE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (PHASE.equals(key)) clock = 0;
		if (MODE.equals(key)) {
			held = 0;
			refreshDimensions();
			if (mode() != Mode.APART) sight.forget();
		}
		if (SWARM.equals(key) && level().isClientSide()) {
			SuitSwarm.Plan plan = entityData.get(SWARM);
			if (plan.way().isEmpty()) sight.forget();
			else sight.follow(plan, sight.isEmpty() || drawn < 0 ? tickCount : drawn, late, part -> Frame.still(part.place(position(), yBodyRot, TALL, 1), part.turned(this)), position().subtract(xo, yo, zo));
			late = 0;
		}
		if (SHOTS.equals(key) && level().isClientSide() && tickCount > 1) {
			fired = 0;
			if (aimed(1f) != null) show.fires(this, aimed(1f));
		}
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
		mind.still();
		setMode(Mode.GROUND);
		if (phase == Phase.IDLE && isNoGravity()) { // whoever was in it got out in mid-air
			setNoGravity(false);
			setMode(Mode.FLYING);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) watch();
		if (!isBusy()) {
			if (!(level() instanceof ServerLevel level)) return;
			if (dock != null) park(level);
			else if (!isHulkbuster() && isAlive()) mind.tick(level);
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
		if (isHulkbuster() && !canBoard(player)) return;
		if (belongsTo(player)) putOn(player);
		else if (!Wards.closes(this, player)) return;
		if (isSuit(player.getItemBySlot(EquipmentSlot.CHEST), Phase2Suits.HULKBUSTER)) Hulkbuster.update(player);
		if (player.distanceToSqr(this) > 0.01) player.teleportTo(getX(), getY(), getZ());
		if (dock != null && level.getBlockEntity(dock) instanceof SuitStationBlockEntity station) station.keep(player);
		level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.6f, 1.6f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 12, 0.35, 0.7, 0.35, 0.03);
		discard();
	}

	/** On its owner, over whatever they wear if it is one of those that go over it. */
	private void putOn(ServerPlayer player) {
		mind.settle();
		boolean over = UnderSuit.goesOver(getItemBySlot(EquipmentSlot.CHEST));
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
	}

	/** It closes over a complete Mark 43, and nothing else. It hides the reactor of that one, and takes one in the chest. */
	private static boolean canBoard(ServerPlayer player) {
		return Hulkbuster.wearsAll(player, Phase2Suits.MARK_43) && !UnderSuit.isFull(player) && ArcReactor.inChest(player) != null;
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
		return super.isImmobile() || isBusy() || isDark();
	}

	@Override
	public boolean isPushable() {
		return !isBusy() && !mode().isInTheAir() && super.isPushable();
	}

	@Override
	protected void doPush(Entity other) {
		if (!isBusy() && !mode().isInTheAir()) super.doPush(other);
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
		return isSuit(getItemBySlot(EquipmentSlot.CHEST), suit);
	}

	private static boolean isSuit(ItemStack chest, SuitDefinition suit) {
		return chest.getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit;
	}

	/** Comes apart: every part flies back onto its owner. */
	public void flyBack(ServerLevel level, Player player) {
		mind.settle();
		int wait = 0;
		for (SuitPart part : SuitPart.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(part.piece());
			ItemStack left = getItemBySlot(slot).copy();
			if (!SuitParts.of(left).contains(part)) continue;
			ItemStack taken = SuitParts.take(left, part);
			setItemSlot(slot, left);
			Frame from = where(part);
			if (FlyingSuitPiece.launch(level, player, taken, from.at(), from.yaw(), SuitFlight.push(part, yBodyRot), wait, true, null) == null) spawnAtLocation(level, taken);
			wait += 3;
		}
		discard();
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (target, level) -> target instanceof Enemy && task().kind().isWatchful() && !task().isCalled() && mind.mayFight(target)));
	}

	// ------------------------------------------------------------------------------------------------ told what to do

	/** What it does now. There is always one thing, and only one: it is saved, and goes on once the world is there again. */
	public SuitTask task() {
		return mind.task();
	}

	/** What it is busy with at this moment, for whoever asks how it fares. */
	public SuitTask.Doing doing() {
		return isHulkbuster() ? SuitTask.Doing.NOTHING : mind.doing();
	}

	/** Out of power, or a Hulkbuster: it cannot do anything. While its plates move it can still be told what comes after. */
	public boolean isDeaf() {
		return isHulkbuster() || isDark() || isRemoved() || !isAlive();
	}

	/** @return whether it obeys */
	private boolean told(SuitTask task) {
		if (isDeaf()) return false;
		shots = 0;
		setTarget(null);
		mind.become(task);
		return true;
	}

	/** Stands guard where it is, and fights the monsters that come near. */
	public boolean guard() {
		return told(SuitTask.guard(position()));
	}

	/** Goes wherever they go, at that distance, on the ground or in the air as they do, and fights the monsters that come near. */
	public boolean follow(LivingEntity whom, double distance) {
		return whom != this && told(SuitTask.follow(whom.getUUID(), distance));
	}

	/** Goes up to them, then stands guard there. */
	public boolean come(LivingEntity whom) {
		return whom != this && told(SuitTask.come(whom.getUUID()));
	}

	/** Goes and stands guard there, or as near as it can. */
	public boolean goTo(Vec3 place) {
		return told(SuitTask.go(place));
	}

	/**
	 * Goes after them until they are dead or it is told otherwise, then stands guard there. A player only gets a few shots: it takes another order to
	 * go on.
	 *
	 * @return false for whoever it may not fight too: its owner, their pets, or players where those may not fight
	 */
	public boolean attack(LivingEntity target) {
		return mind.mayFight(target) && told(SuitTask.attack(target.getUUID()));
	}

	/** Goes back to its station. @return false when there is none for it: it goes on with what it does */
	public boolean goHome() {
		return level() instanceof ServerLevel level && Stations.of(level).home(this) != null && told(SuitTask.home());
	}

	/** Something it was asked for out loud, by whoever may ask: see {@link com.mcumod.phases.stark.ward.SuitOrders}. */
	public boolean obey(SuitTask task) {
		return told(task);
	}

	/** One of those that were called goes on with what it does, then goes home at that time. */
	public void prolong(long until) {
		mind.prolong(until);
	}

	/** That one is its target, and it has seen them lately. */
	public boolean isAfter(LivingEntity foe) {
		return getTarget() == foe && mind.isOnTrack();
	}

	/** Those it may fight, now and as things are. */
	public boolean mayFight(LivingEntity foe) {
		return !isDeaf() && !isBusy() && mind.mayFight(foe);
	}

	/** Every part flies off it onto somebody it does not belong to. @return whether it is gone */
	public boolean lendTo(ServerLevel level, ServerPlayer player, long order) {
		SuitDefinition suit = suit();
		if (owner == null || suit == null || !Wards.expect(player, owner, suit, order)) return false;
		mind.settle();
		int wait = 0;
		for (SuitPart part : Wards.inOrder(parts())) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(part.piece());
			ItemStack left = getItemBySlot(slot).copy(), taken = SuitParts.take(left, part);
			setItemSlot(slot, left);
			Frame from = where(part);
			if (!FlyingSuitPiece.lend(level, owner, player, taken, from.at(), from.yaw(), SuitFlight.push(part, yBodyRot), wait, null)) {
				Stations.of(level).returns(level, owner, suit, taken, part, from.at(), from.yaw(), SuitFlight.push(part, yBodyRot), wait);
			}
			wait += 3;
		}
		discard();
		return true;
	}

	/** Fight this one, or go and stand there. */
	public void order(LivingEntity enemy, Vec3 place) {
		if (enemy == null ? goTo(place) : attack(enemy)) level().playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5f, 1.9f);
	}

	/** Whoever it belongs to, wherever they are; null when they are not playing. */
	public ServerPlayer master() {
		return owner == null || !(level() instanceof ServerLevel level) ? null : level.getServer().getPlayerList().getPlayer(owner);
	}

	/** Called while it could not open: it does as soon as it can. */
	void welcome(ServerPlayer player) {
		if (!belongsTo(player) && Wards.refuses(player) || isBolted(player) || distanceTo(player) >= REACH) mind.still();
		else begin(Phase.ENTER, player);
	}

	// ------------------------------------------------------------------------------------------------ in the air and in a fight

	public static final int SHOTS_AT_PLAYERS = 2;
	/** Fired at a player since the last order. */
	private int shots;

	public Mode mode() {
		return Mode.values()[entityData.get(MODE)];
	}

	void setMode(Mode mode) {
		entityData.set(MODE, mode.ordinal());
		if (mode != Mode.APART) entityData.set(SWARM, SuitSwarm.Plan.NONE);
	}

	/** In parts from here on, that way. */
	void scatter(SuitSwarm.Plan plan) {
		entityData.set(SWARM, plan);
		setMode(Mode.APART);
	}

	/** It is one of those that come apart, and there is more than one part of it. */
	boolean comesApart() {
		return suit() != null && suit().travelsInPieces() && parts().size() > 1;
	}

	/** Where that part of it is, together with the others or on its own. */
	public Frame where(SuitPart part) {
		return mind.where(part);
	}

	/** Out of power: it waits for somebody to come for it. */
	public boolean isDark() {
		return entityData.get(DARK);
	}

	void setDark(boolean dark) {
		entityData.set(DARK, dark);
		if (!dark) return;
		setTarget(null);
		getNavigation().stop();
		aimAt(null);
	}

	void aimAt(LivingEntity target) {
		entityData.set(AIM, target == null ? -1 : target.getId());
	}

	/** How many it has fired at players since it was last told something. */
	public int shotsAtPlayers() {
		return shots;
	}

	/** No more at players until it is told again. */
	boolean isSpent() {
		return shots >= SHOTS_AT_PLAYERS;
	}

	/** @return false when it has done enough to them */
	boolean fire(ServerLevel level, LivingEntity target) {
		if (target instanceof Player && ++shots > SHOTS_AT_PLAYERS) {
			setTarget(null);
			return false;
		}
		entityData.set(SHOTS, entityData.get(SHOTS) + 1);
		level.playSound(null, blockPosition(), McuSounds.REPULSOR, SoundSource.NEUTRAL, 0.8f, 1f);
		float damage = Legion.shot(master(), target);
		if (target instanceof Player || damage <= Legion.SHOT) target.hurtServer(level, damageSources().mobAttack(this), damage);
		else Combat.burn(target, level, damageSources().mobAttack(this), damage); // several of them on the same one: every shot counts
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return super.hurtServer(level, source, isHulkbuster() ? amount : amount * Legion.suffered(master()));
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return mode() == Mode.APART ? APART : super.getDefaultDimensions(pose);
	}

	/** In the air it goes where its thrusters push it: no weight, no wind, nothing to swim against. */
	@Override
	public void travel(Vec3 input) {
		if (!mode().isInTheAir()) {
			super.travel(input);
			return;
		}
		if (mode() != Mode.APART && level() instanceof ServerLevel) move(MoverType.SELF, getDeltaMovement());
		fallDistance = 0;
	}

	/** Degrees a tick, in the air. */
	private static final float HEAD_TURN = 25;

	@Override
	protected void tickHeadTurn(float yaw) {
		if (mode() == Mode.GROUND) {
			super.tickHeadTurn(yaw);
			return;
		}
		// On its feet the body lags behind: it does not catch up all at once.
		yBodyRot += Mth.clamp(Mth.wrapDegrees(getYRot() - yBodyRot), -14, 14);
		float head = yBodyRot + (aim() == null ? 0.8f : 1) * Mth.clamp(Mth.wrapDegrees(yHeadRot - yBodyRot), -75, 75);
		// Nor does the head, which may have looked behind it.
		yHeadRot = yHeadRotO + Mth.clamp(Mth.wrapDegrees(head - yHeadRotO), -HEAD_TURN, HEAD_TURN);
	}

	/** It has jets under its soles. The other one is too heavy for that to help. */
	@Override
	public boolean causeFallDamage(double fallen, float much, DamageSource source) {
		return isHulkbuster() && super.causeFallDamage(fallen, much, source);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	// ------------------------------------------------------------------------------------------------ being looked at

	private final SuitStance stance = new SuitStance();
	private final SuitSwarm.Sight sight = new SuitSwarm.Sight();
	/** Ticks since it does what it does with its body, then since it last fired. */
	private int held, fired = 100;
	/** Ticks an arm stays up after a shot, until that and its recoil are over. */
	private static final int FOLLOW_THROUGH = 9;
	/** Since it ran out of power. */
	private int dimmed;
	private Vec3 aimed;
	/** How long its parts had been on their way when it came into view, and when they were last drawn. */
	private int late;
	private float drawn = -1;

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracked) {
		return new ClientboundAddEntityPacket(this, tracked, mind.apartFor());
	}

	@Override
	public void recreateFromPacket(ClientboundAddEntityPacket packet) {
		super.recreateFromPacket(packet);
		late = packet.getData();
	}

	/** Whom it aims at, or null. */
	public Entity aim() {
		return entityData.get(AIM) < 0 ? null : level().getEntity(entityData.get(AIM));
	}

	/** The middle of whoever it aims at, or aimed at last: its arm comes down from there. Null if it never did. */
	public Vec3 aimed(float partial) {
		Entity target = aim();
		if (target != null) aimed = target.getPosition(partial).add(0, target.getBbHeight() / 2, 0);
		return aimed;
	}

	/** Its lamps go out for good after a few more tries. */
	public boolean isLit() {
		return !isDark() || dimmed < 26 && (dimmed / 2 * 7) % 5 < 2;
	}

	/** The arm it aims with: 1 for the right one, -1 for the left one. It changes every few shots. */
	public int side() {
		return fired < FOLLOW_THROUGH ? firedSide() : entityData.get(SHOTS) / 3 % 2 == 0 ? 1 : -1;
	}

	/** The one it has just fired with, and how long ago: that may not be the one it aims with any more. */
	public int firedSide() {
		return Math.max(0, entityData.get(SHOTS) - 1) / 3 % 2 == 0 ? 1 : -1;
	}

	public float fired(float partial) {
		return fired + partial;
	}

	/** How it holds itself at that instant, and where that is. */
	public Frame look(float partial) {
		return stance.at(getPosition(partial), Mth.rotLerp(partial, yBodyRotO, yBodyRot), tickCount + partial, partial);
	}

	public SuitStance stance() {
		return stance;
	}

	/** The same for one of its parts, when it is in as many; null until it is known where they are. */
	public Frame look(SuitPart part, float partial) {
		return sight.isEmpty() ? null : sight.at(part, drawn = tickCount + partial);
	}

	private void watch() {
		Mode mode = mode();
		dimmed = !isDark() ? 0 : tickCount <= 1 ? 100 : dimmed + 1;
		if (tickCount <= 1) stance.reset(mode, aim() == null ? 0 : side(), isDark());
		Vec3 moved = position().subtract(xo, yo, zo);
		stance.tick(mode, held++, moved, yBodyRot, Mth.wrapDegrees(yBodyRot - yBodyRotO), aim() == null ? 0 : side(), isDark());
		fired++;
		if (mode == Mode.TAKE_OFF && held == 4) {
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9f, 0.6f, false);
			SuitFlight.dust(level(), position(), 16, 0.1);
		}
		if (mode == Mode.TOUCH && held == 1) {
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.9f, 0.7f, false);
			SuitFlight.dust(level(), position(), 20, 0.12);
		}
		if (mode == Mode.APART) {
			if (!sight.isEmpty()) for (SuitPart part : parts()) {
				Frame now = sight.at(part, tickCount);
				SuitAloft.hiss(this, now, false);
				SuitAloft.burn(now, sight.at(part, tickCount + 1).at().subtract(now.at()), false);
			}
		} else if (mode != Mode.GROUND) {
			Frame now = look(1f);
			SuitAloft.burn(now, moved, true);
			if (now.thrust() > 0.05f) show.flies(this, now.thrust());
		}
	}

	/** What only the client can show of it. */
	public interface Show {
		/** @param at what it hits */
		void fires(SuitSentry suit, Vec3 at);

		/** Every tick, for as long as it does. */
		void flies(SuitSentry suit, float thrust);
	}

	public static Show show = new Show() {
		@Override
		public void fires(SuitSentry suit, Vec3 at) {
		}

		@Override
		public void flies(SuitSentry suit, float thrust) {
		}
	};

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player.getItemInHand(hand).getItem() instanceof ArcReactorItem) { // whoever clicks, or it would go into their own chest
			if (player instanceof ServerPlayer server) equip(server, hand);
			return InteractionResult.SUCCESS;
		}
		if (!belongsTo(player)) return InteractionResult.PASS;
		if (isDark() && !isBusy() && !isRemoved() && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
			if (player instanceof ServerPlayer) for (ItemStack piece : takeApart()) player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY);
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer server && !isRemoved() && (!isBusy() || phase() == Phase.OPEN) && getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem) {
			if (isBolted(player)) server.sendOverlayMessage(Component.translatable("message.mcu.carrier_busy"));
			else if (!isHulkbuster() && mode() != Mode.GROUND) mind.welcome(server);
			else if (!isHulkbuster()) begin(Phase.ENTER, player);
			else if (Hulkbuster.wearsAll(player, Phase2Suits.MARK_43) && ArcReactor.inChest(player) == null) server.sendOverlayMessage(Component.translatable("message.mcu.no_reactor"));
			else if (canBoard(server)) begin(Phase.BOARD, player);
			else server.sendOverlayMessage(Component.translatable("message.mcu.carrier_mark43"));
		}
		return InteractionResult.SUCCESS;
	}

	/** With the reactor that player holds, for the one it has. Dark or not: that is how it comes back to life. */
	private void equip(ServerPlayer player, InteractionHand hand) {
		if (isRemoved() || !isAlive() || isBusy()) return;
		if (!belongsTo(player)) {
			SuitReactor.notTheirs(player);
			return;
		}
		mind.settle(); // with what it has had so far
		ItemStack chest = getItemBySlot(EquipmentSlot.CHEST).copy();
		if (!SuitReactor.give(player, hand, chest)) return;
		setItemSlot(EquipmentSlot.CHEST, chest);
		SuitReactor.sound(player.level(), this);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.storeNullable("dock", BlockPos.CODEC, dock);
		if (isHulkbuster()) return;
		mind.settle();
		output.store("task", SuitTask.CODEC, task());
		output.putInt("mode", (mode() == Mode.TAKE_OFF || mode() == Mode.LANDING ? Mode.FLYING : mode() == Mode.TOUCH ? Mode.GROUND : mode()).ordinal());
		output.putInt("shots", shots);
		output.putBoolean("dark", isDark());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		dock = input.read("dock", BlockPos.CODEC).orElse(null);
		if (isHulkbuster()) {
			entityData.set(PHASE, Phase.OPEN.ordinal());
			return;
		}
		input.read("task", SuitTask.CODEC).ifPresent(task -> mind.become(task.isCalled() ? SuitTask.home() : task)); // nobody is left who called it
		setMode(Mode.values()[Math.clamp(input.getIntOr("mode", 0), 0, Mode.values().length - 1)]);
		shots = input.getIntOr("shots", 0);
		if (isNoGravity()) {
			setNoGravity(false);
			setMode(Mode.FLYING);
		}
		entityData.set(DARK, mode() == Mode.GROUND && (SuitCharge.get(getItemBySlot(EquipmentSlot.CHEST)) == 0 || input.getBooleanOr("dark", false))); // it waits for its reactor to have given enough
	}
}
