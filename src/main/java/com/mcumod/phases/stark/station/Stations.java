package com.mcumod.phases.stark.station;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.TripSequence;
import com.mcumod.core.suit.TripSequence.Phase;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.stark.ward.Wards;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * The stations of a level, whether their land is loaded or not, and the suits that are on their way to or from one.
 *
 * <p>A suit that is called is in its station until the land there is loaded; then, within one tick, its pieces go from the block to the
 * {@link Trip} saved here; and within another, from there to what stands next to its owner. In between nothing of it is in the world but a
 * picture ({@link SuitFlight}): there is no land to cross, and nothing to lose with it. The same the other way. The parts of a suit that comes
 * apart each have their own trip: they leave, come and go back without the others, to and from as many stations as it takes.
 */
public final class Stations extends SavedData {

	private static final Codec<Stations> CODEC = RecordCodecBuilder.create(i -> i.group(
			KnownStation.CODEC.listOf().fieldOf("stations").forGetter(s -> List.copyOf(s.known.values())),
			Trip.CODEC.listOf().optionalFieldOf("trips", List.of()).forGetter(s -> s.trips.stream().filter(t -> t.sequence.phase().hasPieces()).toList())).apply(i, Stations::new));
	private static final SavedDataType<Stations> TYPE = new SavedDataType<>(McuMod.id("suit_stations"), () -> new Stations(List.of(), List.of()), CODEC, null);
	/** Only to look at that land: nothing happens there meanwhile. */
	private static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, McuMod.id("suit_station"), new TicketType(60, TicketType.FLAG_LOADING));
	/** Around a suit that is about to leave while its owner is there no more: that land goes on until it has. */
	private static final TicketType HOLD = Registry.register(BuiltInRegistries.TICKET_TYPE, McuMod.id("suit_leaves"), new TicketType(200, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION));
	/** Ticks between two parts that leave the same place; between two looks at what the panels are to show. */
	private static final int BETWEEN = 4, LOOK = 5;

	/** What becomes of a call. */
	public enum Answer {
		/** It is on oneself, or next to it. */
		HERE,
		COMING,
		/** Some of its parts are; its torso cannot pay for the others. */
		PARTLY,
		/** It already was. */
		ON_ITS_WAY,
		/** Too far for what is left in it. */
		NO_CHARGE,
		/** Its parts are there, but not its torso, which is what pays. */
		NO_TORSO,
		INCOMPLETE,
		/** Something worn is in its place. */
		TAKEN,
		/** There is no such suit in any station. */
		NONE
	}

	/** @param percent what is left in it; needed: what it would take, both out of a hundred */
	public record Reply(Answer answer, String suit, int percent, int needed) {

		private static final Reply NONE = new Reply(Answer.NONE, "", 0, 0);

		/** Not whole, and it can be told what is missing: that is in place of what it would take, below 0. @param mask see {@link SuitPart#mask} */
		static Reply lacks(SuitDefinition suit, int mask) {
			int missing = 0;
			for (SuitPiece piece : SuitPiece.values()) if (SuitPart.of(mask).stream().noneMatch(part -> part.piece() == piece)) missing |= 1 << piece.ordinal();
			return new Reply(Answer.INCOMPLETE, suit.id(), 0, -missing);
		}

		/** What is, if that is known. */
		public List<SuitPiece> missing() {
			return answer != Answer.INCOMPLETE || needed >= 0 ? List.of() : Stream.of(SuitPiece.values()).filter(piece -> (-needed >> piece.ordinal() & 1) != 0).toList();
		}

		/** All or some of it. */
		public boolean comes() {
			return answer == Answer.HERE || answer == Answer.COMING || answer == Answer.PARTLY;
		}

		/** What to tell its owner, nothing if they can see it. */
		public Component message() {
			Component name = Component.translatable("suit.mcu." + suit);
			return switch (answer) {
				case HERE -> Component.empty();
				case PARTLY -> words("partly", name, percent, needed);
				case NO_TORSO -> words("no_torso", name);
				case COMING -> words("coming", name);
				case ON_ITS_WAY -> words("on_its_way", name);
				case NO_CHARGE -> words("no_charge", name, percent, needed);
				case INCOMPLETE -> !missing().isEmpty() ? Component.translatable("message.mcu.pod_station.lacks", PodStationBlockEntity.names(missing())) : words("not_whole", name);
				case TAKEN -> Component.translatable("message.mcu.carrier_busy");
				case NONE -> Component.translatable("message.mcu.no_suit");
			};
		}
	}

	/** By place. */
	private final Map<BlockPos, KnownStation> known = new LinkedHashMap<>();
	private final List<Trip> trips = new ArrayList<>();

	private Stations(List<KnownStation> known, List<Trip> trips) {
		known.forEach(station -> this.known.put(station.pos(), station));
		this.trips.addAll(trips);
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> of(level).tick(level));
	}

	public static Stations of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	private static Component words(String key, Object... with) {
		return Component.translatable("message.mcu.suit_station." + key, with);
	}

	// ------------------------------------------------------------------------------------------------ what is known

	void remember(SuitStationBlockEntity station) {
		KnownStation now = KnownStation.of(station);
		if (!now.equals(known.put(now.pos(), now))) setDirty();
	}

	void forget(BlockPos pos) {
		if (known.remove(pos) != null) setDirty();
	}

	/** The ramp in this land that waits for the suit those pieces are of; null without one. */
	KnownStation ramp(UUID owner, List<ItemStack> pieces) {
		for (KnownStation one : of(owner)) if (one.isPod() && PodMark.isOnAny(pieces, one.pod().get())) return one;
		return null;
	}

	/** The ramp there if that land is loaded, or null. */
	PodStationBlockEntity pod(ServerLevel level, BlockPos pos) {
		return at(level, pos) instanceof PodStationBlockEntity ramp ? ramp : null;
	}

	/** All those of a player. */
	public List<KnownStation> of(UUID owner) {
		return known.values().stream().filter(s -> s.owner().equals(owner)).toList();
	}

	private List<KnownStation> nearest(UUID owner, Vec3 to) {
		return of(owner).stream().sorted(Comparator.comparingDouble(s -> s.pos().distToCenterSqr(to))).toList();
	}

	/** Ids of the suits of a player that are on their way, or have a part that is. */
	public List<String> travelling(UUID owner) {
		return trips.stream().filter(t -> t.owner.equals(owner) && t.sequence.phase().hasPieces()).map(t -> t.suit).distinct().toList();
	}

	/** The pieces that are on their way, for whoever counts them. */
	public Stream<ItemStack> inTransit() {
		return trips.stream().flatMap(t -> t.pieces.stream());
	}

	/** The one there if that land is loaded, or null. Drops what is known of it if it is gone. */
	private SuitStationBlockEntity at(ServerLevel level, BlockPos pos) {
		if (!isLoaded(level, pos)) return null;
		if (level.getBlockEntity(pos) instanceof SuitStationBlockEntity station) return station;
		forget(pos);
		return null;
	}

	private static boolean isLoaded(ServerLevel level, BlockPos pos) {
		return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
	}

	/** Asks for that land without waiting for it. @return whether it is there */
	static boolean load(ServerLevel level, BlockPos pos) {
		level.getChunkSource().addTicketWithRadius(TICKET, ChunkPos.containing(pos), 1);
		return isLoaded(level, pos);
	}

	/** What stands there goes on for ten seconds, whoever leaves. */
	public static void hold(ServerLevel level, BlockPos pos) {
		level.getChunkSource().addTicketWithRadius(HOLD, ChunkPos.containing(pos), 3); // what flies there may cross into the next chunk
	}

	/** As far as is known, these parts of a suit of that player can go there: nothing else is there or on its way, but the rest of a suit that comes apart. */
	boolean takes(ServerLevel level, BlockPos pos, UUID owner, SuitDefinition suit, Set<SuitPart> parts, Trip but) {
		if (known.get(pos) instanceof KnownStation ramp && ramp.isPod()) { // only for its own suit, that has to be there to be known
			return but != null && ramp.owner().equals(owner) && PodMark.isOnAny(but.pieces, ramp.pod().get()) && (!isLoaded(level, pos) || pod(level, pos) instanceof PodStationBlockEntity station && station.takes(suit, parts));
		}
		SuitStationBlockEntity station = at(level, pos);
		if (station != null && !station.takes(suit, parts)) return false;
		KnownStation there = known.get(pos);
		if (there == null || !there.owner().equals(owner)) return false;
		boolean apart = suit != null && suit.travelsInPieces();
		if (!there.isEmpty() && !(apart && there.suit().equals(suit.id()) && Collections.disjoint(SuitPart.of(there.mask()), parts))) return false;
		return trips.stream().noneMatch(t -> t != but && isGoingTo(t, pos) && !(apart && t.kind == suit && Collections.disjoint(t.parts(), parts)));
	}

	private static boolean isGoingTo(Trip trip, BlockPos pos) {
		return trip.sequence.phase().hasPieces() && !trip.sequence.phase().isComing() && trip.station.equals(pos);
	}

	/** Where a suit of that player could go, the nearest to that place; null if they have none free in this level. */
	public BlockPos nearestFree(UUID owner, ServerLevel level, BlockPos from) {
		return nearestFree(owner, level, from, null);
	}

	private BlockPos nearestFree(UUID owner, ServerLevel level, BlockPos from, Trip but) {
		return nearest(owner, Vec3.atCenterOf(from)).stream().map(KnownStation::pos).filter(pos -> takes(level, pos, owner, null, Set.of(), but)).findFirst().orElse(null);
	}

	/** Where that suit goes back to: the last station it was in if that is free, or the nearest that is; null if there is none. */
	public BlockPos home(SuitSentry suit) {
		if (suit.owner() != null && ramp(suit.owner(), suit.worn()) instanceof KnownStation ramp) return ramp.pos();
		ItemStack chest = suit.getItemBySlot(EquipmentSlot.CHEST);
		return suit.owner() == null || suit.suit() == null ? null : home(suit.owner(), suit.suit(), suit.parts(), SuitCharge.home(chest), (ServerLevel) suit.level(), suit.blockPosition(), null);
	}

	/** Where these parts go back to: next to the rest of their suit if it comes apart, or where it last was, or to the nearest station that is free. */
	BlockPos home(UUID owner, SuitDefinition suit, Set<SuitPart> parts, GlobalPos last, ServerLevel level, BlockPos from, Trip but) {
		BlockPos rest = rest(owner, suit, parts, last, level, from, but);
		return rest != null ? rest : nearestFree(owner, level, from, but);
	}

	/** The same, but nowhere it has nothing to do with. */
	private BlockPos rest(UUID owner, SuitDefinition suit, Set<SuitPart> parts, GlobalPos last, ServerLevel level, BlockPos from, Trip but) {
		if (suit != null && suit.travelsInPieces()) {
			Stream<BlockPos> there = nearest(owner, Vec3.atCenterOf(from)).stream().filter(s -> s.suit().equals(suit.id())).map(KnownStation::pos);
			Stream<BlockPos> soon = trips.stream().filter(t -> t != but && t.owner.equals(owner) && t.kind == suit && isGoingTo(t, t.station)).map(t -> t.station);
			BlockPos with = Stream.concat(there, soon).filter(pos -> takes(level, pos, owner, suit, parts, but)).findFirst().orElse(null);
			if (with != null) return with;
			if (last == null && purse(level, owner, suit) instanceof Purse purse) last = purse.home;
		}
		return last != null && last.dimension() == level.dimension() && takes(level, last.pos(), owner, suit, parts, but) ? last.pos() : null;
	}

	/** Where one part of a suit that is worn goes when it is sent off alone; null for the pack of its owner. */
	public BlockPos backTo(ServerPlayer player, SuitDefinition suit, SuitPart part) {
		return rest(player.getUUID(), suit, Set.of(part), null, player.level(), player.blockPosition(), null);
	}

	// ------------------------------------------------------------------------------------------------ who pays

	/**
	 * The battery of a suit that comes apart: its torso, wherever that is.
	 *
	 * @param home where it was last charged, or null
	 * @param far  the station it is in when that is not loaded, and has to be before it can pay; null otherwise
	 */
	private record Purse(long charge, GlobalPos home, BlockPos far, LongPredicate pays) {

		static Purse of(ItemStack chest) {
			return new Purse(SuitCharge.get(chest), SuitCharge.home(chest), null, cost -> SuitCharge.spend(chest, cost));
		}
	}

	/** Null if it is nowhere to be found: in a chest, on the ground, in another dimension. */
	private Purse purse(ServerLevel level, UUID owner, SuitDefinition suit) {
		if (level.getPlayerByUUID(owner) instanceof ServerPlayer player) {
			ItemStack carried = ModularSuit.carried(player, suit, SuitPart.TORSO);
			if (!carried.isEmpty()) return Purse.of(carried);
			for (FlyingSuitPiece flying : level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, f -> f.belongsTo(player) && SuitParts.holds(f.getItem(), suit, SuitPart.TORSO))) {
				return new Purse(SuitCharge.get(flying.getItem()), SuitCharge.home(flying.getItem()), null, flying::spend);
			}
		}
		for (Trip trip : trips) if (trip.owner.equals(owner) && SuitParts.holds(trip.chest(), suit, SuitPart.TORSO)) return Purse.of(trip.chest());
		for (SuitSentry sentry : level.getEntities(Phase2Entities.SUIT_SENTRY, s -> owner.equals(s.owner()) && SuitParts.holds(s.getItemBySlot(EquipmentSlot.CHEST), suit, SuitPart.TORSO))) {
			return Purse.of(sentry.getItemBySlot(EquipmentSlot.CHEST));
		}
		for (KnownStation there : of(owner)) {
			if (!there.suit().equals(suit.id()) || !there.battery()) continue;
			GlobalPos home = GlobalPos.of(level.dimension(), there.pos());
			if (at(level, there.pos()) instanceof SuitStationBlockEntity station) return new Purse(SuitCharge.get(station.chest()), home, null, station::pay);
			return new Purse(there.charge(), home, there.pos(), cost -> false);
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------ calling

	/** What a call would do, without doing it. @param wanted null for whichever comes */
	public Reply ask(ServerPlayer player, SuitDefinition wanted) {
		return answer(player, wanted, false);
	}

	/** The suit leaves its station for its owner, wherever that is. */
	public Reply call(ServerPlayer player, SuitDefinition wanted) {
		return answer(player, wanted, true);
	}

	private Reply answer(ServerPlayer player, SuitDefinition wanted, boolean go) {
		if (wanted != null && wanted.travelsInPieces()) return ModularSuit.call(player, wanted, SuitPart.ALL, go);
		List<Trip> away = trips.stream().filter(t -> t.owner.equals(player.getUUID()) && t.kind != null && (wanted == null || t.kind == wanted)).toList();
		for (Trip trip : away) if (trip.sequence.phase().isComing() && (trip.errand == null || trip.isApart())) return new Reply(Answer.ON_ITS_WAY, trip.suit, 0, 0);
		for (Trip trip : away) {
			if (trip.isApart()) {
				Reply reply = ModularSuit.call(player, trip.kind, SuitPart.ALL, go);
				if (reply.comes()) return reply;
				continue;
			}
			if (go && trip.sequence.phase().hasPieces()) recall(trip, player);
			else if (go) trip.on(null, null);
			return new Reply(Answer.COMING, trip.suit, SuitCharge.percent(trip.chest()), 0);
		}
		return waiting(player, wanted, go, false);
	}

	/** The same from the ramps of its pod alone. */
	Reply callPod(ServerPlayer player) {
		for (Trip trip : trips) {
			if (!trip.pod || !trip.owner.equals(player.getUUID())) continue;
			if (trip.sequence.phase().isComing()) return new Reply(Answer.ON_ITS_WAY, trip.suit, 0, 0);
			recall(trip, player);
			return new Reply(Answer.COMING, trip.suit, SuitCharge.percent(trip.chest()), 0);
		}
		return waiting(player, PodStationBlockEntity.SUIT, true, true);
	}

	/** From where it stands. */
	private Reply waiting(ServerPlayer player, SuitDefinition wanted, boolean go, boolean pods) {
		Reply best = Reply.NONE;
		for (KnownStation station : nearest(player.getUUID(), player.position())) {
			if (pods && !station.isPod()) continue;
			SuitDefinition suit = station.isEmpty() ? null : Suits.byId(station.suit());
			if (suit == null || !suit.isAutonomous() || wanted != null && suit != wanted) continue;
			long cost = StarkPower.call(blocks(player, station.pos()));
			Reply reply = station.isPod() ? inPod(player, station, suit, cost, go) : suit.travelsInPieces() ? ModularSuit.call(player, suit, SuitPart.ALL, go)
					: new Reply(!station.whole() ? Answer.INCOMPLETE : station.charge() < cost ? Answer.NO_CHARGE : Answer.COMING, suit.id(), percent(station.charge()), StarkPower.needed(cost, StarkPower.SUIT_CAPACITY));
			if (reply.comes()) {
				if (go && !suit.travelsInPieces() && !station.isPod()) trips.add(Trip.call(player.getUUID(), suit, station.pos()));
				return reply;
			}
			if (reply.answer.ordinal() < best.answer.ordinal()) best = reply;
		}
		return best;
	}

	/** From its ramp, in its pod: straight to its owner if both can be seen, or once that land is there. */
	private Reply inPod(ServerPlayer player, KnownStation ramp, SuitDefinition suit, long cost, boolean go) {
		PodStationBlockEntity station = pod(player.level(), ramp.pos());
		if (station != null && station.isBringing() || trips.stream().anyMatch(t -> t.sequence.phase() == Phase.FETCH && t.station.equals(ramp.pos()))) return new Reply(Answer.ON_ITS_WAY, suit.id(), 0, 0);
		if (!ramp.whole()) return Reply.lacks(suit, ramp.mask());
		if (ramp.charge() < cost) return new Reply(Answer.NO_CHARGE, suit.id(), percent(ramp.charge()), StarkPower.needed(cost, StarkPower.SUIT_CAPACITY));
		if (station != null && PodCalls.refusal(player, station.chest()) != null) return new Reply(Answer.TAKEN, suit.id(), 0, 0);
		if (go && station != null) station.call(player);
		else if (go) trips.add(Trip.call(player.getUUID(), suit, ramp.pos()));
		return new Reply(Answer.COMING, suit.id(), percent(ramp.charge()), 0);
	}

	/** Its pod is out of sight, with the suit in it: to its owner, then back to its ramp. */
	void podLeaves(UUID owner, BlockPos ramp, List<ItemStack> pieces, double blocks) {
		trips.add(Trip.inPod(owner, PodStationBlockEntity.SUIT, ramp, pieces, Math.max(PodFlight.AWAY, TripSequence.way(blocks)), false));
		setDirty();
	}

	/** @param seen ticks it is still seen where it comes from */
	void podReturns(UUID owner, BlockPos ramp, List<ItemStack> pieces, Vec3 from, float seen) {
		trips.add(Trip.inPod(owner, PodStationBlockEntity.SUIT, ramp, pieces, Math.round(seen) + TripSequence.way(from.distanceTo(Vec3.atBottomCenterOf(ramp))), true));
		setDirty();
	}

	private static int percent(long charge) {
		return StarkPower.percent(charge, StarkPower.SUIT_CAPACITY);
	}

	private static double blocks(LivingEntity player, BlockPos station) {
		return player.position().distanceTo(Vec3.atBottomCenterOf(station));
	}

	/** It was going back, or waiting: turns round, at once if it can be seen from there. */
	private void recall(Trip trip, LivingEntity player) {
		trip.on(null, null);
		boolean seen = trip.isSeenFrom(player.position());
		if (!seen) trip.climb(player.position());
		trip.sequence.recall(seen ? 0 : TripSequence.way(0));
		setDirty();
	}

	/**
	 * Parts of a suit that comes apart, each from wherever it is but on its owner: those that were going back turn round, the others leave the
	 * nearest station that has them. Its torso pays for each its share of the way, wherever it is itself.
	 */
	public Reply gather(ServerPlayer player, SuitDefinition suit, Set<SuitPart> parts, boolean go) {
		ServerLevel level = player.level();
		Set<SuitPart> left = EnumSet.noneOf(SuitPart.class);
		left.addAll(parts);
		boolean coming = false, back = false;
		for (Trip trip : List.copyOf(trips)) {
			if (!trip.isFor(player, suit) || Collections.disjoint(trip.parts(), left)) continue;
			left.removeAll(trip.parts());
			if (trip.sequence.phase().isComing()) {
				coming = true;
				continue;
			}
			back = true;
			if (go) recall(trip, player);
		}
		List<PartsPlan.Source<BlockPos>> sources = of(player.getUUID()).stream().filter(s -> s.suit().equals(suit.id()) && !Collections.disjoint(SuitPart.of(s.mask()), left))
				.map(s -> new PartsPlan.Source<>(s.pos(), SuitPart.of(s.mask()), blocks(player, s.pos()))).toList();
		Purse purse = sources.isEmpty() ? null : purse(level, player.getUUID(), suit);
		PartsPlan<BlockPos> plan = PartsPlan.of(left, sources, purse == null ? 0 : purse.charge);
		if (go) {
			for (PartsPlan.Order<BlockPos> order : plan.orders()) {
				if (purse.far == null && at(level, order.place()) instanceof SuitStationBlockEntity station && blocks(player, order.place()) < ModularSuit.RANGE) release(level, player.getUUID(), player, station, suit, order.parts(), null);
				else trips.add(Trip.call(player.getUUID(), suit, order.place(), order.parts(), purse.far));
			}
		}
		boolean some = back || !plan.orders().isEmpty();
		Answer answer = sources.isEmpty() || plan.lacking() == 0 ? some ? Answer.COMING : coming ? Answer.ON_ITS_WAY : Answer.NONE : some ? Answer.PARTLY : purse == null ? Answer.NO_TORSO : Answer.NO_CHARGE;
		return new Reply(answer, suit.id(), purse == null ? 0 : percent(purse.charge), StarkPower.needed(plan.lacking(), StarkPower.SUIT_CAPACITY));
	}

	/**
	 * Parts leave the block one after the other, all in this tick, once they are paid for: straight to an owner who is close by, or each on a
	 * trip of its own.
	 *
	 * @param player whoever they go to: their owner, unless there is an errand
	 */
	private boolean release(ServerLevel level, UUID owner, ServerPlayer player, SuitStationBlockEntity station, SuitDefinition suit, Set<SuitPart> wanted, SuitTask errand) {
		Set<SuitPart> there = station.parts();
		there.retainAll(wanted);
		double blocks = blocks(player, station.getBlockPos());
		if (station.suit() != suit || there.isEmpty() || !(purse(level, owner, suit) instanceof Purse purse) || !purse.pays.test(StarkPower.call(blocks, there.size()))) return false;
		if (errand != null && !Wards.expect(player, owner, suit, errand.order())) return false;
		float yaw = station.front().toYRot();
		int wait = SuitMotion.HOLDERS;
		for (SuitPart part : errand == null ? there : Wards.inOrder(there)) {
			ItemStack piece = station.release(part);
			Vec3 from = station.place(part), push = SuitFlight.push(part, yaw);
			boolean straight = blocks < ModularSuit.RANGE && (errand != null ? FlyingSuitPiece.lend(level, owner, player, piece, from, yaw, push, wait, station.getBlockPos())
					: FlyingSuitPiece.launch(level, player, piece, from, yaw, push, wait, !ModularSuit.isTaken(player, suit, part), station.getBlockPos()) != null);
			if (!straight) {
				Trip trip = Trip.come(owner, suit, station.getBlockPos(), piece, TripSequence.way(blocks) + wait).on(errand, errand == null ? null : player.getUUID());
				trip.picture = SuitFlight.leave(level, piece, from, yaw, push, player.position(), station.getBlockPos(), wait);
				trips.add(trip);
			}
			wait += BETWEEN;
		}
		setDirty();
		return true;
	}

	/** For the panel of whoever has such a suit: the parts that would come from afar, then those that are on their way, eight bits each. */
	private int afar(ServerPlayer player) {
		int mask = 0;
		for (KnownStation station : of(player.getUUID())) if (Suits.byId(station.suit()) instanceof SuitDefinition suit && suit.travelsInPieces()) mask |= station.mask();
		for (Trip trip : trips) if (trip.owner.equals(player.getUUID()) && trip.isApart()) mask |= SuitPart.mask(trip.parts()) << (trip.sequence.phase().isComing() ? SuitPart.values().length : 0);
		return mask;
	}

	// ------------------------------------------------------------------------------------------------ errands

	/** A suit that is up there, on its way back or to do something. @param task null when it only comes or goes */
	public record Away(SuitDefinition suit, SuitTask task, UUID towards, long charge) {
	}

	/** The whole suits of a player that are on their way somewhere. */
	public List<Away> away(UUID owner) {
		return trips.stream().filter(t -> t.owner.equals(owner) && t.kind != null && !t.isApart()).map(t -> new Away(t.kind, t.errand, t.towards, t.pieces.isEmpty() ? known.containsKey(t.station) ? known.get(t.station).charge() : 0 : SuitCharge.get(t.chest()))).toList();
	}

	/** The stations that suits of that player come back to, those that are out there on their own. */
	Set<BlockPos> kept(ServerLevel level, UUID owner) {
		Set<BlockPos> kept = new HashSet<>();
		trips.stream().filter(t -> t.owner.equals(owner) && t.sequence.phase().hasPieces()).forEach(t -> kept.add(t.station));
		for (SuitSentry suit : level.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && owner.equals(s.owner()))) {
			GlobalPos home = SuitCharge.home(suit.getItemBySlot(EquipmentSlot.CHEST));
			if (home != null && home.dimension() == level.dimension()) kept.add(home.pos());
		}
		return kept;
	}

	/** Somebody waits for a part that is up there. */
	public boolean isAwaited(UUID ward) {
		return trips.stream().anyMatch(t -> ward.equals(t.towards) && t.sequence.phase().isComing());
	}

	/** The suit in that station is about to leave it, whole. */
	public boolean isAsked(BlockPos station) {
		return trips.stream().anyMatch(t -> t.sequence.phase() == Phase.FETCH && !t.isApart() && t.station.equals(station));
	}

	/** How many suits that player called are on their way to them. */
	public int called(UUID owner) {
		return (int) trips.stream().filter(t -> isCalled(t, owner)).count();
	}

	private static boolean isCalled(Trip trip, UUID owner) {
		return trip.owner.equals(owner) && trip.errand != null && trip.errand.isCalled() && trip.sequence.phase().isComing();
	}

	/** Those stay until then. */
	public void prolong(UUID owner, long until) {
		for (Trip trip : trips) if (isCalled(trip, owner)) trip.errand = trip.errand.called(until);
		setDirty();
	}

	/** Those go back. */
	public void dismiss(UUID owner) {
		turnBack(t -> isCalled(t, owner));
	}

	public void sendOut(SuitDefinition suit, KnownStation from, SuitTask errand, UUID towards) {
		sendOut(suit, from, errand, towards, 0);
	}

	/**
	 * Leaves its station for whoever it is sent to, or for its owner if null. The one that closes on somebody goes in parts if it can.
	 *
	 * @param wait ticks before it does
	 */
	public void sendOut(SuitDefinition suit, KnownStation from, SuitTask errand, UUID towards, int wait) {
		boolean apart = suit.travelsInPieces() && errand.kind() == SuitTask.Kind.WEAR;
		Trip trip = (apart ? Trip.call(from.owner(), suit, from.pos(), SuitPart.ALL, null) : Trip.call(from.owner(), suit, from.pos())).on(errand, towards);
		if (!apart && suit.travelsInPieces()) trip.asOne();
		trip.sequence.after(wait);
		trips.add(trip);
	}

	/** One that was up there goes there instead. @return whether there was one */
	public boolean redirect(ServerLevel level, UUID owner, SuitDefinition suit, SuitTask errand, UUID towards) {
		for (Trip trip : trips) {
			if (!trip.owner.equals(owner) || trip.kind != suit || trip.isApart()) continue;
			if (trip.sequence.phase().isComing()) {
				if (trip.sequence.phase() == Phase.LANDING) {
					trip.climb(Vec3.atCenterOf(trip.station));
					trip.sequence.recall(0);
				}
				trip.on(errand, towards);
			} else {
				LivingEntity to = trip.on(errand, towards).goesTo(level);
				if (to != null) recall(trip, to);
				trip.on(errand, towards);
			}
			setDirty();
			return true;
		}
		return false;
	}

	/** What is on its way for that one, or for the errand of that suit if there is one, goes back. */
	public void turnBack(UUID ward) {
		turnBack(t -> ward.equals(t.towards) && t.errand != null && t.errand.kind() == SuitTask.Kind.WEAR);
	}

	public boolean turnBack(UUID owner, SuitDefinition suit) {
		return turnBack(t -> t.owner.equals(owner) && t.kind == suit && t.errand != null);
	}

	private boolean turnBack(Predicate<Trip> which) {
		boolean some = false;
		for (Trip trip : List.copyOf(trips)) {
			if (!which.test(trip) || !trip.sequence.phase().isComing()) continue;
			some = true;
			if (!trip.sequence.phase().hasPieces()) {
				trips.remove(trip);
				continue;
			}
			trip.climb(Vec3.atCenterOf(trip.station));
			trip.turnBack();
		}
		if (some) setDirty();
		return some;
	}

	/** One that stands too far from there to go on its own feet takes to the sky. @return false when it cannot pay for that, and stays */
	public boolean dispatch(ServerLevel level, SuitSentry suit, SuitTask errand, LivingEntity to) {
		if (suit.isBusy() || suit.isDeaf() || suit.suit() == null) return false;
		ItemStack chest = suit.getItemBySlot(EquipmentSlot.CHEST);
		double blocks = suit.position().distanceTo(to.position());
		if (!SuitCharge.canCall(chest, blocks)) return false;
		SuitDefinition kind = suit.suit();
		Vec3 from = suit.position();
		BlockPos home = home(suit);
		boolean flies = suit.mode().isInTheAir();
		List<ItemStack> pieces = suit.strip();
		for (ItemStack piece : pieces) SuitCharge.spend(piece, StarkPower.call(blocks));
		Trip trip = Trip.dispatch(suit.owner(), kind, home == null ? suit.blockPosition() : home, pieces, from, TripSequence.way(blocks)).on(errand, to.getUUID());
		if (kind.travelsInPieces()) trip.asOne();
		trip.picture = flies ? SuitFlight.goOn(level, pieces, from, suit.yBodyRot, to.position()) : SuitFlight.leave(level, pieces, from, suit.yBodyRot, to.position(), null);
		trips.add(trip);
		setDirty();
		suit.discard();
		return true;
	}

	// ------------------------------------------------------------------------------------------------ sending back

	/** One part goes back to whichever station will have it, or waits up there for one that does. */
	public void returns(ServerLevel level, UUID owner, SuitDefinition kind, ItemStack piece, SuitPart part, Vec3 from, float yaw, Vec3 push, int wait) {
		BlockPos to = home(owner, kind, Set.of(part), SuitCharge.home(piece), level, BlockPos.containing(from), null);
		if (to != null) {
			sendBack(level, owner, kind, piece, part, from, yaw, push, to, wait);
			return;
		}
		Trip trip = Trip.send(owner, kind, BlockPos.containing(from), List.of(piece), from, TripSequence.send(true, wait));
		trip.picture = SuitFlight.leave(level, piece, from, yaw, push, from.add(0, 1, 0), null, wait);
		trips.add(trip);
		setDirty();
	}

	/** Where these pieces would go back to, see {@link #home(SuitSentry)}. */
	public BlockPos home(UUID owner, SuitDefinition suit, Set<SuitPart> parts, ItemStack chest, ServerLevel level, BlockPos from) {
		return home(owner, suit, parts, SuitCharge.home(chest), level, from, null);
	}

	/** A suit that stands somewhere goes back to a station. @return whether there is one for it; if not it stays there */
	public boolean sendBack(ServerLevel level, SuitSentry suit) {
		if (PodCalls.fetch(level, suit)) return true;
		BlockPos to = suit.isBusy() || suit.isDeaf() || suit.suit() == null || !suit.suit().isAutonomous() ? null : home(suit);
		if (to == null) return false;
		SuitDefinition kind = suit.suit();
		Vec3 from = suit.position();
		float yaw = suit.yBodyRot;
		Map<SuitPart, SuitMotion.Frame> where = new EnumMap<>(SuitPart.class);
		for (SuitPart part : suit.parts()) where.put(part, suit.where(part)); // on their own already, maybe
		List<ItemStack> pieces = suit.strip();
		if (kind.travelsInPieces()) {
			int wait = 0;
			for (ItemStack stack : pieces) {
				for (SuitPart part : SuitParts.of(stack)) {
					SuitMotion.Frame there = where.get(part);
					sendBack(level, suit.owner(), kind, SuitParts.take(stack, part), part, there.at(), there.yaw(), SuitFlight.push(part, yaw), to, wait);
					wait += BETWEEN;
				}
			}
		} else {
			Vec3 goal = Vec3.atBottomCenterOf(to);
			Trip trip = Trip.send(suit.owner(), kind, to, pieces, from, TripSequence.send(false, TripSequence.way(from.distanceTo(goal))));
			trip.picture = suit.mode().isInTheAir() ? SuitFlight.goOn(level, pieces, from, yaw, goal) : SuitFlight.leave(level, pieces, from, yaw, goal, null);
			trips.add(trip);
		}
		setDirty();
		suit.discard(); // whoever looks has the picture by now
		return true;
	}

	/** One part goes back to that station on its own, in full view if it is close by. @param from its middle; push: what it does first; wait: ticks before it does */
	public void sendBack(ServerLevel level, UUID owner, SuitDefinition kind, ItemStack piece, SuitPart part, Vec3 from, float yaw, Vec3 push, BlockPos to, int wait) {
		Vec3 goal = Vec3.atBottomCenterOf(to);
		double blocks = from.distanceTo(goal);
		boolean close = blocks < ModularSuit.RANGE && at(level, to) != null;
		int ticks = close ? SuitMotion.crossing(blocks) : TripSequence.way(blocks);
		Trip trip = Trip.send(owner, kind, to, List.of(piece), from, close ? TripSequence.cross(true, wait + ticks) : TripSequence.send(true, wait + ticks));
		trip.picture = close && at(level, to) instanceof SuitStationBlockEntity station
				? SuitFlight.cross(level, piece, part, from, yaw, push, station.stand(), station.front().toYRot(), to, wait, ticks)
				: SuitFlight.leave(level, piece, from, yaw, push, goal, null, wait);
		trips.add(trip);
		setDirty();
	}

	// ------------------------------------------------------------------------------------------------ on the way

	private void tick(ServerLevel level) {
		if (level.getGameTime() % LOOK == 0) {
			for (ServerPlayer player : level.players()) {
				int afar = afar(player);
				if (player.getAttachedOrElse(McuAttachments.PARTS_AFAR, 0) != afar) player.setAttached(McuAttachments.PARTS_AFAR, afar);
			}
		}
		for (Trip trip : List.copyOf(trips)) {
			Phase before = trip.sequence.phase();
			switch (trip.tick(this, level)) {
				case TAKE -> take(level, trip);
				case GIVE_UP -> {
					trips.remove(trip);
					if (trip.master(level) instanceof ServerPlayer master) master.sendOverlayMessage(Component.translatable("message.mcu.no_suit"));
				}
				case DESCEND -> descend(level, trip);
				case CLIMB -> trip.climb(trip.goesTo(level) instanceof LivingEntity master ? master.position() : Vec3.atCenterOf(trip.station));
				case LAND -> land(level, trip);
				case PARK -> park(level, trip);
				case NONE -> {
				}
			}
			if (trip.sequence.phase() != before) turn(level, trip, before);
			if (level.getGameTime() % SuitCharge.PERIOD == 0) SuitCharge.regain(trip.chest());
			if (trip.sequence.phase().hasPieces()) setDirty();
		}
	}

	/** Tells its owner what they could not guess. */
	private void turn(ServerLevel level, Trip trip, Phase before) {
		ServerPlayer master = trip.master(level);
		Component name = Component.translatable("suit.mcu." + trip.suit);
		if (master == null) return;
		if (before == Phase.COMING && trip.sequence.phase() == Phase.RETURNING) master.sendOverlayMessage(words("goes_back", name));
		if (trip.sequence.phase() == Phase.WAITING) master.sendOverlayMessage(words("waits", name));
	}

	/** The pieces leave the block, all of them or none, and are in the trip before this tick is over. */
	private void take(ServerLevel level, Trip trip) {
		ServerPlayer master = trip.master(level);
		LivingEntity to = trip.goesTo(level);
		SuitStationBlockEntity station = at(level, trip.station);
		if (station instanceof PodStationBlockEntity) { // it is there to be asked now
			trips.remove(trip);
			if (master != null) PodCalls.tell(master, callPod(master));
			return;
		}
		boolean theirs = station != null && to != null && station.owner().equals(trip.owner);
		if (trip.isApart() && trip.errand != null && to instanceof ServerPlayer ward && Wards.refuses(ward)) { // since it was asked for: it protects them from outside
			trip.on(SuitTask.follow(trip.towards, SuitOrders.BESIDE).ordered(trip.errand.order()), trip.towards).asOne();
			if (master != null) master.sendOverlayMessage(Component.translatable("message.mcu.suit_alone.as_drone", Component.translatable("suit.mcu." + trip.suit), ward.getDisplayName()));
		}
		if (trip.isApart()) trips.remove(trip); // from here on each part has its own
		if (trip.isApart() && theirs && to instanceof ServerPlayer player && release(level, trip.owner, player, station, trip.kind, trip.parts(), trip.errand)) return;
		List<ItemStack> pieces = trip.isApart() || !theirs ? List.of() : station.release(trip.suit, StarkPower.call(blocks(to, trip.station)));
		if (pieces.isEmpty()) { // it is not what was thought: another one may do
			trips.remove(trip);
			if (station != null) remember(station);
			if (master == null) return;
			if (trip.errand != null) {
				master.sendOverlayMessage(Component.translatable("message.mcu.no_suit"));
				return;
			}
			Reply other = trip.isApart() ? ModularSuit.call(master, trip.kind, trip.parts(), true) : call(master, trip.kind);
			if (!other.comes() || other.answer == Answer.PARTLY) master.sendOverlayMessage(other.message());
			return;
		}
		trip.pieces.addAll(pieces);
		trip.sequence.took(SuitMotion.HOLDERS + TripSequence.way(blocks(to, trip.station)));
		setDirty();
		if (!trip.kind.travelsInPieces()) {
			trip.picture = SuitFlight.leave(level, pieces, station.stand(), station.front().toYRot(), to.position(), trip.station);
			return;
		}
		float yaw = station.front().toYRot();
		int wait = SuitMotion.HOLDERS;
		for (ItemStack stack : pieces) for (SuitPart part : SuitParts.of(stack)) { // seen in as many parts as it has
			SuitFlight.leave(level, SuitParts.take(stack.copy(), part), station.place(part), yaw, SuitFlight.push(part, yaw), to.position(), trip.station, wait);
			wait += BETWEEN;
		}
	}

	/** Starts being seen again, or turns to that place from where it can still be seen. */
	private void descend(ServerLevel level, Trip trip) {
		if (trip.pod) return;
		Vec3 from = trip.from == null ? Vec3.atBottomCenterOf(trip.station) : trip.from, goal = trip.room;
		BlockPos dock = null;
		if (trip.sequence.phase() == Phase.LANDING) {
			trip.facing = facing(goal, trip.goesTo(level).position());
			from = Vec3.atBottomCenterOf(trip.station);
		} else if (at(level, trip.station) instanceof SuitStationBlockEntity station) {
			trip.facing = station.front().toYRot();
			goal = station.stand();
			dock = trip.station;
		} else {
			return;
		}
		if (trip.whole && (trip.picture == null || !trip.picture.turnTo(goal, trip.facing, dock))) {
			for (ItemStack stack : trip.pieces) for (SuitPart part : SuitParts.of(stack)) {
				SuitFlight one = SuitFlight.arrive(level, SuitParts.take(stack.copy(), part), part, from.add(part.out(trip.facing, true).scale(4)), goal, trip.facing, dock);
				if (one != null) trip.swarm.add(one);
			}
		} else if (trip.isApart()) {
			SuitPart part = trip.parts().iterator().next();
			if (trip.picture == null || !trip.picture.turnTo(part, goal, trip.facing, dock)) trip.picture = SuitFlight.arrive(level, trip.pieces.getFirst(), part, from, goal, trip.facing, dock);
		} else if (!trip.whole && (trip.picture == null || !trip.picture.turnTo(goal, trip.facing, dock))) trip.picture = SuitFlight.arrive(level, trip.pieces, from, goal, trip.facing, dock);
	}

	private static float facing(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z));
	}

	/** Out of the trip and into the world, next to its owner. What is seen of it goes once the real thing is there. */
	private void land(ServerLevel level, Trip trip) {
		if (trip.pod) {
			ServerPlayer master = trip.master(level);
			Component refusal = PodCalls.refusal(master, trip.chest());
			if (refusal != null) {
				master.sendOverlayMessage(refusal);
				trip.turnBack();
			} else {
				trips.remove(trip);
				SuitCarrier.deliver(level, master, trip.kind, List.copyOf(trip.pieces));
				trip.pieces.clear();
			}
			setDirty();
			return;
		}
		LivingEntity to = trip.goesTo(level);
		if (trip.isApart() && trip.errand != null && !(to instanceof ServerPlayer ward && Wards.expects(ward, trip.owner, trip.pieces.getFirst()))) {
			trip.turnBack();
			setDirty();
			return;
		}
		SuitTask task = trip.errand != null ? trip.errand : SuitTask.come(trip.owner);
		if (trip.isApart() ? fly(level, trip, (ServerPlayer) to) : SuitSentry.stand(level, trip.owner, trip.pieces, trip.room, trip.facing, task)) {
			if (task.isCalled()) hold(level, BlockPos.containing(trip.room)); // its owner may be gone already: it has to notice
			trip.pieces.clear();
			trips.remove(trip);
			if (trip.picture != null && (!trip.isApart() || trip.isSeenFrom(to.position()))) trip.picture.discard();
			trip.swarm.forEach(SuitFlight::discard);
		} else { // the world would not have it: later, then
			trip.sequence.missed();
		}
		setDirty();
	}

	/** One part, on from where it is seen, or out of the sky. */
	private static boolean fly(ServerLevel level, Trip trip, ServerPlayer master) {
		SuitPart part = trip.parts().iterator().next();
		boolean equip = !ModularSuit.isTaken(master, trip.kind, part);
		if (trip.isSeenFrom(master.position())) {
			SuitMotion.Frame now = trip.picture.now();
			return fly(level, trip, master, now.at(), now.yaw(), trip.picture.pace().scale(5), equip);
		}
		Vec3 way = Vec3.atBottomCenterOf(trip.station).subtract(master.position()).multiply(1, 0, 1);
		way = way.length() < 1 ? Vec3.directionFromRotation(0f, master.yBodyRot) : way.normalize();
		Vec3 from = master.position().add(way.scale(20)).add(new Vec3(-way.z, 0, way.x).scale((part.ordinal() - 3.5) * 1.5)).add(0, 34, 0);
		return fly(level, trip, master, from, facing(from, master.position()), way.scale(-4), equip);
	}

	private static boolean fly(ServerLevel level, Trip trip, ServerPlayer to, Vec3 from, float yaw, Vec3 push, boolean equip) {
		if (trip.errand != null) return FlyingSuitPiece.lend(level, trip.owner, to, trip.pieces.getFirst(), from, yaw, push, 0, null);
		return FlyingSuitPiece.launch(level, to, trip.pieces.getFirst(), from, yaw, push, 0, equip, null) != null;
	}

	private void park(ServerLevel level, Trip trip) {
		if (at(level, trip.station) instanceof SuitStationBlockEntity station && station.takes(trip.kind, trip.parts()) && station.accept(trip.owner, trip.pieces)) {
			trip.pieces.clear();
			trips.remove(trip);
			if (trip.picture != null) trip.picture.finish();
			trip.swarm.forEach(SuitFlight::finish);
			setDirty();
		} else {
			trip.climb(Vec3.atCenterOf(trip.station));
			trip.sequence.missed();
		}
	}

	/** Places other suits are coming down to. */
	Collection<Vec3> kept(Trip but) {
		return trips.stream().filter(t -> t != but && t.sequence.phase() == Phase.LANDING && t.room != null).map(t -> t.room).toList();
	}
}
