package com.mcumod.core.combo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Remembers what everybody did lately and recognises what two of them do together. Nothing to do with
 * {@link com.mcumod.core.abilities.ComboTracker}, the spells one caster weaves alone. No game class in here.
 */
public final class TeamComboTracker {

	/** Ticks before the same two can make the same one again. */
	public static final int REST = 400;

	/**
	 * @param first   what prepared it, by another player than {@code second}
	 * @param targets all those the gesture completes it on: several may have been bound at once
	 */
	public record Match(TeamCombo combo, Deed first, Deed second, List<Object> targets) {
	}

	private record Rest(String combo, Set<Object> pair) {
	}

	private final BiPredicate<Object, Object> partners;
	private final List<TeamCombo> combos = new ArrayList<>();
	/** The latest first. */
	private final List<Deed> past = new ArrayList<>();
	private final Map<Rest, Long> rests = new HashMap<>();

	/** @param partners whether these two may do something together, now */
	public TeamComboTracker(BiPredicate<Object, Object> partners) {
		this.partners = partners;
	}

	public void register(TeamCombo combo) {
		if (combos.stream().anyMatch(c -> c.id().equals(combo.id()))) throw new IllegalStateException("Duplicate combo " + combo.id());
		combos.add(combo);
		combos.sort(Comparator.comparingInt(TeamCombo::precision).reversed());
	}

	public List<TeamCombo> combos() {
		return List.copyOf(combos);
	}

	/**
	 * All that one gesture did. At most one combo comes of it, and then it prepares no other; otherwise it is remembered.
	 *
	 * @param standing what goes on right now, of others
	 * @param fits     whether that one makes sense where they are; else the next one is tried
	 */
	public Optional<Match> act(List<Deed> deeds, List<Deed> standing, Predicate<Match> fits) {
		Optional<Match> match = complete(deeds, standing, fits);
		if (match.isEmpty()) deeds.forEach(past::addFirst);
		return match;
	}

	/** The same, of something that does not count by itself. */
	public Optional<Match> complete(List<Deed> deeds, List<Deed> standing, Predicate<Match> fits) {
		if (deeds.isEmpty()) return Optional.empty();
		long now = deeds.getLast().when();
		int longest = combos.stream().mapToInt(TeamCombo::window).max().orElse(0);
		past.removeIf(d -> now - d.when() > longest);
		List<Deed> before = standing.isEmpty() ? past : Stream.concat(standing.stream(), past.stream()).toList();
		for (TeamCombo combo : combos) for (Deed deed : deeds) for (Deed first : combo.prepared(deed, before)) {
			if (first.who().equals(deed.who()) || !partners.test(first.who(), deed.who()) || isResting(combo.id(), first.who(), deed.who(), now)) continue;
			List<Object> targets = deeds.stream().filter(d -> d.whom() != null && combo.prepared(d, before).stream().anyMatch(p -> p.who().equals(first.who()))).map(Deed::whom).distinct().toList();
			Match match = new Match(combo, first, deed, targets);
			if (!fits.test(match)) continue;
			// What these two did to them is spent.
			past.removeIf(d -> d == first || (d.who().equals(first.who()) || d.who().equals(deed.who())) && targets.contains(d.whom()));
			rest(combo.id(), first.who(), deed.who(), now);
			return Optional.of(match);
		}
		return Optional.empty();
	}

	/** What that ally could complete, now that this is done. */
	public List<TeamCombo> awaited(Deed deed, Object ally) {
		if (!partners.test(deed.who(), ally)) return List.of();
		return combos.stream().filter(combo -> combo.awaits(deed, ally, past) && !isResting(combo.id(), deed.who(), ally, deed.when())).toList();
	}

	public boolean isResting(String combo, Object one, Object other, long now) {
		Long until = rests.get(new Rest(combo, Set.of(one, other)));
		return until != null && now < until;
	}

	/** Whatever is worth it only once in a while, for these two. */
	public void rest(String combo, Object one, Object other, long now) {
		rests.values().removeIf(until -> now >= until);
		rests.put(new Rest(combo, Set.of(one, other)), now + REST);
	}

	/** They left. Coming back at once does not make the wait shorter. */
	public void forget(Object who) {
		past.removeIf(d -> d.who().equals(who) || Objects.equals(d.whom(), who));
	}

	public void clear() {
		past.clear();
		rests.clear();
	}
}
