package com.mcumod.phases.stark.ward;

import com.mcumod.assistant.Suits;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitChoice;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitTargets;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.TripSequence;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The other of the two ways of Iron Man: his suits, several at once. Those that are called leave their stations for a while with their own pieces
 * and battery, fight whoever this shares out between them, and go back; whatever happens to him meanwhile sends them back at once.
 */
public final class Legion {

	/** The first skill of the way. */
	public static final String PROTOCOL = "legion_protocol";
	public static final AbilityId REINFORCEMENTS = AbilityId.mcu("suit_reinforcements");
	public static final String PLATING = "guard_plating", TWINS = "twin_suits";
	public static final AbilityId IRON_LEGION = AbilityId.mcu("iron_legion");

	/** What a shot of a suit on its own does; of one that belongs to somebody who went that way; and how much of that is left against a player. */
	public static final float SHOT = 5, LEGION_SHOT = 7, PLAYERS = 0.5f;
	/** What he does himself, then what each rank of the plating takes off the blows and off what they spend. */
	private static final float OWN = 0.9f, PLATED = 0.15f, THRIFTY = 0.1f;

	/** Ticks they fight. */
	public static final int HELP = 600, LEGION = 900;
	/** Suits that come at most, all together. */
	private static final int MOST = 8;
	/** Ticks between two that leave, one way or the other. */
	private static final int BETWEEN = 7;
	/** How far from their owner those on guard join them, and stay with them; from where the ones that were called take the sky to catch up. */
	private static final double JOINS = 40, STAYS = 64;
	/** Whom they look for: how far, how many, how often, and for how many ticks a blow is worth an answer. */
	private static final double AROUND = 32;
	private static final int LOOK = 10, CROWD = 32, FRESH = 100;
	/** Blocks two of them keep between them in the air, and how hard they push. */
	private static final double ROOM = 2.6, PUSH = 0.06;

	/** @param with whoever the suit goes along with, or null; age: its own when it last said so */
	private record Post(LivingEntity with, int age) {
	}

	/** Suits in the air or going along with somebody. Server thread only. */
	private static final Map<SuitSentry, Post> OUT = new LinkedHashMap<>();

	private Legion() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Call(REINFORCEMENTS, 150f, 900, HELP) {
			@Override
			int most(Player player) {
				return several(player, 2);
			}
		});
		registry.register(new Call(IRON_LEGION, 300f, 6000, LEGION) {
			@Override
			int most(Player player) {
				return MOST;
			}
		});
		HeroPowers.temper(IronManAbilities.PATH, player -> HeroPowers.rank(player, PROTOCOL) > 0 ? OWN : 1);
		ServerTickEvents.END_SERVER_TICK.register(Legion::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player) dismiss(player, player.level());
		});
		Renunciation.ends(IronManAbilities.PATH, player -> {
			for (ServerLevel level : player.level().getServer().getAllLevels()) {
				dismiss(player, level);
				SuitOrders.stopAll(level, player.getUUID());
			}
			player.setAttached(McuAttachments.REMOTE_SUIT, false);
		});
		ServerPlayerEvents.LEAVE.register(player -> dismiss(player, player.level()));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(Legion::left);
		ServerPlayerEvents.AFTER_RESPAWN.register((before, now, alive) -> {
			if (alive) dismiss(now, before.level()); // out of the End
			// Death forgets how long things rest, but not this one.
			long time = now.level().getGameTime(), left = before.getAttachedOrCreate(McuAttachments.COOLDOWNS).remaining(IRON_LEGION.toString(), time);
			if (left > 0) now.setAttached(McuAttachments.COOLDOWNS, now.getAttachedOrCreate(McuAttachments.COOLDOWNS).start(IRON_LEGION.toString(), time, (int) left));
		});
		// No later tick for them: they are on their way back in what is about to be saved.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (ServerLevel level : server.getAllLevels()) {
				for (SuitSentry suit : List.copyOf(level.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.task().isCalled()))) Stations.of(level).sendBack(level, suit);
			}
			OUT.clear();
		});
	}

	// ------------------------------------------------------------------------------------------------ what it changes

	/** That many suits at once, or two, or four. @param otherwise without the way */
	public static int several(Player owner, int otherwise) {
		return HeroPowers.rank(owner, TWINS) > 0 ? 4 : HeroPowers.rank(owner, PROTOCOL) > 0 ? 2 : otherwise;
	}

	/** @param owner null when they are not playing */
	public static float shot(Player owner, LivingEntity target) {
		if (owner == null || HeroPowers.rank(owner, PROTOCOL) == 0) return SHOT;
		return target instanceof Player ? LEGION_SHOT * PLAYERS : LEGION_SHOT;
	}

	/** What is left of a blow to one of their suits. */
	public static float suffered(Player owner) {
		return owner == null ? 1 : 1 - PLATED * HeroPowers.rank(owner, PLATING);
	}

	/** What is left of what one spends. */
	public static float thrift(Player owner) {
		return owner == null ? 1 : 1 - THRIFTY * HeroPowers.rank(owner, PLATING);
	}

	/** Whether that suit, which has nothing better to do, goes along with them. @param does it already does */
	public static boolean leads(ServerPlayer owner, SuitSentry suit, boolean does) {
		return owner != null && HeroPowers.rank(owner, PROTOCOL) > 0 && owner.isAlive() && !owner.isSpectator() && owner.level() == suit.level() && owner.distanceTo(suit) < (does ? STAYS : JOINS);
	}

	// ------------------------------------------------------------------------------------------------ keeping out of each other's way

	/** Every tick, for a suit that is in the air or goes along with somebody. */
	public static void enlist(SuitSentry suit, LivingEntity with) {
		OUT.put(suit, new Post(with, suit.tickCount));
	}

	/** On which side of them that suit keeps, or null when it is the only one: it stays on the side it comes from. */
	public static Vec3 side(SuitSentry suit, LivingEntity whom) {
		List<Double> angles = new ArrayList<>();
		int which = 0;
		for (Map.Entry<SuitSentry, Post> other : OUT.entrySet()) {
			if (other.getValue().with != whom) continue;
			if (other.getKey() == suit) which = angles.size();
			Vec3 out = other.getKey().position().subtract(whom.position());
			angles.add(Math.toDegrees(Math.atan2(out.z, out.x)));
		}
		if (angles.size() < 2) return null;
		double side = Math.toRadians(SuitTargets.side(angles, which));
		return new Vec3(Math.cos(side), 0, Math.sin(side));
	}

	/** What to add to the speed of one that flies too close to others. */
	public static Vec3 apart(SuitSentry suit) {
		Vec3 push = Vec3.ZERO;
		for (SuitSentry other : OUT.keySet()) {
			if (other == suit || other.level() != suit.level() || !other.mode().isInTheAir()) continue;
			Vec3 away = suit.position().subtract(other.position());
			double far = away.length();
			if (far >= ROOM) continue;
			// Right through each other, they still part.
			if (far < 0.1) away = new Vec3(suit.getId() < other.getId() ? 1 : -1, 0, 0);
			push = push.add(away.normalize().scale(PUSH * (1 - far / ROOM)));
		}
		return push;
	}

	// ------------------------------------------------------------------------------------------------ calling them

	/** One key: suits leave their stations one after the other, for a while. */
	private abstract static class Call extends PlayerAbility {

		private final int lasts;

		Call(AbilityId id, float energy, int cooldown, int lasts) {
			super(id, IronManAbilities.PATH, new AbilityCost(ResourceType.ARC_ENERGY, energy, 0f, cooldown));
			this.lasts = lasts;
		}

		abstract int most(Player player);

		/** Not from inside the suit of somebody else, whose battery would pay for it. */
		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, id().path()) > 0 && !Lent.wears(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return call(player, level, most(player), lasts);
		}
	}

	private static boolean call(ServerPlayer player, ServerLevel level, int most, int lasts) {
		UUID owner = player.getUUID();
		Stations stations = Stations.of(level);
		List<SuitSentry> here = called(level, owner);
		int room = most - here.size() - stations.called(owner);
		List<SuitChoice.Candidate<KnownStation>> fit = new ArrayList<>();
		String why = "none";
		for (KnownStation station : stations.of(owner)) {
			if (station.isEmpty() || station.isPod() || stations.isAsked(station.pos()) || !(Suits.byId(station.suit()) instanceof SuitDefinition suit) || !suit.isAutonomous()) continue;
			double way = way(player, station);
			if (!station.whole()) why = why.equals("none") ? "incomplete" : why;
			else if (station.charge() < StarkPower.call(way) + SuitOrders.SPARE) why = "no_charge";
			else fit.add(new SuitChoice.Candidate<>(station, way, station.charge()));
		}
		List<KnownStation> go = SuitChoice.strongest(fit, room);
		if (go.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.legion." + (fit.isEmpty() ? why : "all_out")));
			return false;
		}
		// Until the last one has landed, then as long as it takes.
		int arrives = SuitMotion.HOLDERS + go.stream().mapToInt(s -> TripSequence.way(way(player, s))).max().orElse(0) + SuitMotion.DESCENT + BETWEEN * go.size();
		long until = level.getGameTime() + arrives + lasts;
		for (int i = 0; i < go.size(); i++) {
			KnownStation station = go.get(i);
			stations.sendOut(Suits.byId(station.suit()), station, SuitTask.follow(owner, SuitOrders.BESIDE).called(until + BETWEEN * i), owner, BETWEEN * i);
		}
		// Those that are there already stay as long as the others.
		stations.prolong(owner, until + BETWEEN * go.size());
		for (int i = 0; i < here.size(); i++) here.get(i).prolong(until + BETWEEN * (go.size() + i));
		player.sendOverlayMessage(Component.translatable("message.mcu.legion.coming", go.size()));
		return true;
	}

	private static double way(ServerPlayer player, KnownStation station) {
		return player.position().distanceTo(Vec3.atBottomCenterOf(station.pos()));
	}

	/** Those that were called and are in the world. */
	private static List<SuitSentry> called(ServerLevel level, UUID owner) {
		return List.copyOf(level.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.task().isCalled() && owner.equals(s.owner())));
	}

	// ------------------------------------------------------------------------------------------------ going home

	private static void left(ServerPlayer player, ServerLevel from, ServerLevel to) {
		dismiss(player, from);
	}

	/** Their owner is there no more: they leave one after the other, and that land goes on until they have. */
	private static void dismiss(ServerPlayer owner, ServerLevel level) {
		Stations.of(level).dismiss(owner.getUUID());
		long time = level.getGameTime();
		for (SuitSentry suit : called(level, owner.getUUID())) {
			Stations.hold(level, suit.blockPosition());
			suit.prolong(time += BETWEEN);
		}
	}

	// ------------------------------------------------------------------------------------------------ fighting together

	private static void tick(MinecraftServer server) {
		// One that has lived on without saying so does something else. Where the land has stopped it has not.
		OUT.entrySet().removeIf(e -> e.getKey().isRemoved() || !e.getKey().isAlive() || e.getKey().tickCount != e.getValue().age);
		Map<ServerPlayer, List<SuitSentry>> called = new HashMap<>();
		for (SuitSentry suit : OUT.keySet()) {
			if (suit.task().isCalled() && suit.master() instanceof ServerPlayer owner && owner.isAlive() && owner.level() == suit.level()) called.computeIfAbsent(owner, o -> new ArrayList<>()).add(suit);
		}
		called.forEach((owner, suits) -> {
			for (SuitSentry suit : suits) if (suit.distanceTo(owner) > STAYS) catchUp(owner, suit);
			if (server.getTickCount() % LOOK == 0) share(owner, suits.stream().filter(s -> !s.isRemoved()).toList());
		});
	}

	/** Before the land it is on stops: through the sky, or home if it cannot pay for that. */
	private static void catchUp(ServerPlayer owner, SuitSentry suit) {
		ServerLevel level = owner.level();
		long now = level.getGameTime();
		if (suit.task().until() <= now) return;
		if (suit.isBusy()) {
			Stations.hold(level, suit.blockPosition());
			return;
		}
		if (Stations.of(level).dispatch(level, suit, suit.task(), owner)) return;
		Stations.hold(level, suit.blockPosition());
		suit.prolong(now);
	}

	/** Looks around once for all of them, and tells each whom to fight. */
	private static void share(ServerPlayer owner, List<SuitSentry> suits) {
		List<SuitSentry> able = suits.stream().filter(s -> !s.isBusy()).toList();
		if (able.isEmpty()) return;
		List<LivingEntity> friends = owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(AROUND), e -> e == owner || e.isAlive() && (e instanceof Player || e instanceof OwnableEntity) && Combat.isFriend(owner, e));
		Set<LivingEntity> hurt = new HashSet<>();
		for (LivingEntity friend : friends) {
			LivingEntity by = friend.getLastHurtByMob();
			if (by == null || friend.tickCount - friend.getLastHurtByMobTimestamp() >= FRESH || by.level() != owner.level() || by.distanceTo(owner) >= AROUND) continue;
			if (friend == owner || !(by instanceof Player)) hurt.add(by); // what players have between them is not their business
		}
		Set<LivingEntity> all = new HashSet<>(owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(AROUND), e -> e instanceof Enemy && e.isAlive()));
		all.addAll(hurt);
		int fired = suits.stream().mapToInt(SuitSentry::shotsAtPlayers).sum();
		List<SuitTargets.Foe<LivingEntity>> foes = all.stream().filter(e -> able.stream().anyMatch(s -> s.mayFight(e))).sorted(Comparator.comparingDouble(owner::distanceToSqr)).limit(CROWD)
				.filter(e -> owner.hasLineOfSight(e) || able.stream().anyMatch(s -> s.isAfter(e) || s.hasLineOfSight(e)))
				.map(e -> new SuitTargets.Foe<>(e, e.position(), hurt.contains(e) || e instanceof Mob mob && mob.getTarget() != null && friends.contains(mob.getTarget()),
						// One suit, and the two shots an order is worth, for all of them together.
						!(e instanceof Player) ? Integer.MAX_VALUE : fired < SuitSentry.SHOTS_AT_PLAYERS ? 1 : 0)).toList();
		Map<SuitSentry, LivingEntity> shared = SuitTargets.share(able.stream().map(s -> new SuitTargets.Fighter<SuitSentry, LivingEntity>(s, s.position(), s.getTarget())).toList(), foes, owner.position());
		for (SuitSentry suit : able) {
			LivingEntity target = shared.get(suit);
			if (target != suit.getTarget()) suit.setTarget(target != null && suit.mayFight(target) ? target : null);
		}
	}
}
