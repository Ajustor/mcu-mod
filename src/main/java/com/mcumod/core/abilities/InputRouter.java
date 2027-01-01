package com.mcumod.core.abilities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Resolves "player pressed slot X" into a concrete ability. Worn and held equipment offers one ability per place
 * ({@link #equipment}, higher priority providers win); what the player put on a key goes first, as long as it can work
 * right now or the equipment offers it. An ability moved to another key leaves its own, which takes over what it replaced: keys are
 * exchanged, nothing is doubled and nothing silently disappears.
 * <p>A key left with nothing takes what is offered in reserve ({@link ActionSlot#reserve}), in order, unless it is claimed ({@link #claim}).
 * That depends on what is offered and assigned alone, never on whether an ability could be used at this very moment nor on crouching, so the
 * keys stay still. What finds no key is told by {@link #withoutKey}: the player puts it where they like.
 * <p>Crouching gives some keys a second ability ({@link #registerCrouched}). It goes with the ability it doubles, on whatever key that is.
 */
public final class InputRouter {

	/** Free keys, the least contested first: hardly anything one holds or wears uses SLOT_5 or UTILITY, nearly everything uses PRIMARY. */
	private static final List<ActionSlot> FREE = List.of(ActionSlot.SLOT_5, ActionSlot.SLOT_6, ActionSlot.UTILITY, ActionSlot.ULTIMATE, ActionSlot.SECONDARY, ActionSlot.PRIMARY);

	private record Entry(int priority, AbilityProvider provider) {
	}

	private record Offer(int priority, AbilityProvider.Grant grant) {

		AbilityId ability() {
			return grant.ability();
		}
	}

	/**
	 * What is where, standing.
	 *
	 * @param offered what the equipment puts on each place, by itself
	 * @param keys    what each key does
	 * @param chosen  those of the keys that do what the player chose
	 * @param left    offered in reserve or put aside, and on no key
	 */
	private record Layout(Map<ActionSlot, Offer> offered, Map<ActionSlot, AbilityProvider.Grant> keys, Set<ActionSlot> chosen, Set<AbilityId> left) {

		boolean onKey(AbilityId ability) {
			return keys.values().stream().anyMatch(grant -> grant.ability().equals(ability));
		}

		/** Where the equipment puts it, or null. */
		ActionSlot place(AbilityId ability) {
			for (Map.Entry<ActionSlot, Offer> one : offered.entrySet()) if (one.getValue().ability().equals(ability)) return one.getKey();
			return null;
		}
	}

	private final AbilityRegistry registry;
	private final List<Entry> providers = new ArrayList<>(), crouched = new ArrayList<>();
	private record Taker(Predicate<AbilityCaster> now, AbilityProvider provider) {
	}

	private final List<Taker> takers = new ArrayList<>();
	private final List<BiPredicate<AbilityCaster, ActionSlot>> claims = new ArrayList<>();
	/** First of those that take turns, by each of them. */
	private final Map<AbilityId, AbilityId> turns = new HashMap<>();

	public InputRouter(AbilityRegistry registry) {
		this.registry = registry;
	}

	public void register(int priority, AbilityProvider provider) {
		add(providers, priority, provider);
	}

	/**
	 * What crouching makes of a place, whether one crouches now or not. Behind whatever has a higher priority there; alone on the key when nothing
	 * else is offered there.
	 */
	public void registerCrouched(int priority, AbilityProvider provider) {
		add(crouched, priority, provider);
	}

	private static void add(List<Entry> to, int priority, AbilityProvider provider) {
		to.add(new Entry(priority, provider));
		to.sort(Comparator.comparingInt(Entry::priority).reversed());
	}

	/**
	 * Something that has all the keys for a while, also those it has no use for, before what the player chose and whether they crouch or not. Only {@link #resolve}
	 * knows of it: what the player wears and chose is as it was underneath, may still be changed there, and is back as soon as it lets go.
	 */
	public void takeOver(Predicate<AbilityCaster> now, AbilityProvider taker) {
		takers.add(new Taker(now, taker));
	}

	/** Whether something has all of their keys at this moment. */
	public boolean isTaken(AbilityCaster caster) {
		return takers.stream().anyMatch(taker -> taker.now.test(caster));
	}

	/** Keys that something of theirs comes back to from one moment to the next, a thrown weapon, a tool put in hand: nothing in reserve goes there meanwhile. */
	public void claim(BiPredicate<AbilityCaster, ActionSlot> claim) {
		claims.add(claim);
	}

	public boolean isClaimed(AbilityCaster caster, ActionSlot slot) {
		return claims.stream().anyMatch(claim -> claim.test(caster, slot));
	}

	/** One place offers them in turn: the key that was given one of them does whichever is there now. */
	public void takeTurns(List<AbilityId> abilities) {
		abilities.forEach(ability -> turns.put(ability, abilities.getFirst()));
	}

	/** The same one for all those that take turns; what is saved. */
	public AbilityId canonical(AbilityId ability) {
		return turns.getOrDefault(ability, ability);
	}

	/** What the equipment alone puts on this place. */
	public Optional<AbilityProvider.Grant> equipment(AbilityCaster caster, ActionSlot slot) {
		return offer(providers, caster, slot).map(Offer::grant);
	}

	private static Optional<Offer> offer(List<Entry> from, AbilityCaster caster, ActionSlot slot) {
		for (Entry e : from) {
			Optional<AbilityProvider.Grant> grant = e.provider().provide(caster, slot);
			if (grant.isPresent()) return Optional.of(new Offer(e.priority(), grant.get()));
		}
		return Optional.empty();
	}

	/** Everything the equipment offers, also what another ability keeps off its key, and what only crouching gives. */
	public Set<AbilityId> offers(AbilityCaster caster) {
		return offers(caster, List.of(ActionSlot.values()));
	}

	/** Everything offered on these places. */
	public Set<AbilityId> offers(AbilityCaster caster, List<ActionSlot> places) {
		Set<AbilityId> out = new LinkedHashSet<>();
		for (List<Entry> from : List.of(providers, crouched)) {
			for (Entry e : from) for (ActionSlot slot : places) e.provider().provide(caster, slot).ifPresent(grant -> out.add(grant.ability()));
		}
		return out;
	}

	/** What a press of that key does now. Nothing for a place that is no key. */
	public Optional<AbilityProvider.Grant> resolve(AbilityCaster caster, ActionSlot slot) {
		if (!slot.isKey()) return Optional.empty();
		for (Taker taker : takers) if (taker.now.test(caster)) return taker.provider.provide(caster, slot);
		Layout layout = layout(caster);
		Optional<AbilityProvider.Grant> standing = Optional.ofNullable(layout.keys.get(slot));
		return caster.isCrouching() ? crouched(caster, layout, slot).or(() -> standing) : standing;
	}

	/** The same whether one crouches or not. */
	public Optional<AbilityProvider.Grant> standing(AbilityCaster caster, ActionSlot slot) {
		return Optional.ofNullable(layout(caster).keys.get(slot));
	}

	/** What a press of that key does crouching, when it is something else. */
	public Optional<AbilityProvider.Grant> crouching(AbilityCaster caster, ActionSlot slot) {
		return slot.isKey() ? crouched(caster, layout(caster), slot) : Optional.empty();
	}

	/** What the player put on that key, whether it can work now or not: of those that take turns, the one there is now. */
	public Optional<AbilityId> chosen(AbilityCaster caster, ActionSlot slot) {
		return slot.isKey() ? caster.assigned(slot).map(id -> turns.containsKey(id) ? turn(offered(caster), id) : id) : Optional.empty();
	}

	/** Offered by the equipment, standing or crouching, but on no key: there are not enough of them, or the player gave theirs to something else. */
	public Set<AbilityId> withoutKey(AbilityCaster caster) {
		Layout layout = layout(caster);
		Set<AbilityId> out = new LinkedHashSet<>(layout.left);
		for (ActionSlot place : ActionSlot.values()) {
			Optional<AbilityId> second = offer(crouched, caster, place).map(Offer::ability);
			if (second.isPresent() && !layout.onKey(second.get()) && !isWithinReach(caster, layout, second.get())) out.add(second.get());
		}
		return out;
	}

	private boolean isWithinReach(AbilityCaster caster, Layout layout, AbilityId second) {
		return ActionSlot.keys().stream().anyMatch(key -> crouched(caster, layout, key).filter(grant -> grant.ability().equals(second)).isPresent());
	}

	/** What crouching makes of that key: the second ability of its place when nothing else is there, else that of the ability it has. */
	private Optional<AbilityProvider.Grant> crouched(AbilityCaster caster, Layout layout, ActionSlot key) {
		if (!layout.offered.containsKey(key) && !layout.chosen.contains(key)) {
			Optional<AbilityProvider.Grant> alone = second(caster, layout, key);
			if (alone.isPresent()) return alone;
		}
		AbilityProvider.Grant standing = layout.keys.get(key);
		ActionSlot place = standing == null ? null : layout.place(standing.ability());
		return place == null ? Optional.empty() : second(caster, layout, place);
	}

	private Optional<AbilityProvider.Grant> second(AbilityCaster caster, Layout layout, ActionSlot place) {
		Offer first = layout.offered.get(place);
		return offer(crouched, caster, place).filter(offer -> first == null || offer.priority() > first.priority())
				.map(Offer::grant).filter(grant -> !layout.onKey(grant.ability()));
	}

	private Map<ActionSlot, Offer> offered(AbilityCaster caster) {
		Map<ActionSlot, Offer> out = new EnumMap<>(ActionSlot.class);
		for (ActionSlot slot : ActionSlot.values()) offer(providers, caster, slot).ifPresent(offer -> out.put(slot, offer));
		return out;
	}

	private AbilityId turn(Map<ActionSlot, Offer> offered, AbilityId ability) {
		AbilityId first = canonical(ability);
		return offered.values().stream().map(Offer::ability).filter(id -> canonical(id).equals(first)).findFirst().orElse(ability);
	}

	private Layout layout(AbilityCaster caster) {
		Map<ActionSlot, Offer> offered = offered(caster);
		Set<AbilityId> winners = new LinkedHashSet<>();
		offered.values().forEach(offer -> winners.add(offer.ability()));

		Map<ActionSlot, AbilityProvider.Grant> keys = new EnumMap<>(ActionSlot.class);
		Set<ActionSlot> chosen = EnumSet.noneOf(ActionSlot.class), asleep = EnumSet.noneOf(ActionSlot.class);
		Map<AbilityId, ActionSlot> moved = new HashMap<>();
		for (ActionSlot key : ActionSlot.keys()) {
			Optional<AbilityId> asked = caster.assigned(key).map(id -> turn(offered, id));
			if (asked.isEmpty()) continue;
			AbilityId id = asked.get();
			if (!isAwake(caster, key, id, winners) || moved.putIfAbsent(id, key) != null) {
				asleep.add(key);
				continue;
			}
			chosen.add(key);
			keys.put(key, new AbilityProvider.Grant(id, AbilitySource.INNATE, 1));
		}

		// What the equipment puts on a key goes where the ability that took its place comes from: a place in reserve, for those that came from there.
		Set<AbilityId> reserve = new LinkedHashSet<>();
		Map<AbilityId, AbilityProvider.Grant> grants = new HashMap<>();
		for (ActionSlot slot : ActionSlot.values()) {
			if (chosen.contains(slot)) continue;
			AbilityProvider.Grant own = exchanged(offered, moved, slot);
			if (own == null) continue;
			if (slot.isKey()) keys.put(slot, own);
			else {
				reserve.add(own.ability());
				grants.putIfAbsent(own.ability(), own);
			}
		}
		// Then what something else hides on these places: here there is room for both.
		for (ActionSlot place : ActionSlot.reserve()) {
			for (Entry e : providers) e.provider().provide(caster, place).ifPresent(grant -> {
				reserve.add(grant.ability());
				grants.putIfAbsent(grant.ability(), grant);
			});
		}
		keys.values().forEach(grant -> reserve.remove(grant.ability()));
		for (boolean awake : new boolean[]{true, false}) { // a key whose ability is away until another suit is worn comes last: it moves nothing
			for (ActionSlot key : FREE) {
				if (reserve.isEmpty()) break;
				if (keys.containsKey(key) || asleep.contains(key) == awake || isClaimed(caster, key)) continue;
				AbilityId next = reserve.iterator().next();
				reserve.remove(next);
				keys.put(key, grants.get(next));
			}
		}
		Set<AbilityId> left = new LinkedHashSet<>(reserve);
		winners.forEach(left::add);
		keys.values().forEach(grant -> left.remove(grant.ability()));
		return new Layout(offered, keys, chosen, left);
	}

	/** The player's choice stays on its key if it can work now, or if what one wears and holds is made for it: not on the ground, or under water, is no reason. */
	private boolean isAwake(AbilityCaster caster, ActionSlot key, AbilityId ability, Set<AbilityId> winners) {
		return registry.get(ability).filter(a -> winners.contains(ability)
				|| a.checkPrerequisites(new AbilityContext(caster, key, AbilitySource.INNATE, 1))).isPresent();
	}

	private static AbilityProvider.Grant exchanged(Map<ActionSlot, Offer> offered, Map<AbilityId, ActionSlot> moved, ActionSlot slot) {
		ActionSlot place = slot;
		for (int i = 0; i < ActionSlot.values().length; i++) {
			Offer own = offered.get(place);
			if (own == null) return null;
			ActionSlot movedTo = moved.get(own.ability());
			if (movedTo == null) return own.grant();
			place = movedTo;
		}
		return null;
	}
}
