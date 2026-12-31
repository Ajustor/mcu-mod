package com.mcumod.phases.combo;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.combo.TeamComboTracker;
import com.mcumod.core.combo.TeamComboTracker.Match;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.phases.combo.ComboEffect.Shown;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.phase1.ability.ShieldGuard;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.side.Sides;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * The team combos in the game: tells {@link TeamComboTracker} what everybody does, and plays what it recognises.
 *
 * <p>Two signals feed it. A cast: {@link #during} runs what every ability does. A hit: any damage asked meanwhile in the name of that player,
 * or later by what the ability sent flying, belongs to it. What is neither (lightning, a raised shield, a jump, a web) says so where it happens.
 * Server thread only.
 */
public final class TeamCombos {

	/** What is no ability has a name too. First of all: the combos are made of them. */
	static final String GUARD = ShieldGuard.ID.toString(), LIGHTNING = ThorAbilities.STRIKE.toString(), HAMMER = ThorAbilities.THROW.toString(), WEB = SpiderAbilities.SHOT.toString(), MELEE = "melee";

	/** All of them. A new one is a class and its name here; whatever draws it is in the client's {@code ComboFx}. */
	private static final List<ComboEffect> ALL = List.of(new Overcharge(), new Gong(), new Fan(), new Springboard(), new Thunder(), new Vice(), new DoubleHit(), new ChargedWeb(), new GivenBack(),
			new Passenger(), new Assault());

	/** Blocks within which friends are told that something is ready. */
	private static final double TOLD = 48;
	/** A held ability strikes anew that often. */
	private static final int AGAIN = 20;
	/** A raised shield is told of that often, for a little longer. */
	private static final int GUARD_EVERY = 10, GUARD_LASTS = 16;

	/** One press of a key and all that comes of it, for as long as it flies. */
	private static final class Gesture {
		final ServerPlayer who;
		final String what;
		final long id = ++gestures, since;
		final Set<LivingEntity> touched = new HashSet<>();
		final List<Entity> thrown = new ArrayList<>();
		/** A combo came of it: there will be no other. */
		boolean spent;

		Gesture(ServerPlayer who, String what) {
			this.who = who;
			this.what = what;
			since = time(who);
		}
	}

	private record Frame(Gesture gesture, Map<LivingEntity, Float> hits) {
	}

	/** One key of one player. */
	private record Press(UUID who, String what) {
	}

	private static final Map<String, ComboEffect> EFFECTS = new HashMap<>();
	private static final TeamComboTracker TRACKER = new TeamComboTracker(TeamCombos::partners);
	/** The last one of each key: what goes on after it is still the same. */
	private static final Map<Press, Gesture> HELD = new HashMap<>();
	private static final Map<Entity, Gesture> FLYING = new WeakHashMap<>();
	/** What flies strikes in the middle of its own move: seen to once everybody has moved. */
	private static final Map<Gesture, Map<LivingEntity, Float>> STRUCK = new LinkedHashMap<>();
	/** Caught in a web during this tick, and whose: told once the whole web is there. */
	private static final Map<LivingEntity, ServerPlayer> WRAPPED = new LinkedHashMap<>();
	private static MinecraftServer server;
	private static long gestures;
	private static Frame frame;
	private static boolean quiet;

	private TeamCombos() {
	}

	public static void register() {
		for (ComboEffect effect : ALL) {
			EFFECTS.put(effect.combo().id(), effect);
			TRACKER.register(effect.combo());
		}
		PayloadTypeRegistry.clientboundPlay().register(ComboReady.TYPE, ComboReady.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ComboFired.TYPE, ComboFired.CODEC);
		GivenBack.register();
		ShoulderRide.register();
		// Registered after those who refuse a blow: what they refuse has touched nobody.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			touched(victim, source, amount);
			return true;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (frame == null || quiet || !(entity instanceof Projectile shot) || shot.getOwner() != frame.gesture.who) return;
			FLYING.put(entity, frame.gesture);
			frame.gesture.thrown.add(entity);
		});
		ServerTickEvents.END_SERVER_TICK.register(TeamCombos::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player));
		ServerLifecycleEvents.SERVER_STARTED.register(started -> server = started);
		ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> {
			TRACKER.clear();
			HELD.clear();
			FLYING.clear();
			STRUCK.clear();
			WRAPPED.clear();
			ALL.forEach(ComboEffect::clear);
			server = null;
		});
	}

	/** What they had begun leads to nothing any more. */
	public static void forget(ServerPlayer player) {
		TRACKER.forget(player.getUUID());
		HELD.keySet().removeIf(press -> press.who.equals(player.getUUID()));
	}

	// ------------------------------------------------------------------------------------------------ who

	/** Two players, both there, who are friends. Two of one team may be on opposed sides: these make nothing together. */
	static boolean partners(ServerPlayer one, ServerPlayer other) {
		return one != other && one.level() == other.level() && one.isAlive() && other.isAlive() && !one.isSpectator() && !other.isSpectator()
				&& Combat.isFriend(one, other) && !Sides.areFoes(one, other) && !duel(one, other);
	}

	/** Each has just struck the other: a stray blow is no duel. */
	private static boolean duel(ServerPlayer one, ServerPlayer other) {
		return one.getLastHurtByPlayer() == other && other.getLastHurtByPlayer() == one;
	}

	private static boolean partners(Object one, Object other) {
		ServerPlayer a = player(one), b = player(other);
		return a != null && b != null && partners(a, b);
	}

	private static ServerPlayer player(Object id) {
		return server == null ? null : server.getPlayerList().getPlayer((UUID) id);
	}

	static long time(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	// ------------------------------------------------------------------------------------------------ what they do

	/** Runs what an ability does. @param counts whether that is when it takes effect: at once, or for a held one as its charge ends */
	public static boolean during(ServerPlayer player, AbilityId ability, boolean counts, BooleanSupplier act) {
		if (quiet) return act.getAsBoolean();
		Press press = new Press(player.getUUID(), ability.toString());
		Gesture before = HELD.get(press);
		Frame outer = frame, own = frame = new Frame(gesture(player, ability.toString(), counts), new LinkedHashMap<>());
		boolean done;
		try {
			done = act.getAsBoolean();
		} finally {
			frame = outer;
		}
		// Pressed for nothing in the middle of it: what goes on is still what was begun.
		if (counts && !done && before != null) HELD.put(press, before);
		settle(own.gesture, counts && done, own.hits);
		return done;
	}

	/** What that same press still does once its cast is over, one blow after the other: a row of claws, blades that fall. All of it is one gesture. */
	public static void still(ServerPlayer player, AbilityId ability, Runnable act) {
		during(player, ability, false, () -> {
			act.run();
			return true;
		});
	}

	/** What an ability does once its cast is over, other than by something it threw: a kick that lands, a ball that bursts. */
	public static void later(ServerPlayer player, AbilityId ability, Runnable act) {
		if (quiet) {
			act.run();
			return;
		}
		Frame outer = frame, own = frame = new Frame(new Gesture(player, ability.toString()), new LinkedHashMap<>());
		try {
			act.run();
		} finally {
			frame = outer;
		}
		settle(own.gesture, false, own.hits);
	}

	/**
	 * Something that is neither a cast nor a blow, said where it happens.
	 *
	 * @param whom   who it was done to, or null
	 * @param flying what did it, when it was sent from afar; else null
	 * @return whether it completed a combo
	 */
	static boolean tell(ServerPlayer who, Way way, String what, Entity whom, Vec3 at, Entity flying) {
		if (quiet) return false;
		Gesture of = flying != null ? FLYING.get(flying) : frame != null && frame.gesture.who == who ? frame.gesture : null, gesture = of == null ? new Gesture(who, what) : of;
		if (gesture.spent) return false;
		Deed deed = deed(gesture, way, what, whom, at);
		if (play(TRACKER.act(List.of(deed), List.of(), m -> fits(m, gesture, Map.of())), gesture, Map.of())) return true;
		ready(who, deed);
		return false;
	}

	/** Somebody is caught in a web of that player. There is nobody in a double: nothing comes of it, as of the blows it takes. */
	public static void wrapped(ServerPlayer spider, LivingEntity target) {
		if (!quiet && !(target instanceof WalkingDouble)) WRAPPED.put(target, spider);
	}

	static boolean isQuiet() {
		return quiet;
	}

	private static Gesture gesture(ServerPlayer player, String what, boolean counts) {
		Press press = new Press(player.getUUID(), what);
		Gesture held = HELD.get(press);
		if (!counts && held != null && held.who == player && time(player) - held.since < AGAIN) return held;
		Gesture gesture = new Gesture(player, what);
		HELD.put(press, gesture);
		return gesture;
	}

	private static void touched(LivingEntity victim, DamageSource source, float amount) {
		if (quiet || amount <= 0) return;
		Gesture flying = source.getDirectEntity() == null ? null : FLYING.get(source.getDirectEntity());
		if (flying != null) {
			if (victim != flying.who && flying.touched.add(victim)) STRUCK.computeIfAbsent(flying, g -> new LinkedHashMap<>()).put(victim, amount);
		} else if (frame != null && source.getEntity() == frame.gesture.who && victim != frame.gesture.who && frame.gesture.touched.add(victim)) {
			frame.hits.put(victim, amount);
		}
	}

	private static void settle(Gesture gesture, boolean cast, Map<LivingEntity, Float> hits) {
		if (gesture.spent || !cast && hits.isEmpty()) return;
		List<Deed> deeds = new ArrayList<>();
		if (cast) deeds.add(deed(gesture, Way.CAST, gesture.what, null, gesture.who.position()));
		hits.keySet().forEach(e -> deeds.add(deed(gesture, Way.HIT, gesture.what, e, e.position())));
		if (play(TRACKER.act(deeds, List.of(), m -> fits(m, gesture, hits)), gesture, hits)) return;
		deeds.forEach(deed -> ready(gesture.who, deed));
	}

	private static Deed deed(Gesture gesture, Way way, String what, Entity whom, Vec3 at) {
		return new Deed(gesture.who.getUUID(), way, what, whom == null ? null : whom.getUUID(), gesture.who.level().dimension().identifier().toString(), at.x, at.y, at.z, time(gesture.who), gesture.id);
	}

	/** The lightning of Thor comes down there. @return whom it charges rather than hurts */
	public static Predicate<LivingEntity> lightning(ServerPlayer thor, Vec3 at) {
		if (quiet) return e -> false;
		Gesture gesture = new Gesture(thor, LIGHTNING);
		List<Deed> deeds = new ArrayList<>();
		for (ServerPlayer player : thor.level().players()) {
			if (partners(thor, player) && Overcharge.canTake(player) && Blows.distance(player, at) <= Overcharge.REACH) deeds.add(deed(gesture, Way.LANDS, LIGHTNING, player, at));
		}
		if (deeds.isEmpty()) deeds.add(deed(gesture, Way.LANDS, LIGHTNING, null, at));
		if (!play(TRACKER.act(deeds, List.of(), m -> fits(m, gesture, Map.of())), gesture, Map.of())) deeds.forEach(deed -> ready(thor, deed));
		return e -> Overcharge.isCharged(e, thor);
	}

	/**
	 * What {@code who} does meets the shield that {@code bearer} holds up.
	 *
	 * @param flying what they threw, or null for what they are doing now
	 * @return whether the two make something of it
	 */
	static boolean onShield(ServerPlayer who, Way way, String what, ServerPlayer bearer, Entity flying) {
		if (quiet || !partners(who, bearer)) return false;
		Gesture of = flying != null ? FLYING.get(flying) : frame != null && frame.gesture.who == who ? frame.gesture : null, gesture = of == null ? new Gesture(who, what) : of;
		if (gesture.spent) return false;
		Deed up = deed(new Gesture(bearer, GUARD), Way.STANDS, GUARD, null, bearer.position());
		return play(TRACKER.complete(List.of(deed(gesture, way, what, bearer, bearer.position())), List.of(up), m -> fits(m, gesture, Map.of())), gesture, Map.of());
	}

	static boolean isResting(String combo, ServerPlayer one, ServerPlayer other) {
		return TRACKER.isResting(combo, one.getUUID(), other.getUUID(), time(one));
	}

	/** Something worth it once in a while, that is no combo. @return false if these two have to wait */
	static boolean once(String what, ServerPlayer one, ServerPlayer other) {
		if (TRACKER.isResting(what, one.getUUID(), other.getUUID(), time(one))) return false;
		TRACKER.rest(what, one.getUUID(), other.getUUID(), time(one));
		return true;
	}

	/** Runs it without the combos hearing of it. */
	static void quietly(Runnable act) {
		boolean before = quiet;
		quiet = true;
		try {
			act.run();
		} finally {
			quiet = before;
		}
	}

	private static void tick(MinecraftServer server) {
		if (!STRUCK.isEmpty()) {
			Map<Gesture, Map<LivingEntity, Float>> struck = new LinkedHashMap<>(STRUCK);
			STRUCK.clear();
			struck.forEach((gesture, hits) -> settle(gesture, false, hits));
		}
		if (!WRAPPED.isEmpty()) {
			Map<LivingEntity, ServerPlayer> wrapped = new LinkedHashMap<>(WRAPPED);
			WRAPPED.clear();
			wrapped.forEach((target, spider) -> tell(spider, Way.BINDS, WEB, target, target.position(), null));
		}
		quietly(() -> ALL.forEach(effect -> effect.tick(server)));
		if (server.getTickCount() % GUARD_EVERY != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (ShieldGuard.isUp(player)) ready(player, deed(new Gesture(player, GUARD), Way.STANDS, GUARD, null, player.position()));
		}
	}

	// ------------------------------------------------------------------------------------------------ what comes of it

	private static LivingEntity living(ServerLevel level, Object id) {
		return id != null && level.getEntity((UUID) id) instanceof LivingEntity living ? living : null;
	}

	private static Moment moment(Match match, Gesture gesture, Map<LivingEntity, Float> hits) {
		ServerPlayer first = player(match.first().who()), second = player(match.second().who());
		ServerLevel level = second.level();
		List<LivingEntity> targets = match.targets().stream().map(id -> living(level, id)).filter(e -> e != null && e.isAlive()).toList();
		return new Moment(level, first, second, match.first(), match.second(), living(level, match.first().whom()), targets, hits, gesture.thrown);
	}

	private static boolean fits(Match match, Gesture gesture, Map<LivingEntity, Float> hits) {
		return EFFECTS.get(match.combo().id()).fits(moment(match, gesture, hits));
	}

	private static boolean play(Optional<Match> match, Gesture gesture, Map<LivingEntity, Float> hits) {
		if (match.isEmpty()) return false;
		gesture.spent = true;
		Moment moment = moment(match.get(), gesture, hits);
		String id = match.get().combo().id();
		int rgb = colour(moment.first(), match.get().first().what());
		List<Entity> others = new ArrayList<>();
		quietly(() -> others.addAll(EFFECTS.get(id).go(moment)));
		ComboFired fired = new ComboFired(id, moment.first().getId(), moment.second().getId(), others.stream().map(Entity::getId).toList(), rgb);
		Set<ServerPlayer> around = new HashSet<>(PlayerLookup.tracking(moment.second()));
		around.addAll(PlayerLookup.tracking(moment.first()));
		around.addAll(List.of(moment.first(), moment.second()));
		around.forEach(player -> ServerPlayNetworking.send(player, fired));
		Component name = Component.translatable("combo.mcu.announce", Component.translatable("combo.mcu." + id).withColor(rgb), Component.translatable("combo.mcu." + id + ".text"));
		moment.first().sendOverlayMessage(name);
		moment.second().sendOverlayMessage(name);
		return true;
	}

	/** Shown to whoever prepared it and to their friends, if one of them can do something with it. */
	private static void ready(ServerPlayer first, Deed deed) {
		List<ServerPlayer> friends = first.level().players().stream().filter(p -> partners(first, p) && p.distanceToSqr(first) < TOLD * TOLD).toList();
		Map<Shown, Integer> shown = new EnumMap<>(Shown.class);
		for (ServerPlayer friend : friends) for (TeamCombo combo : TRACKER.awaited(deed, friend.getUUID())) {
			ComboEffect effect = EFFECTS.get(combo.id());
			if (!effect.offers(first, friend, deed)) continue;
			effect.prepared(first, friend);
			shown.merge(effect.shown(), deed.way() == Way.STANDS ? GUARD_LASTS : combo.window(), Math::max);
		}
		shown.forEach((where, ticks) -> {
			Entity on = where == Shown.SHIELD ? first : where == Shown.TARGET ? living(first.level(), deed.whom()) : null;
			if (where != Shown.GROUND && (on == null || !on.isAlive())) return;
			ComboReady ready = new ComboReady(where.ordinal(), on == null ? -1 : on.getId(), new Vec3(deed.x(), deed.y(), deed.z()), colour(first, deed.what()), ticks);
			ServerPlayNetworking.send(first, ready);
			friends.forEach(friend -> ServerPlayNetworking.send(friend, ready));
		});
	}

	/** Of the hero who does that. */
	private static int colour(ServerPlayer who, String what) {
		String path = what.equals(GUARD) ? SoldierAbilities.PATH : what.equals(MELEE) ? HeroExperience.mainPath(who) : McuCore.ABILITIES.get(AbilityId.parse(what)).map(ability -> ability.path()).orElse(null);
		HeroPath hero = path == null ? null : HeroPath.byId(path);
		return (hero == null ? 0xFFFFFF : hero.color()) & 0xFFFFFF;
	}
}
