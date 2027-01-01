package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.ward.Lent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleSidedEnergyContainer;

/**
 * The four pieces of one suit, standing there, and the current that goes into it, or into its repair ({@link StationRepair}). They are moved,
 * never copied, and whatever changes is told to {@link Stations}, which knows about it while this place is not loaded.
 */
public class SuitStationBlockEntity extends BlockEntity {

	/** Put there by a command: anybody's until somebody uses it. */
	private static final UUID NOBODY = new UUID(0, 0);
	/** Ticks the lamps outlast the current, which comes in bits. */
	private static final int LINGER = 20;
	private static final int SYNC = 10;
	/** Ticks a suit takes to go through the floor. */
	private static final int LIFT = 24;
	/** Ticks one stands in the middle before the suit opens: not for who only walks over it. */
	private static final int SETTLED = 6;
	/** Whoever is on the platform already has to leave it first. */
	private static final int STAYS = Integer.MIN_VALUE;

	private final NonNullList<ItemStack> rack = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);
	private final Stored stored = new Stored();
	private UUID owner = NOBODY;
	private String ownerName = "";
	/** Known on both sides: it has current, and it goes into the suit. */
	private boolean live, charging;
	/** When there last was some, and when some last went in. */
	private long fed = Long.MIN_VALUE / 2, filled = Long.MIN_VALUE / 2;
	private final StationRepair repair = new StationRepair(this);
	/** Known on both sides: the piece that is being repaired, by number, or -1. */
	private int repairing = -1;
	/** Told last: to the clients, to comparators. */
	private int shown = -1, shownState, signal;
	/** Ticks each player has been standing in the middle, or {@link #STAYS}. */
	private final Map<UUID, Integer> guests = new HashMap<>();
	private final List<SuitAloft> visitors = new ArrayList<>();
	/** How often a suit went through its floor; for whoever looks, since when, and what goes down. */
	private int lifts = -1;
	private long lifted = Long.MIN_VALUE;
	private final NonNullList<ItemStack> sinking = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);

	private final class Stored extends SimpleSidedEnergyContainer {

		@Override
		public long getCapacity() {
			return StarkPower.STATION_CAPACITY;
		}

		@Override
		public long getMaxInsert(Direction side) {
			return StarkPower.STATION_CAPACITY;
		}

		@Override
		public long getMaxExtract(Direction side) {
			return 0;
		}

		@Override
		protected void onFinalCommit() {
			silently();
		}
	}

	public SuitStationBlockEntity(BlockPos pos, BlockState state) {
		this(StarkBlocks.STATION_ENTITY, pos, state);
	}

	SuitStationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	EnergyStorage power(Direction side) {
		return stored.getSideStorage(side);
	}

	/** Those a chest can stand against. */
	Collection<BlockPos> blocks() {
		return List.of(worldPosition, worldPosition.above());
	}

	/** What it holds is there to be charged and repaired. */
	boolean isWorking() {
		return true;
	}

	void put(SuitPiece piece, ItemStack stack) {
		rack.set(piece.ordinal(), stack);
	}

	/** What is left of an ingot goes into the suit. */
	void finish(ServerLevel server) {
		repair.finish(server);
	}

	/** Its sockets are behind and on both sides. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlockEntity((station, side) ->
				side == Direction.UP || side == Direction.DOWN || side == station.front() ? null : station.stored.getSideStorage(side), StarkBlocks.STATION_ENTITY);
	}

	// ------------------------------------------------------------------------------------------------ queries (both sides)

	public Direction front() {
		return getBlockState().getValue(SuitStationBlock.FACING);
	}

	/** Where the suit stands. */
	public Vec3 stand() {
		return Vec3.atBottomCenterOf(worldPosition).add(0, SuitStationBlock.FLOOR, 0);
	}

	public ItemStack piece(SuitPiece piece) {
		return rack.get(piece.ordinal());
	}

	public ItemStack chest() {
		return piece(SuitPiece.CHEST);
	}

	public boolean isEmpty() {
		return rack.stream().allMatch(ItemStack::isEmpty);
	}

	/** The one it holds, or null. */
	public SuitDefinition suit() {
		for (ItemStack piece : rack) if (piece.getItem() instanceof MarkSuitPieceItem item) return item.suit();
		return null;
	}

	/** One that goes on its own, or one that a platform or a ring of its base comes for. */
	public static boolean holds(SuitDefinition suit) {
		return suit.isAutonomous() || Phase1Suits.FIRST_SIX.contains(suit);
	}

	/** What there is of it. */
	public Set<SuitPart> parts() {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (ItemStack piece : rack) parts.addAll(SuitParts.of(piece));
		return parts;
	}

	/** Where that part of the suit is. */
	public Vec3 place(SuitPart part) {
		return part.place(stand(), front().toYRot(), SuitSentry.TALL, 1);
	}

	/** Nothing is missing. */
	public boolean isWhole() {
		return rack.stream().noneMatch(ItemStack::isEmpty) && !SuitParts.isShare(chest());
	}

	public boolean isLive() {
		return live;
	}

	public boolean isCharging() {
		return charging;
	}

	/** The piece that is being repaired at this moment, or null. */
	public SuitPiece repairing() {
		return repairing < 0 || repairing >= SuitPiece.values().length || piece(SuitPiece.values()[repairing]).isEmpty() ? null : SuitPiece.values()[repairing];
	}

	/** Why it is repaired or not, looked at now. */
	public RepairRules.State repairs(ServerLevel server) {
		return repair.look(server, hasCurrent(server), isLow());
	}

	/** What the suit in there is repaired with, right after {@link #repairs}. */
	public Component repairMetal(ServerLevel server) {
		return repair.metal(server);
	}

	/** There is some, or was a moment ago. */
	public boolean hasCurrent(ServerLevel server) {
		return server.getGameTime() - fed < LINGER;
	}

	/** Its battery comes before anything else. */
	private boolean isLow() {
		return SuitCharge.isIn(chest()) && SuitCharge.ratio(chest()) < RepairRules.CHARGE_FIRST;
	}

	/** What is left of its most worn piece, out of a hundred. */
	public int state() {
		return rack.stream().filter(piece -> !piece.isEmpty()).mapToInt(SuitReport::state).min().orElse(100);
	}

	/** Those of a player around them whose land is loaded, the nearest first. */
	public static List<SuitStationBlockEntity> around(Player player, double range) {
		List<SuitStationBlockEntity> found = new ArrayList<>();
		for (int x = Mth.floor(player.getX() - range) >> 4; x <= Mth.floor(player.getX() + range) >> 4; x++) {
			for (int z = Mth.floor(player.getZ() - range) >> 4; z <= Mth.floor(player.getZ() + range) >> 4; z++) {
				LevelChunk chunk = player.level().getChunkSource().getChunkNow(x, z);
				if (chunk == null) continue;
				for (BlockEntity block : chunk.getBlockEntities().values()) {
					if (block instanceof SuitStationBlockEntity station && !station.isRemoved() && station.belongsTo(player) && station.stand().closerThan(player.position(), range)) found.add(station);
				}
			}
		}
		found.sort(Comparator.comparingDouble(station -> station.stand().distanceToSqr(player.position())));
		return found;
	}

	public UUID owner() {
		return owner;
	}

	/** For whoever looks: a suit or a part of one that is leaving or coming, for which the holders open. */
	public void visit(SuitAloft one) {
		if (!visitors.contains(one)) visitors.add(one);
	}

	/** How far the holders are open, 0 to 1. */
	public float holders(float partial) {
		visitors.removeIf(one -> one.isRemoved() || !worldPosition.equals(one.dock()));
		float open = 0;
		for (SuitAloft one : visitors) open = Math.max(open, one.holders(partial));
		return open;
	}

	public boolean belongsTo(Player player) {
		return owner.equals(player.getUUID());
	}

	public int signal() {
		return StarkPower.signal(SuitCharge.isIn(chest()), SuitCharge.get(chest()), StarkPower.SUIT_CAPACITY);
	}

	/** What is waiting to go into the suit. */
	public long energy() {
		return stored.amount;
	}

	/** Nothing in it, and nobody stepping in or out: a suit can come. */
	public boolean isFree() {
		return isEmpty() && isStill();
	}

	/** These parts can come: there is nothing, or the rest of a suit that comes apart. */
	public boolean takes(SuitDefinition suit, Set<SuitPart> parts) {
		return isStill() && (isEmpty() || suit == suit() && suit.travelsInPieces() && Collections.disjoint(parts(), parts));
	}

	private boolean isStill() {
		return level.getEntitiesOfClass(SuitSentry.class, new AABB(worldPosition).expandTowards(0, 1, 0), s -> worldPosition.equals(s.dock())).isEmpty();
	}

	// ------------------------------------------------------------------------------------------------ whose it is

	void belongTo(ServerPlayer player) {
		owner = player.getUUID();
		ownerName = player.getPlainTextName();
		changed();
	}

	/** Tells whoever may not whose it is. @return whether they may use it */
	boolean lets(ServerPlayer player) {
		if (owner.equals(NOBODY)) belongTo(player);
		if (belongsTo(player)) return true;
		return refuse(player, Component.translatable("message.mcu.suit_station.theirs", ownerName));
	}

	static boolean refuse(ServerPlayer player, Component why) {
		player.sendOverlayMessage(why);
		return false;
	}

	private static Component words(String key, Object... with) {
		return Component.translatable("message.mcu.suit_station." + key, with);
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/** Moves one piece out of the hand. */
	boolean hang(ServerPlayer player, ItemStack stack) {
		if (!lets(player)) return false;
		MarkSuitPieceItem item = (MarkSuitPieceItem) stack.getItem();
		if (Lent.is(stack)) return false;
		if (!holds(item.suit())) return refuse(player, words("not_that_one"));
		if (suit() != null && suit() != item.suit() || isEmpty() && !isFree()) return refuse(player, words("taken"));
		int slot = item.piece().ordinal();
		if (rack.get(slot).isEmpty()) {
			rack.set(slot, stack.split(1));
		} else { // a gauntlet that was away
			ItemStack joined = SuitParts.join(rack.get(slot), stack);
			if (joined.isEmpty()) return refuse(player, words("has_it"));
			rack.set(slot, joined);
			stack.shrink(1);
		}
		sound(true);
		changed();
		return true;
	}

	/** With an arc reactor in hand: for the suit that is there, and never for the chest of whoever clicks. */
	void equip(ServerPlayer player, InteractionHand hand) {
		if (!lets(player) || player.isSpectator() || !SuitReactor.give(player, hand, chest())) return;
		level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 1.6f);
		changed();
	}

	/** With nothing in the hand. */
	void use(ServerPlayer player) {
		if (!lets(player) || player.isSpectator()) return;
		if (player.isShiftKeyDown()) {
			unhang(player);
		} else if (isEmpty()) {
			if (!isFree()) return;
			if (!wearsOne(player)) player.sendOverlayMessage(words("empty", stored.amount, stored.getCapacity()));
			else if (player.position().distanceTo(stand()) > 3) player.sendOverlayMessage(words("closer"));
			else walkOut(player);
		} else if (!isWhole()) {
			player.sendOverlayMessage(words("incomplete"));
		} else if (!suit().isAutonomous()) {
			player.sendOverlayMessage(words("by_machine"));
		} else if (!level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(stand().add(0, 0.01, 0)))) {
			player.sendOverlayMessage(words("no_room"));
		} else {
			walkIn(player);
		}
	}

	/** The top piece first. */
	void unhang(ServerPlayer player) {
		for (int i = rack.size() - 1; i >= 0; i--) {
			ItemStack piece = rack.get(i);
			if (piece.isEmpty()) continue;
			rack.set(i, ItemStack.EMPTY);
			player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY);
			sound(false);
			changed();
			return;
		}
	}

	/** The suit takes its pieces and opens: from here on it is any other suit that stands, and comes back if nobody gets in. */
	private void walkIn(ServerPlayer player) {
		List<ItemStack> pieces = List.copyOf(rack);
		if (!SuitSentry.openFor((ServerLevel) level, player, this, pieces)) return;
		clear();
		changed();
	}

	private static boolean wearsOne(Player player) {
		ItemStack chest = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST));
		return SuitCharge.isIn(chest) && !Lent.is(chest);
	}

	/** The other way round: it opens on the platform, and stays there once its wearer is out. */
	private void walkOut(ServerPlayer player) {
		if (SuitCarrier.isDelivering(player)) return; // the rest of it first
		guests.put(player.getUUID(), STAYS);
		SuitSentry.stepOutInto((ServerLevel) level, player, this);
	}

	/** Has just closed on somebody, right here: they are not to be let out at once. */
	public void keep(Player player) {
		guests.put(player.getUUID(), STAYS);
	}

	/** Standing in the middle is enough. */
	void welcome(ServerLevel server) {
		AABB platform = new AABB(worldPosition).setMaxY(worldPosition.getY() + 1.2);
		List<ServerPlayer> here = server.getEntitiesOfClass(ServerPlayer.class, platform, p -> p.isAlive() && !p.isSpectator());
		if (here.isEmpty()) {
			guests.clear();
			return;
		}
		stored.amount -= com.mcumod.phases.octopus.OctopusCharge.charge(here.stream().filter(this::belongsTo).toList(), stored.amount, server.getGameTime());
		guests.keySet().removeIf(id -> here.stream().noneMatch(p -> p.getUUID().equals(id)));
		boolean free = isEmpty();
		for (ServerPlayer player : here) {
			int since = guests.getOrDefault(player.getUUID(), player.tickCount < 2 * LINGER ? STAYS : 0);
			boolean middle = player.onGround() && !player.isShiftKeyDown() && player.position().distanceTo(stand()) < 0.35;
			if (!free) since = STAYS;
			else if (since != STAYS) since = middle ? since + 1 : 0;
			guests.put(player.getUUID(), since);
			if (since >= SETTLED && belongsTo(player) && wearsOne(player) && isFree()) walkOut(player);
		}
	}

	// ------------------------------------------------------------------------------------------------ pieces that come and go by themselves

	/**
	 * Takes in pieces of a suit of its owner, all of them or none: into an empty station, or next to the rest of a suit that comes apart. The
	 * caller has to let go of the pieces when it does.
	 */
	public boolean accept(UUID whose, List<ItemStack> pieces) {
		SuitDefinition suit = suit();
		if (suit != null && !suit.travelsInPieces() || !owner.equals(whose) || pieces.stream().allMatch(ItemStack::isEmpty)) return false;
		ItemStack[] places = rack.stream().map(stack -> stack.isEmpty() ? null : stack).toArray(ItemStack[]::new);
		for (ItemStack stack : pieces) {
			if (stack.isEmpty()) continue;
			if (!(stack.getItem() instanceof MarkSuitPieceItem item) || !holds(item.suit()) || suit != null && suit != item.suit()) return false;
			suit = item.suit();
			int slot = item.piece().ordinal();
			places[slot] = places[slot] == null ? stack : SuitParts.join(places[slot], stack);
			if (places[slot].isEmpty()) return false;
		}
		for (int i = 0; i < places.length; i++) if (places[i] != null) rack.set(i, places[i]);
		sound(true);
		changed();
		return true;
	}

	/** All there is, for a machine of its base. */
	public List<ItemStack> takeAll() {
		List<ItemStack> pieces = List.copyOf(rack);
		clear();
		changed();
		return pieces;
	}

	/** What it holds has just come up through the floor, or has gone down there. */
	void lift() {
		lifts = Math.max(0, lifts) + 1;
		level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.7f);
		changed();
	}

	/** Client: what goes down, until it is out of sight. */
	public ItemStack sinking(SuitPiece piece) {
		return isEmpty() && below(0) < 1 ? sinking.get(piece.ordinal()) : ItemStack.EMPTY;
	}

	/** Client: how far below its place that suit is, 0 to 1. */
	public float below(float partial) {
		if (level == null || lifted == Long.MIN_VALUE) return 0;
		float t = Mth.clamp((level.getGameTime() - lifted + partial) / LIFT, 0, 1), way = t * t * (3 - 2 * t);
		return isEmpty() ? way : 1 - way;
	}

	/** All four pieces, for a suit that is called and can pay for the way; empty if it is not there, not whole, or too low. */
	List<ItemStack> release(String wanted, long cost) {
		if (!isWhole() || !suit().id().equals(wanted) || !SuitCharge.spend(chest(), cost)) return List.of();
		List<ItemStack> pieces = new ArrayList<>(rack);
		clear();
		changed();
		return pieces;
	}

	/** One part of a suit that comes apart, on its own. */
	public ItemStack release(SuitPart part) {
		int slot = part.piece().ordinal();
		if (!SuitParts.of(rack.get(slot)).contains(part)) return ItemStack.EMPTY;
		ItemStack taken = SuitParts.take(rack.get(slot), part);
		if (rack.get(slot).isEmpty()) rack.set(slot, ItemStack.EMPTY);
		changed();
		return taken;
	}

	/** What coming costs a suit that is here. */
	public boolean pay(long cost) {
		if (!SuitCharge.spend(chest(), cost)) return false;
		changed();
		return true;
	}

	void clear() {
		for (int i = 0; i < rack.size(); i++) rack.set(i, ItemStack.EMPTY);
	}

	// ------------------------------------------------------------------------------------------------ ticking

	void tick(ServerLevel server) {
		long now = server.getGameTime();
		if (stored.amount > 0) fed = now;
		if (isWorking()) work(server, now);
		welcome(server);
		if (shown >= 0 && now % SYNC != 0) return;
		if (now % RepairRules.LOOK == 0) repair.tell(server);
		int percent = SuitCharge.percent(chest());
		boolean lit = hasCurrent(server), filling = now - filled < LINGER;
		if (lit == live && filling == charging && percent == shown && repair.working() == repairing && state() == shownState) return;
		live = lit;
		charging = filling;
		repairing = repair.working();
		changed();
	}

	/** The battery, then the piece that is most worn. */
	private void work(ServerLevel server, long now) {
		long wanted = repair.wants(server, hasCurrent(server), isLow());
		RepairRules.Share share = RepairRules.share(stored.amount, SuitCharge.isIn(chest()) ? StarkPower.SUIT_CAPACITY - SuitCharge.get(chest()) : 0, isLow(), wanted);
		long given = SuitCharge.add(chest(), share.battery());
		if (given > 0) filled = now;
		stored.amount -= given + share.repair();
		repair.work(server, share.repair());
		if (given > 0 || repair.working() >= 0) silently();
		if (now % SuitCharge.PERIOD == 0 && SuitCharge.regain(chest())) silently(); // its own reactor, whatever comes through the cables
	}

	/** On the side of whoever looks: a few small sparks where the piece is being repaired. */
	void glint(Level seen) {
		SuitPiece piece = repairing();
		if (piece == null || seen.getRandom().nextInt(RepairLight.SPARK) != 0) return;
		RepairLight light = RepairLight.of(piece);
		double angle = (seen.getRandom().nextDouble() - 0.5) * Math.PI; // not in the back, where the column is
		Vec3 ahead = front().getUnitVec3(), at = stand().add(ahead.scale(light.front(angle))).add(new Vec3(-ahead.z, 0, ahead.x).scale(light.side(angle)));
		seen.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + light.height(seen.getGameTime()), at.z, ahead.x * 0.04, 0.03, ahead.z * 0.04);
	}

	/** Nobody sees what is under it. */
	private boolean isOnFloor() {
		return level.getBlockState(worldPosition.below()).isSolidRender() && level.getBlockState(worldPosition.below(2)).isSolidRender();
	}

	/** To be saved, with nobody to tell. */
	private void silently() {
		if (level != null) level.blockEntityChanged(worldPosition);
	}

	/** Tells everybody: clients, comparators, and what is known of it from afar. */
	void changed() {
		if (!(level instanceof ServerLevel server)) return;
		silently();
		shown = SuitCharge.percent(chest());
		shownState = state();
		SuitCharge.setHome(chest(), GlobalPos.of(server.dimension(), worldPosition));
		if (!owner.equals(NOBODY)) Stations.of(server).remember(this);
		server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		int now = signal();
		if (now != signal) server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		signal = now;
	}

	void sound(boolean in) {
		level.playSound(null, worldPosition, in ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.8f, in ? 1.1f : 1.3f);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel server) {
			repair.finish(server);
			Containers.dropContents(level, pos, rack);
			clear();
			Stations.of(server).forget(pos);
		}
		super.preRemoveSideEffects(pos, state);
	}

	// ------------------------------------------------------------------------------------------------ persistence and sync

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, rack, true);
		out.putLong("Energy", stored.amount);
		out.store("owner", UUIDUtil.CODEC, owner);
		out.putString("owner_name", ownerName);
		repair.save(out);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		int lifts = in.getIntOr("lifts", 0);
		if (level != null && level.isClientSide() && this.lifts >= 0 && lifts != this.lifts && isOnFloor()) {
			lifted = level.getGameTime();
			for (int i = 0; i < rack.size(); i++) if (!rack.get(i).isEmpty()) sinking.set(i, rack.get(i));
		}
		this.lifts = lifts;
		clear();
		ContainerHelper.loadAllItems(in, rack);
		stored.amount = in.getLongOr("Energy", 0);
		owner = in.read("owner", UUIDUtil.CODEC).orElse(NOBODY);
		ownerName = in.getStringOr("owner_name", "");
		live = in.getBooleanOr("live", false);
		charging = in.getBooleanOr("charging", false);
		repairing = in.getIntOr("repairing", -1);
		repair.load(in);
		signal = signal();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveWithoutMetadata(registries);
		tag.putBoolean("live", live);
		tag.putBoolean("charging", charging);
		tag.putInt("repairing", repairing);
		tag.putInt("lifts", Math.max(0, lifts));
		return tag;
	}
}
