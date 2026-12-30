package com.mcumod.phases.stark.station;

import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.TripSequence;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.SuitCharge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A suit between a station and its owner, one way or the other, or one part of a suit that comes apart: those have a trip each. It has the
 * pieces from the tick they leave the one until they reach the other.
 */
final class Trip implements TripSequence.Sight {

	static final Codec<Trip> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("owner").forGetter(t -> t.owner),
			Codec.STRING.fieldOf("suit").forGetter(t -> t.suit),
			BlockPos.CODEC.fieldOf("station").forGetter(t -> t.station),
			ItemStack.CODEC.listOf().fieldOf("pieces").forGetter(t -> t.pieces),
			Codec.INT.xmap(n -> TripSequence.Phase.values()[Math.clamp(n, 0, TripSequence.Phase.values().length - 1)], TripSequence.Phase::ordinal).fieldOf("phase").forGetter(t -> t.sequence.phase()),
			Codec.INT.optionalFieldOf("left", 0).forGetter(t -> t.sequence.left()),
			SuitTask.CODEC.optionalFieldOf("errand").forGetter(t -> Optional.ofNullable(t.errand)),
			UUIDUtil.CODEC.optionalFieldOf("towards").forGetter(t -> Optional.ofNullable(t.towards)),
			Codec.BOOL.optionalFieldOf("whole", false).forGetter(t -> t.whole),
			Codec.BOOL.optionalFieldOf("pod", false).forGetter(t -> t.pod)).apply(i, Trip::new));

	final UUID owner;
	final String suit;
	/** Null if there is no such suit any more. */
	final SuitDefinition kind;
	/** Where it comes from, then where it goes. */
	BlockPos station;
	final List<ItemStack> pieces;
	final TripSequence sequence;
	/** While the station still has them: the parts that are asked for, and where the battery that pays has to be looked for, or null. */
	private Set<SuitPart> wanted = Set.of();
	private BlockPos battery;
	/** Seen on its way up or down, or null. Never saved. */
	SuitFlight picture;
	/** Kept to come down there, and how it is turned then. */
	Vec3 room;
	float facing;
	/** Where it was when it was sent back, or null. */
	Vec3 from;
	/** What the suit was asked to do once it is there, or null: it only comes. */
	SuitTask errand;
	/** Whoever it goes to, or null for its owner. */
	UUID towards;
	/** One of those that come apart, but all of it together. */
	boolean whole;
	/** In its pod, from its ramp or back to it: it is not seen on the way, and shuts on its owner as it reaches them. */
	final boolean pod;
	/** Its parts on their way down, when it is seen in as many. Never saved. */
	final List<SuitFlight> swarm = new ArrayList<>();
	/** Only while it ticks. */
	private Stations stations;
	private ServerLevel level;

	private Trip(UUID owner, String suit, BlockPos station, List<ItemStack> pieces, TripSequence.Phase phase, int left, Optional<SuitTask> errand, Optional<UUID> towards, boolean whole, boolean pod) {
		this.owner = owner;
		this.suit = suit;
		this.kind = Suits.byId(suit);
		this.station = station;
		this.pieces = new ArrayList<>(pieces);
		this.errand = errand.orElse(null);
		this.towards = towards.orElse(null);
		this.whole = whole;
		this.pod = pod;
		this.sequence = TripSequence.restore(phase, pod || isApart(), left);
		if (this.errand != null && this.errand.isCalled()) turnBack(); // nobody is left who called it
	}

	private Trip(UUID owner, SuitDefinition kind, BlockPos station, List<ItemStack> pieces, TripSequence sequence) {
		this(owner, kind, station, pieces, sequence, false);
	}

	private Trip(UUID owner, SuitDefinition kind, BlockPos station, List<ItemStack> pieces, TripSequence sequence, boolean pod) {
		this.pod = pod;
		this.owner = owner;
		this.suit = kind.id();
		this.kind = kind;
		this.station = station;
		this.pieces = new ArrayList<>(pieces);
		this.sequence = sequence;
	}

	/** Asks for a suit, still in its station. */
	static Trip call(UUID owner, SuitDefinition kind, BlockPos from) {
		return new Trip(owner, kind, from, List.of(), TripSequence.call(false));
	}

	/** Asks for some parts. @param battery the station of the torso, if that has to be loaded too */
	static Trip call(UUID owner, SuitDefinition kind, BlockPos from, Set<SuitPart> wanted, BlockPos battery) {
		Trip trip = new Trip(owner, kind, from, List.of(), TripSequence.call(true));
		trip.wanted = wanted;
		trip.battery = battery;
		return trip;
	}

	/** One part that has just left its station. */
	static Trip come(UUID owner, SuitDefinition kind, BlockPos from, ItemStack part, int way) {
		return new Trip(owner, kind, from, List.of(part), TripSequence.come(true, way));
	}

	/** One that has just left the ground, with something to do. @param back where it goes if that cannot be */
	static Trip dispatch(UUID owner, SuitDefinition kind, BlockPos back, List<ItemStack> pieces, Vec3 from, int way) {
		Trip trip = new Trip(owner, kind, back, pieces, TripSequence.come(false, way));
		trip.from = from;
		return trip;
	}

	/** All of its parts together: only where it is seen are there as many. */
	Trip asOne() {
		whole = true;
		wanted = Set.of();
		sequence.together();
		return this;
	}

	/** What it is sent for, and to whom. */
	Trip on(SuitTask errand, UUID towards) {
		this.errand = errand;
		this.towards = towards;
		return this;
	}

	static Trip send(UUID owner, SuitDefinition kind, BlockPos to, List<ItemStack> pieces, Vec3 from, TripSequence sequence) {
		Trip trip = new Trip(owner, kind, to, pieces, sequence);
		trip.from = from;
		return trip;
	}

	/** In its pod. @param back to its ramp, instead of to its owner */
	static Trip inPod(UUID owner, SuitDefinition kind, BlockPos ramp, List<ItemStack> pieces, int way, boolean back) {
		return new Trip(owner, kind, ramp, pieces, back ? TripSequence.send(true, way) : TripSequence.come(true, way), true);
	}

	/** It is one part, on its own. */
	boolean isApart() {
		return kind != null && kind.travelsInPieces() && !whole;
	}

	/** What it has, or asks for. */
	Set<SuitPart> parts() {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (ItemStack piece : pieces) parts.addAll(SuitParts.of(piece));
		parts.addAll(wanted);
		return parts;
	}

	ItemStack chest() {
		return pieces.stream().filter(SuitCharge::isIn).findFirst().orElse(ItemStack.EMPTY);
	}

	boolean isFor(ServerPlayer player, SuitDefinition suit) {
		return owner.equals(player.getUUID()) && kind == suit;
	}

	/** Null when they are not there to be reached. */
	ServerPlayer master(ServerLevel level) {
		return level.getPlayerByUUID(owner) instanceof ServerPlayer player && player.isAlive() ? player : null;
	}

	/** Whoever it goes to; null when they are not there to be reached. */
	LivingEntity goesTo(ServerLevel level) {
		if (towards == null) return master(level);
		return level.getEntity(towards) instanceof LivingEntity one && one.isAlive() && !one.isSpectator() ? one : null;
	}

	/** Nothing to do there any more: back to a station. */
	void turnBack() {
		errand = null;
		towards = null;
		sequence.turnBack();
	}

	TripSequence.Step tick(Stations stations, ServerLevel level) {
		this.stations = stations;
		this.level = level;
		return sequence.tick(this);
	}

	/** Seen from there, close enough to go on from where it is. */
	boolean isSeenFrom(Vec3 place) {
		return picture != null && !picture.isOver() && picture.now().at().distanceTo(place) < SuitFlight.SIGHT;
	}

	/** Goes up again if it was coming down. Whoever looks sees it go. */
	void climb(Vec3 towards) {
		if (picture != null && !picture.isOver()) picture.climb(towards);
		for (SuitFlight part : swarm) if (!part.isOver()) part.climb(towards);
		swarm.clear();
	}

	// ------------------------------------------------------------------------------------------------ what it sees

	@Override
	public boolean isOwnerThere() {
		return goesTo(level) != null;
	}

	@Override
	public boolean isStationLoaded() {
		boolean paid = battery == null || Stations.load(level, battery);
		return Stations.load(level, station) && paid;
	}

	@Override
	public boolean isStationFree() {
		return stations.takes(level, station, owner, kind, parts(), this);
	}

	@Override
	public boolean findStation() {
		BlockPos next = stations.home(owner, kind, parts(), SuitCharge.home(chest()), level, station, this);
		if (next == null) return false;
		station = next;
		return true;
	}

	@Override
	public boolean findRoom() {
		room = errand != null && errand.isCalled() ? SuitSentry.roomAround(goesTo(level), stations.kept(this)) : SuitSentry.roomNextTo(goesTo(level), stations.kept(this));
		return room != null;
	}

	@Override
	public boolean isRoomFree() {
		return SuitSentry.isRoom(level, room);
	}
}
