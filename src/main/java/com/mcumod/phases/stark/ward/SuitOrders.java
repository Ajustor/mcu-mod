package com.mcumod.phases.stark.ward;

import com.mcumod.assistant.Suits;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.suit.SuitChoice;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Kind;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * What a player may ask of the suits that go on their own: fight somebody, protect them from outside or from inside, go home. Every rule is
 * checked here, whoever asks and however. Such a suit is busy with that until it is over; there is a {@link #limit} to how many are.
 */
public final class SuitOrders {

	/** How far from whoever it protects it stays, in blocks. */
	public static final double BESIDE = 4;
	/** Further than that from where it is wanted, it goes through the sky; what it has to have left once it is there. */
	private static final double FAR = 96;
	static final long SPARE = (long) (StarkPower.SUIT_CRITICAL * StarkPower.SUIT_CAPACITY);

	public enum Answer {
		DONE,
		/** It protects them from outside: it cannot close on them. */
		AS_DRONE,
		/** It already does. */
		ALREADY,
		/** There is no such suit within reach. */
		NONE,
		NO_CHARGE,
		/** A piece of it is missing. */
		INCOMPLETE,
		/** It does not go anywhere on its own. */
		NOT_THAT_ONE,
		/** The player who asks is in it. */
		ON_YOU,
		/** Somebody else is, and stays in it until it is called back. */
		ON_SOMEBODY,
		/** Its plates are moving, or its parts are on their way. */
		BUSY,
		/** Whoever that is, it may not do that to them. */
		NOT_THEM,
		NO_STATION
	}

	/**
	 * @param suit    the one it is about, or null
	 * @param percent what is left in it
	 * @param who     whoever is in it, or null
	 * @param before  the one that had to stop for it, or null
	 */
	public record Reply(Answer answer, SuitDefinition suit, int percent, LivingEntity who, SuitDefinition before) {

		private static Reply of(Answer answer, SuitDefinition suit) {
			return new Reply(answer, suit, 0, null, null);
		}

		public boolean isDone() {
			return answer == Answer.DONE || answer == Answer.AS_DRONE;
		}
	}

	private SuitOrders() {
	}

	/** How many suits of a player can be busy with an order at the same time. Those that were called together do not count. @param owner null when they are not playing */
	public static int limit(ServerPlayer owner) {
		return owner == null ? 1 : Legion.several(owner, 1);
	}

	// ------------------------------------------------------------------------------------------------ where they are

	/** A suit that could be asked: exactly one of the four says where it is. */
	private record One(SuitDefinition suit, long charge, double blocks, SuitTask task, SuitSentry sentry, KnownStation station, Stations.Away away, ServerPlayer ward) {

		boolean isBusy() {
			return ward != null || task != null && task.isOrdered();
		}

		long since() {
			return ward != null ? Wards.of(ward).order() : task == null ? 0 : task.order();
		}
	}

	/** All of that player's suits in that land that could go on their own, and those somebody wears, wherever that is. */
	private static List<One> all(ServerLevel level, UUID owner, Vec3 near) {
		List<One> all = new ArrayList<>();
		for (SuitSentry sentry : level.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && owner.equals(s.owner()) && s.suit() != null && !s.isHulkbuster())) {
			all.add(new One(sentry.suit(), SuitCharge.get(sentry.getItemBySlot(EquipmentSlot.CHEST)), sentry.position().distanceTo(near), sentry.task(), sentry, null, null, null));
		}
		Stations stations = Stations.of(level);
		for (KnownStation station : stations.of(owner)) {
			if (!station.isEmpty() && !station.isPod() && !stations.isAsked(station.pos()) && Suits.byId(station.suit()) instanceof SuitDefinition suit) all.add(new One(suit, station.charge(), Vec3.atBottomCenterOf(station.pos()).distanceTo(near), null, null, station, null, null));
		}
		for (Stations.Away away : stations.away(owner)) all.add(new One(away.suit(), away.charge(), 0, away.task(), null, null, away, null));
		for (ServerPlayer ward : Wards.of(level.getServer(), owner)) {
			if (Suits.byId(Wards.of(ward).suit()) instanceof SuitDefinition suit) all.add(new One(suit, SuitCharge.get(Lent.battery(ward)), 0, null, null, null, null, ward));
		}
		return all;
	}

	private static List<One> busy(List<One> all) {
		return all.stream().filter(One::isBusy).sorted(Comparator.comparingLong(One::since)).toList();
	}

	/** For a suit that comes into a loaded world with an order: newer ones have taken its place meanwhile. */
	public static boolean isOutdated(ServerLevel level, SuitSentry suit) {
		ServerPlayer master = level.getServer().getPlayerList().getPlayer(suit.owner());
		return master != null && suit.task().isOrdered() && busy(all(level, suit.owner(), suit.position())).stream().filter(o -> o.sentry != suit && o.since() > suit.task().order()).count() >= limit(master);
	}

	// ------------------------------------------------------------------------------------------------ asking

	/**
	 * @param owner  whose suits these are; they need not be there for anything but a fight with a player
	 * @param near   where they are, for the nearest one
	 * @param wanted null for whichever does best: the one that is busy already, or the one with the most charge among the nearest
	 * @param kind   {@link Kind#ATTACK}, {@link Kind#FOLLOW} or {@link Kind#WEAR}
	 */
	public static Reply give(ServerLevel level, UUID owner, Vec3 near, SuitDefinition wanted, Kind kind, LivingEntity whom) {
		ServerPlayer master = level.getServer().getPlayerList().getPlayer(owner);
		if (wanted != null && !wanted.isAutonomous()) return Reply.of(Answer.NOT_THAT_ONE, wanted);
		if (!isAllowed(master, owner, kind, whom)) return Reply.of(Answer.NOT_THEM, wanted);
		boolean drone = kind == Kind.WEAR && !(whom instanceof ServerPlayer player && (!Wards.refuses(player) || Wards.of(player) instanceof Ward ward && ward.owner().equals(owner) && (wanted == null || wanted.id().equals(ward.suit()))));
		if (drone) kind = Kind.FOLLOW;

		List<One> all = all(level, owner, near), busy = busy(all);
		One one;
		if (wanted == null) {
			one = !busy.isEmpty() && busy.size() >= limit(master) ? busy.getLast() : null;
			if (one == null) {
				Reply why = null;
				List<SuitChoice.Candidate<One>> fit = new ArrayList<>();
				for (One each : all) {
					Reply not = each.isBusy() ? Reply.of(Answer.BUSY, each.suit) : obstacle(each, whom);
					if (not == null) fit.add(new SuitChoice.Candidate<>(each, each.blocks, each.charge));
					else if (why == null || not.answer.ordinal() < why.answer.ordinal()) why = not;
				}
				// None but those that are busy: the last one of them does something else, as when there can only be one.
				one = SuitChoice.best(fit).orElseGet(() -> busy.reversed().stream().filter(o -> o.ward == null).findFirst().orElse(null));
				if (one == null) return why != null ? why : Reply.of(Answer.NONE, null);
			}
		} else {
			one = all.stream().filter(o -> o.suit == wanted).min(Comparator.comparing((One o) -> obstacle(o, whom) != null).thenComparingDouble(One::blocks)).orElse(null);
			if (one == null) return Reply.of(master != null && Suits.worn(master) == wanted ? Answer.ON_YOU : Answer.NONE, wanted);
		}
		if (one.ward != null) {
			if (one.ward == whom && kind != Kind.ATTACK) return new Reply(Answer.ALREADY, one.suit, 0, whom, null);
			return new Reply(Answer.ON_SOMEBODY, one.suit, 0, one.ward, null);
		}
		Reply not = obstacle(one, whom);
		if (not != null) return not;

		// Somebody who is in one is not left without it for an order about somebody else.
		List<One> others = new ArrayList<>(busy);
		others.remove(one);
		int stop = SuitChoice.tooMany(others.size(), limit(master));
		List<One> stopping = others.stream().filter(o -> o.ward == null).limit(stop).toList();
		if (stopping.size() < stop) {
			One worn = others.stream().filter(o -> o.ward != null).findFirst().orElseThrow();
			return new Reply(Answer.ON_SOMEBODY, worn.suit, 0, worn.ward, null);
		}
		if (!start(level, owner, one, kind, whom)) return new Reply(Answer.NO_CHARGE, one.suit, percent(one), null, null);
		for (One other : stopping) stop(level, owner, other);
		return new Reply(drone ? Answer.AS_DRONE : Answer.DONE, one.suit, 0, null, stopping.isEmpty() ? null : stopping.getFirst().suit);
	}

	private static int percent(One one) {
		return StarkPower.percent(one.charge, StarkPower.SUIT_CAPACITY);
	}

	private static boolean isAllowed(ServerPlayer master, UUID owner, Kind kind, LivingEntity whom) {
		if (kind != Kind.ATTACK) return !(whom instanceof Enemy) && !(kind == Kind.WEAR && whom.getUUID().equals(owner));
		if (whom.getUUID().equals(owner) || whom instanceof SuitSentry suit && owner.equals(suit.owner()) || Wards.of(whom) instanceof Ward ward && ward.owner().equals(owner)) return false;
		return master != null && Combat.canHit(master, whom);
	}

	/** Why that suit cannot go anywhere, or null. */
	private static Reply obstacle(One one, LivingEntity whom) {
		if (one.ward != null || one.away != null) return null;
		if (one.sentry != null) {
			if (one.sentry.isBusy()) return Reply.of(Answer.BUSY, one.suit);
			return one.sentry.isDark() || one.charge < SPARE ? new Reply(Answer.NO_CHARGE, one.suit, percent(one), null, null) : null;
		}
		if (!one.station.whole()) return Reply.of(Answer.INCOMPLETE, one.suit);
		double way = Vec3.atBottomCenterOf(one.station.pos()).distanceTo(whom.position());
		return one.charge < StarkPower.call(way, one.suit.travelsInPieces() ? 8 : 1) + SPARE ? new Reply(Answer.NO_CHARGE, one.suit, percent(one), null, null) : null;
	}

	private static boolean start(ServerLevel level, UUID owner, One one, Kind kind, LivingEntity whom) {
		UUID id = whom.getUUID();
		SuitTask task = (switch (kind) {
			case ATTACK -> SuitTask.attack(id);
			case WEAR -> SuitTask.wear(id);
			default -> SuitTask.follow(id, BESIDE);
		}).ordered(level.getGameTime());
		Stations stations = Stations.of(level);
		// To a fight it comes down next to whoever sends it there, not on top of the enemy.
		LivingEntity lands = kind == Kind.ATTACK && level.getPlayerByUUID(owner) instanceof ServerPlayer master ? master : whom;
		if (one.station != null) {
			stations.sendOut(one.suit, one.station, task, lands.getUUID());
			return true;
		}
		if (one.away != null) return stations.redirect(level, owner, one.suit, task, lands.getUUID());
		if (one.sentry.distanceTo(whom) > FAR && one.sentry.distanceTo(lands) > FAR) return stations.dispatch(level, one.sentry, task, lands);
		return one.sentry.obey(task);
	}

	/** It leaves what it was doing and goes home, or stands guard when there is none for it. */
	private static void stop(ServerLevel level, UUID owner, One one) {
		if (one.away != null) Stations.of(level).turnBack(owner, one.suit);
		else if (one.sentry != null && !one.sentry.goHome()) one.sentry.obey(SuitTask.idle(one.sentry.position()));
	}

	/** Their owner orders nothing any more: each leaves what it was asked for. Whoever is in one is not put out of it. */
	static void stopAll(ServerLevel level, UUID owner) {
		for (One one : all(level, owner, Vec3.ZERO)) if (one.ward == null && (one.isBusy() || one.sentry != null && one.sentry.isRemote())) stop(level, owner, one);
	}

	/** Back to its station, whatever it does and whoever is in it. @param wanted null for the one that is busy, or else the nearest that is out */
	public static Reply home(ServerLevel level, UUID owner, Vec3 near, SuitDefinition wanted) {
		ServerPlayer master = level.getServer().getPlayerList().getPlayer(owner);
		List<One> out = all(level, owner, near).stream().filter(o -> o.station == null && (wanted == null || o.suit == wanted)).toList();
		One one = busy(out).isEmpty() ? out.stream().filter(o -> o.away == null || wanted != null).min(Comparator.comparingDouble(One::blocks)).orElse(null) : busy(out).getLast();
		if (one == null) {
			if (master != null && Suits.worn(master) != null && !Lent.wears(master) && (wanted == null || Suits.worn(master) == wanted)) return Reply.of(Answer.ON_YOU, Suits.worn(master));
			boolean parked = wanted != null && Stations.of(level).of(owner).stream().anyMatch(s -> s.suit().equals(wanted.id()));
			return Reply.of(parked ? Answer.ALREADY : Answer.NONE, wanted);
		}
		if (one.away != null) return Reply.of(Stations.of(level).turnBack(owner, one.suit) ? Answer.DONE : Answer.ALREADY, one.suit);
		if (one.ward != null) {
			ServerLevel there = one.ward.level();
			if (Stations.of(there).home(owner, one.suit, one.suit.travelsInPieces() ? com.mcumod.core.suit.SuitPart.ALL : java.util.Set.of(), Lent.battery(one.ward), there, one.ward.blockPosition()) == null) return Reply.of(Answer.NO_STATION, one.suit);
			Wards.detach(one.ward, Wards.Why.RECALLED);
			return Reply.of(Answer.DONE, one.suit);
		}
		return home(one.sentry);
	}

	/** That very one, which stands somewhere. */
	public static Reply home(SuitSentry suit) {
		if (suit.isBusy()) return Reply.of(Answer.BUSY, suit.suit());
		if (suit.isDark()) return Reply.of(Answer.NO_CHARGE, suit.suit());
		return Reply.of(suit.goHome() ? Answer.DONE : Answer.NO_STATION, suit.suit());
	}
}
