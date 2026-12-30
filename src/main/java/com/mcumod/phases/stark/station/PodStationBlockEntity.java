package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.PodFlight.Moving;
import com.mcumod.core.suit.PodFlight.Winding;
import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.PodSortie;
import com.mcumod.core.suit.PodSortie.Phase;
import com.mcumod.core.suit.PodSortie.Step;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.reborn.energy.api.EnergyStorage;

/**
 * The ramp of the pod of the Mark VII. It charges and repairs the suit in it as any station does, but the suit never leaves it on its own feet:
 * its pod takes it to its owner and brings it back ({@link PodSortie}).
 *
 * <p>The pieces are in here for as long as the pod is on its way out, and again from the moment it has them on its way home: those ways are only
 * pictures, and nothing is lost with them. A ramp whose suit is out waits for that one alone, by the mark its pieces have ({@link PodMark}).
 */
public class PodStationBlockEntity extends SuitStationBlockEntity implements PodSortie.Sight {

	/** On the server, as a pod leaves its ramp with its suit, or without it to take it back; and as it is back on it. */
	@FunctionalInterface
	public interface Moves {
		void pod(PodStationBlockEntity station, boolean leaves);
	}

	public static final Event<Moves> MOVES = EventFactory.createArrayBacked(Moves.class, all -> (station, leaves) -> {
		for (Moves one : all) one.pod(station, leaves);
	});

	public static final SuitDefinition SUIT = Phase1Suits.MARK_VII;
	/** Ticks between two looks at its blocks, and between two words that it has to go on. */
	private static final int LOOKS = 20, HOLDS = 40;
	/** Ticks the clock of whoever looks may be off. */
	private static final int LAG = 3;

	private final PodSortie sortie = new PodSortie();
	/** On the pieces of the suit it waits for, see {@link PodMark}; {@link PodMark#NONE} when it waits for none. */
	private UUID awaited = PodMark.NONE;
	/** Whoever the pod goes to, or comes from, and where they were last. */
	private int target = -1;
	private Vec3 at = Vec3.ZERO;
	private float yaw;
	/** What shows the pod around them, by number, or -1; and at what pace. */
	private int carrier = -1;
	private float pace = 1f;
	/** Where the pod has left its path, to go home or after whoever falls: for whoever has not seen it before. Null as long as it has not. */
	private Moving from;
	/** Its owner wants something of the pod as soon as it is back. */
	private boolean asked;
	/** Its blocks are being taken away; and whoever does gets it back. */
	private boolean gone, drops = true;

	public PodStationBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.POD_STATION_ENTITY, pos, state);
	}

	EnergyStorage socket(Direction side) {
		return power(side);
	}

	// ------------------------------------------------------------------------------------------------ queries (both sides)

	@Override
	public Direction front() {
		return getBlockState().getValue(PodStationBlock.FACING);
	}

	private BlockPos corner() {
		return PodCells.corner(worldPosition, front());
	}

	/** The middle of its foot, on the ground. */
	public Vec3 middle() {
		return PodCells.middle(corner());
	}

	@Override
	public Vec3 stand() {
		return middle().add(0, 0.3, 0);
	}

	/** Everything a chest can stand against. */
	@Override
	Collection<BlockPos> blocks() {
		return PodCells.all(corner());
	}

	/** From the space of the ramp, as {@link PodFlight} has it, to the axes of the world around {@link #middle}. */
	public Matrix4f turned() {
		return new Matrix4f().rotationY(-SuitPlatformBlock.quarters(front()) * (float) Math.PI / 2);
	}

	public PodSortie sortie() {
		return sortie;
	}

	/** Its suit is out, and it keeps its place. */
	public boolean isReserved() {
		return !PodMark.NONE.equals(awaited);
	}

	/** It has a pod: with its suit, or empty while it waits for that. */
	public boolean hasPod() {
		return !isEmpty() || isReserved();
	}

	/** On its ramp, for anybody to touch. */
	public boolean isPodThere() {
		return hasPod() && !sortie.phase().isOut();
	}

	/** By number: whoever the pod goes to or comes from, then what shows it around them; -1 for none. */
	public int target() {
		return target;
	}

	public int carrier() {
		return carrier;
	}

	/** Where that one stood when it was last told, and turned where to: they may be long to come for whoever has just arrived here. */
	public Vec3 at() {
		return at;
	}

	public float yaw() {
		return yaw;
	}

	/** Where the pod has begun the way it is on, in the space of the ramp; null when it is on its ramp, or was not told. */
	public Moving from() {
		return from;
	}

	UUID awaited() {
		return awaited;
	}

	/** What there is not of the suit in it. */
	public List<SuitPiece> missing() {
		List<SuitPiece> missing = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) if (piece(piece).isEmpty()) missing.add(piece);
		return missing;
	}

	/** "the helmet, the boots" */
	public static Component names(Collection<SuitPiece> pieces) {
		MutableComponent all = Component.empty();
		for (SuitPiece piece : pieces) all.append(all.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable("suit_missing.mcu." + piece.name().toLowerCase(java.util.Locale.ROOT)));
		return all;
	}

	private static Component words(String key, Object... with) {
		return Component.translatable("message.mcu.pod_station." + key, with);
	}

	/** Only the suit it waits for, or what is missing of the one that is there. */
	@Override
	public boolean takes(SuitDefinition suit, Set<SuitPart> parts) {
		return suit == SUIT && Collections.disjoint(parts(), parts);
	}

	// ------------------------------------------------------------------------------------------------ by hand

	@Override
	boolean hang(ServerPlayer player, ItemStack stack) {
		if (!lets(player)) return false;
		if (((MarkSuitPieceItem) stack.getItem()).suit() != SUIT) return refuse(player, words("only"));
		if (sortie.phase().isOut()) return refuse(player, words("out"));
		if (isEmpty() && isReserved() && !PodMark.is(stack, awaited)) return refuse(player, words("reserved"));
		if (!super.hang(player, stack)) return false;
		settle();
		return true;
	}

	/** The marks go once the pieces are in; and it waits for nothing any more once it has them all. */
	private void settle() {
		for (SuitPiece piece : SuitPiece.values()) PodMark.remove(piece(piece));
		if (isWhole()) awaited = PodMark.NONE;
		changed();
	}

	@Override
	void use(ServerPlayer player) {
		if (!lets(player) || player.isSpectator()) return;
		if (sortie.phase().isOut()) {
			refuse(player, words("out"));
		} else if (player.isShiftKeyDown()) {
			unhang(player);
			if (isEmpty() && isReserved()) awaited = PodMark.NONE; // its owner has it, by hand
			changed();
		} else if (isEmpty()) {
			refuse(player, words(isReserved() ? "waits" : "empty", energy(), StarkPower.STATION_CAPACITY));
		} else if (!missing().isEmpty()) {
			refuse(player, words("lacks", names(missing())));
		} else {
			refuse(player, words("ready", SuitCharge.percent(chest())));
		}
	}

	// ------------------------------------------------------------------------------------------------ pieces that come and go by themselves

	/** All of them or none, for whoever brings them from out of sight. */
	@Override
	public boolean accept(UUID whose, List<ItemStack> pieces) {
		if (!owner().equals(whose) || !(isReserved() ? PodMark.isOnAny(pieces, awaited) : isEmpty())) return false;
		for (ItemStack stack : pieces) if (!stack.isEmpty() && (!(stack.getItem() instanceof MarkSuitPieceItem item) || item.suit() != SUIT || !piece(item.piece()).isEmpty())) return false;
		receive(pieces, null);
		return true;
	}

	/** Each to its place, or to that player if something is there. */
	private void receive(List<ItemStack> pieces, ServerPlayer from) {
		for (ItemStack stack : pieces) {
			if (stack.isEmpty()) continue;
			SuitPiece piece = ((MarkSuitPieceItem) stack.getItem()).piece();
			if (piece(piece).isEmpty()) put(piece, stack);
			else if (from != null) from.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
			else Block.popResource(level, worldPosition.above(), stack);
		}
		sound(true);
		settle();
	}

	/** The whole suit, for good: it waits for this one from now on. */
	private List<ItemStack> release(ServerPlayer to) {
		SuitCharge.take(chest(), StarkPower.call(to.position().distanceTo(middle())));
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(piece(piece));
		clear();
		awaited = UUID.randomUUID();
		PodMark.put(pieces, awaited);
		return pieces;
	}

	// ------------------------------------------------------------------------------------------------ the pod

	/** Where the torso of that body is, from the space of the ramp. */
	private Matrix4f body() {
		return body(PodFlight.standing(yaw));
	}

	private Matrix4f body(Matrix4f held) {
		return turned().invert().translate(at.subtract(middle()).toVector3f()).mul(held);
	}

	private void aim(LivingEntity to) {
		target = to.getId();
		at = to.position();
		yaw = to.yBodyRot;
	}

	private boolean isAwake() {
		return level instanceof ServerLevel server && server.shouldTickBlocksAt(worldPosition);
	}

	/** It is on its way to its owner, or about to be. */
	boolean isBringing() {
		return comes() || asked && !isEmpty();
	}

	private boolean comes() {
		return sortie.phase() == Phase.BRINGS || sortie.phase() == Phase.DIVES;
	}

	/** The suit is there, whole, and can pay: its pod takes it to them, now or once it is back on its ramp. */
	void call(ServerPlayer player) {
		if (sortie.phase() == Phase.RETURNS || sortie.phase() == Phase.SERVES || sortie.phase() == Phase.FETCHES) {
			asked = true;
			return;
		}
		aim(player);
		carrier = -1;
		int crossing = isAwake() ? PodFlight.crossing(body(), Load.WHOLE) : 0;
		if (SuitCarrier.falls(player)) {
			sortie.leaves();
			deliver(player);
		} else if (crossing > 0) {
			sortie.brings(crossing);
		} else {
			double blocks = player.position().distanceTo(middle());
			Stations.of((ServerLevel) level).podLeaves(player.getUUID(), worldPosition, release(player), blocks);
			sortie.leaves();
		}
		starts();
	}

	/** What becomes of an order to take the suit back. */
	enum Fetch {
		/** It goes, or will once it is back; it already does. */
		COMES, ON_ITS_WAY,
		/** Out of sight from here. */
		AWAY
	}

	/** The empty pod goes to whoever, or whatever, has the suit on. */
	Fetch fetch(LivingEntity from) {
		if (sortie.phase() == Phase.FETCHES || asked) return Fetch.ON_ITS_WAY;
		if (!isAwake() || sortie.phase() == Phase.LEAVES || sortie.phase() == Phase.AFAR || sortie.phase() == Phase.DOWN) return Fetch.AWAY;
		if (sortie.phase().isOut()) {
			aim(from);
			asked = true;
			return Fetch.COMES;
		}
		aim(from);
		int crossing = PodFlight.crossing(PodFlight.comes(body(), Load.WHOLE));
		if (crossing <= 0) return Fetch.AWAY;
		carrier = -1;
		sortie.fetches(crossing);
		starts();
		return Fetch.COMES;
	}

	private void starts() {
		asked = false;
		pace = 1f;
		MOVES.invoker().pod(this, true);
		Stations.hold((ServerLevel) level, worldPosition);
		changed();
	}

	private void deliver(ServerPlayer player) {
		Component refusal = PodCalls.refusal(player, chest());
		if (refusal != null) { // since it was called: it goes home with it
			player.sendOverlayMessage(refusal);
			return;
		}
		SuitCarrier shows = SuitCarrier.deliver((ServerLevel) level, player, SUIT, release(player));
		carrier = shows == null ? -1 : shows.getId();
		if (shows != null) pace = shows.pace();
	}

	/** It is over them: the suit comes off, into the pod. */
	private void store() {
		SuitCarrier shows = null;
		if (whom() instanceof ServerPlayer player) {
			if (SuitCarrier.isPlaying(player) || SuitCarrier.isDelivering(player)) return;
			List<ItemStack> off = PodCalls.strip(player);
			receive(off, player);
			UnderSuit.update(player);
			shows = SuitCarrier.fold((ServerLevel) level, player, SUIT, off);
		} else if (whom() instanceof SuitSentry standing && level.getPlayerByUUID(owner()) instanceof Player owner) {
			List<ItemStack> off = standing.takeApart();
			receive(off, null);
			shows = SuitCarrier.takeAway((ServerLevel) level, owner, SUIT, standing, off);
		}
		carrier = shows == null ? -1 : shows.getId();
	}

	private void landed() {
		target = carrier = -1;
		MOVES.invoker().pod(this, false);
		if (!asked) return;
		asked = false;
		if (!(level.getPlayerByUUID(owner()) instanceof ServerPlayer owner)) return;
		if (isEmpty()) PodCalls.fetch(owner);
		else PodCalls.tell(owner, Stations.of((ServerLevel) level).callPod(owner));
	}

	private Entity whom() {
		return target < 0 ? null : level.getEntity(target);
	}

	// ------------------------------------------------------------------------------------------------ what it sees

	@Override
	public boolean isThere() {
		if (!(whom() instanceof LivingEntity one) || !one.isAlive() || one.isSpectator()) return false;
		if (sortie.phase() != Phase.FETCHES) return one.getUUID().equals(owner());
		return one instanceof Player player ? PodCalls.wears(player, awaited) : one instanceof SuitSentry suit && PodCalls.isIn(suit, awaited);
	}

	@Override
	public boolean isFalling() {
		return whom() instanceof Player player && SuitCarrier.falls(player);
	}

	@Override
	public boolean falls(int ticks) {
		return whom() instanceof Player player && SuitCarrier.falls(player, ticks);
	}

	@Override
	public boolean isCarried() {
		return carrier >= 0 && level.getEntity(carrier) instanceof SuitCarrier shows && shows.isPodAround();
	}

	@Override
	public int dive() {
		if (!(whom() instanceof Player player)) return 0;
		from = where();
		return SuitCarrier.dive(player, from, body(PodFlight.falling(yaw)));
	}

	@Override
	public int crossing() {
		from = where();
		return sortie.phase() == Phase.SERVES ? PodFlight.crossing(from) : PodFlight.back(from);
	}

	/** Where the pod is as far as the server knows, and how it goes: as whoever looks on sees it, but for what they make of whoever turns. */
	private Moving where() {
		int ticks = sortie.ticks(), crossing = sortie.crossing();
		return switch (sortie.phase()) {
			case BRINGS -> passes(at -> PodFlight.to(at, crossing, body(), Load.WHOLE, 1f), ticks);
			case FETCHES -> passes(at -> PodFlight.fetch(at, crossing, PodFlight.comes(body(), Load.WHOLE)), ticks);
			case DIVES -> {
				Moving left = from;
				yield passes(at -> PodFlight.dives(at, crossing, left, body(PodFlight.falling(yaw)), 0f, new Winding()), ticks);
			}
			default -> isEmpty() ? PodFlight.serves(carrier < 0 ? 0f : ticks * pace, 1, body(), Load.WHOLE) : PodFlight.serves(carrier < 0 ? 0f : PodSequence.GONE - ticks, -1, body(), Load.WHOLE);
		};
	}

	private static Moving passes(IntFunction<Matrix4f> way, int ticks) {
		return Moving.between(way.apply(Math.max(0, ticks - 1)), way.apply(ticks));
	}

	// ------------------------------------------------------------------------------------------------ ticking

	/** Only what stands on its ramp is charged and repaired. */
	@Override
	boolean isWorking() {
		return !sortie.phase().isOut();
	}

	@Override
	void tick(ServerLevel server) {
		if (server.getGameTime() % LOOKS == 0 && !stands(server)) {
			dismantle(server);
			return;
		}
		if (sortie.phase().isOut()) {
			if (whom() instanceof LivingEntity one) aim(one);
			if (server.getGameTime() % HOLDS == 0) Stations.hold(server, worldPosition);
			Phase before = sortie.phase();
			Step step = sortie.tick(this);
			switch (step) {
				case DELIVER -> deliver((ServerPlayer) whom());
				case STORE -> store();
				case LANDED -> landed();
				case NONE -> {
				}
			}
			if (sortie.phase() != before) changed();
		}
		super.tick(server);
	}

	/** Nobody steps in or out of it here. */
	@Override
	void welcome(ServerLevel server) {
	}

	/** On the side of whoever looks. */
	public void follow() {
		sortie.follow();
	}

	/** On that side too: whoever it goes to has died, and that may be known well before what this ramp makes of it. @param at, yaw where they were */
	public void turnBack(Vec3 at, float yaw) {
		this.at = at;
		this.yaw = yaw;
		sortie.turnBack(this);
	}

	// ------------------------------------------------------------------------------------------------ one thing of twelve blocks

	private boolean stands(ServerLevel server) {
		BlockPos corner = corner();
		for (BlockPos pos : PodCells.all(corner)) if (server.isLoaded(pos) && server.getBlockState(pos) != PodStationBlock.at(pos.subtract(corner), front())) return false;
		return true;
	}

	void brokenBy(Player player) {
		drops = !player.isCreative() && player.hasCorrectToolForDrops(getBlockState());
	}

	/** What is left of it goes, and it is given back once. */
	void dismantle(ServerLevel server) {
		if (gone) return;
		gone = true;
		BlockPos corner = corner();
		if (drops) Block.popResource(server, worldPosition.above(), new ItemStack(StarkBlocks.POD_STATION));
		for (BlockPos pos : PodCells.all(corner)) if (server.getBlockState(pos) == PodStationBlock.at(pos.subtract(corner), front())) server.removeBlock(pos, false);
	}

	/** Its pod may be away: its owner has their suit as if there had never been a ramp. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		Phase phase = sortie.phase();
		ServerPlayer owner = level instanceof ServerLevel server && server.getPlayerByUUID(owner()) instanceof ServerPlayer player && player.isAlive() ? player : null;
		if (owner != null && comes() && !isEmpty() && PodCalls.refusal(owner, chest()) == null) {
			finish((ServerLevel) level);
			List<ItemStack> pieces = release(owner);
			for (ItemStack piece : pieces) PodMark.remove(piece);
			SuitCarrier.deliver((ServerLevel) level, owner, SUIT, pieces);
		} else if (owner != null && phase.isOut() && !isEmpty()) {
			finish((ServerLevel) level);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) if (!piece(piece).isEmpty()) pieces.add(piece(piece));
			if (PodCalls.intoBracelets(owner, pieces)) clear();
		}
		sortie.stop();
		super.preRemoveSideEffects(pos, state);
		if (!(level instanceof ServerLevel server)) return;
		dismantle(server);
		if (owner != null && phase == Phase.FETCHES) SuitCarrierItem.storeNow(owner, SUIT);
	}

	// ------------------------------------------------------------------------------------------------ persistence and sync

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		if (isReserved()) out.store("awaited", UUIDUtil.CODEC, awaited);
	}

	/** On the server its pod is home: that is where the suit is, and nobody has seen it for a while. */
	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		awaited = in.read("awaited", UUIDUtil.CODEC).orElse(PodMark.NONE);
		target = in.getIntOr("target", -1);
		carrier = in.getIntOr("carrier", -1);
		at = new Vec3(in.getDoubleOr("x", 0), in.getDoubleOr("y", 0), in.getDoubleOr("z", 0));
		yaw = in.getFloatOr("yaw", 0f);
		Phase[] all = Phase.values();
		Phase phase = all[Math.clamp(in.getIntOr("phase", 0), 0, all.length - 1)];
		from = in.getIntArray("from").map(PodStationBlockEntity::read).orElse(null);
		int ticks = in.getIntOr("ticks", 0), crossing = in.getIntOr("crossing", 0);
		if (phase != sortie.phase() || crossing != sortie.crossing() || Math.abs(ticks - sortie.ticks()) > LAG) sortie.set(phase, ticks, crossing);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		tag.putInt("target", target);
		tag.putInt("carrier", carrier);
		if (target >= 0) {
			tag.putDouble("x", at.x);
			tag.putDouble("y", at.y);
			tag.putDouble("z", at.z);
			tag.putFloat("yaw", yaw);
		}
		tag.putInt("phase", sortie.phase().ordinal());
		tag.putInt("ticks", sortie.ticks());
		tag.putInt("crossing", sortie.crossing());
		if (from != null && (sortie.phase() == Phase.DIVES || sortie.phase() == Phase.RETURNS && sortie.crossing() > 0)) tag.putIntArray("from", write(from));
		return tag;
	}

	private static int[] write(Moving from) {
		float[] all = new float[20];
		from.pod().get(all);
		all[16] = from.speed().x;
		all[17] = from.speed().y;
		all[18] = from.speed().z;
		all[19] = from.spin();
		int[] bits = new int[all.length];
		for (int i = 0; i < all.length; i++) bits[i] = Float.floatToIntBits(all[i]);
		return bits;
	}

	private static Moving read(int[] bits) {
		if (bits.length != 20) return null;
		float[] all = new float[bits.length];
		for (int i = 0; i < all.length; i++) all[i] = Float.intBitsToFloat(bits[i]);
		return new Moving(new Matrix4f().set(all), new Vector3f(all[16], all[17], all[18]), all[19]);
	}
}
