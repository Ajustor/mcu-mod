package com.mcumod.core.combo;

import static com.mcumod.core.combo.Deed.Way.BINDS;
import static com.mcumod.core.combo.Deed.Way.CARRIES;
import static com.mcumod.core.combo.Deed.Way.CAST;
import static com.mcumod.core.combo.Deed.Way.FEEDS;
import static com.mcumod.core.combo.Deed.Way.HIT;
import static com.mcumod.core.combo.Deed.Way.LANDS;
import static com.mcumod.core.combo.Deed.Way.STANDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.AbilityCombo;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ComboTracker;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamComboTracker.Match;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tony, Thor, Steve, Bruce and those who came later, against somebody. */
class TeamComboTrackerTest {

	private static final String TONY = "tony", THOR = "thor", STEVE = "steve", BRUCE = "bruce", FOE = "foe", OTHER = "other foe";

	private final Set<Set<Object>> enemies = new HashSet<>();
	private TeamComboTracker tracker;
	private long turn;

	@BeforeEach
	void setUp() {
		tracker = new TeamComboTracker((one, other) -> !enemies.contains(Set.of(one, other)));
		tracker.register(new Volley("assault", 3, 40));
		tracker.register(new Relay("overcharge", Step.of(LANDS, "lightning"), Step.of(CAST, "repulsor", "unibeam"), Link.TO_SECOND, 0, 160));
		tracker.register(new Relay("fan", Step.of(STANDS, "guard"), Step.of(HIT, "repulsor", "unibeam"), Link.TO_FIRST));
		tracker.register(new Relay("thunder", Step.of(LANDS, "lightning"), Step.of(CAST, "clap"), Link.NEAR, 12, 60));
		tracker.register(new Relay("vice", Step.of(HIT, "whip", "bands"), Step.of(HIT, "smash"), Link.SAME_TARGET));
	}

	private Deed deed(Object who, Deed.Way way, String what, Object whom, double x, long when) {
		return new Deed(who, way, what, whom, "earth", x, 64, 0, when, ++turn);
	}

	private Deed hit(Object who, String what, Object whom, long when) {
		return deed(who, HIT, what, whom, 0, when);
	}

	private String act(Deed... deeds) {
		return tracker.act(List.of(deeds), List.of(), m -> true).map(m -> m.combo().id()).orElse("");
	}

	@Test
	void onePreparesAndAnotherTriggers() {
		assertEquals("", act(hit("strange", "whip", FOE, 0)));
		Match match = tracker.act(List.of(hit(BRUCE, "smash", FOE, 60)), List.of(), m -> true).orElseThrow();
		assertEquals("vice", match.combo().id());
		assertEquals("strange", match.first().who());
		assertEquals(BRUCE, match.second().who());
		assertEquals(List.of(FOE), match.targets());
	}

	@Test
	void notTheOtherWayRound() {
		act(hit(BRUCE, "smash", FOE, 0));
		assertEquals("", act(hit("strange", "whip", FOE, 10)));
	}

	@Test
	void notTooLate() {
		act(hit("strange", "whip", FOE, 0));
		assertEquals("", act(hit(BRUCE, "smash", FOE, 61)));
		act(deed(THOR, LANDS, "lightning", TONY, 0, 1000));
		assertEquals("", act(deed(TONY, CAST, "repulsor", null, 0, 1161)), "each has its own patience");
		act(deed(THOR, LANDS, "lightning", TONY, 0, 2000));
		assertEquals("overcharge", act(deed(TONY, CAST, "repulsor", null, 0, 2160)));
	}

	@Test
	void notOnSomebodyElseNorTooFar() {
		act(hit("strange", "whip", FOE, 0));
		assertEquals("", act(hit(BRUCE, "smash", OTHER, 10)));
		act(deed(THOR, LANDS, "lightning", null, 100, 20));
		assertEquals("", act(deed(BRUCE, CAST, "clap", null, 113, 30)));
		assertEquals("thunder", act(deed(BRUCE, CAST, "clap", null, 111, 31)));
		act(deed(THOR, LANDS, "lightning", null, 0, 500));
		assertEquals("", tracker.act(List.of(new Deed(BRUCE, CAST, "clap", null, "asgard", 0, 64, 0, 501, 99)), List.of(), m -> true).map(m -> m.combo().id()).orElse(""), "nor in another world");
	}

	@Test
	void onePlayerIsNotEnough() {
		act(hit(BRUCE, "whip", FOE, 0));
		assertEquals("", act(hit(BRUCE, "smash", FOE, 1)));
		for (int i = 0; i < 6; i++) assertEquals("", act(hit(BRUCE, "punch", FOE, 2 + i)), "nor to strike three times");
	}

	@Test
	void onlyThoseWhoGoTogether() {
		enemies.add(Set.of("strange", BRUCE));
		act(hit("strange", "whip", FOE, 0));
		assertEquals("", act(hit(BRUCE, "smash", FOE, 1)));
		assertTrue(tracker.awaited(hit("strange", "whip", FOE, 2), BRUCE).isEmpty());
		assertEquals("", act(hit(BRUCE, "smash", FOE, 3)));
		assertEquals("vice", act(hit(TONY, "smash", FOE, 4)), "somebody else may");
	}

	@Test
	void restsForThoseTwoOnly() {
		act(hit("strange", "whip", FOE, 0));
		assertEquals("vice", act(hit(BRUCE, "smash", FOE, 1)));
		act(hit("strange", "whip", OTHER, 390));
		assertEquals("", act(hit(BRUCE, "smash", OTHER, 400)));
		assertEquals("vice", act(hit(TONY, "smash", OTHER, 400)), "another pair does not wait");
		act(hit("strange", "whip", OTHER, 400));
		assertEquals("vice", act(hit(BRUCE, "smash", OTHER, 401)), "twenty seconds later");
		assertTrue(tracker.isResting("vice", BRUCE, "strange", 500), "whichever way they are named");
		assertFalse(tracker.isResting("thunder", BRUCE, "strange", 500), "another combo does not wait");
		tracker.forget(BRUCE);
		assertTrue(tracker.isResting("vice", BRUCE, "strange", 500), "leaving does not help");
	}

	@Test
	void theMostPreciseWins() {
		// The third blow on the same one, and the one that binds: both would do.
		act(hit("strange", "whip", FOE, 0));
		act(hit("strange", "bolt", FOE, 5));
		assertEquals("vice", act(hit(BRUCE, "smash", FOE, 10)));
		// Charged by the lightning, and shooting at a shield: the shield wins, the charge stays.
		act(deed(THOR, LANDS, "lightning", TONY, 0, 1000));
		Deed guard = deed(STEVE, STANDS, "guard", null, 0, 1010);
		assertEquals("fan", tracker.act(List.of(deed(TONY, CAST, "repulsor", null, 0, 1010), hit(TONY, "repulsor", STEVE, 1010)), List.of(guard), m -> true).orElseThrow().combo().id());
		assertEquals("overcharge", act(deed(TONY, CAST, "repulsor", null, 0, 1020)));
	}

	@Test
	void oneThatMakesNoSenseGivesWay() {
		act(hit("strange", "whip", FOE, 0));
		act(hit("strange", "bolt", FOE, 5));
		Optional<Match> match = tracker.act(List.of(hit(BRUCE, "smash", FOE, 10)), List.of(), m -> !m.combo().id().equals("vice"));
		assertEquals("assault", match.orElseThrow().combo().id());
		assertFalse(tracker.isResting("vice", BRUCE, "strange", 11));
	}

	@Test
	void theThirdBlowOfTwoPlayers() {
		assertEquals("", act(hit(TONY, "repulsor", FOE, 0)));
		assertEquals("", act(hit(THOR, "throw", FOE, 10)));
		assertEquals("assault", act(hit(TONY, "repulsor", FOE, 40)));
		assertEquals("", act(hit(TONY, "repulsor", OTHER, 1000)));
		assertEquals("", act(hit(THOR, "throw", OTHER, 1010)));
		assertEquals("", act(hit(TONY, "repulsor", OTHER, 1041)), "the first is too old");
	}

	@Test
	void sixMissilesAreOneBlow() {
		act(hit(THOR, "throw", FOE, 0));
		for (int i = 0; i < 6; i++) assertEquals("", tracker.act(List.of(new Deed(TONY, HIT, "missiles", FOE, "earth", 0, 64, 0, 5 + i, 1000)), List.of(), m -> true).map(m -> m.combo().id()).orElse(""));
		assertEquals("assault", act(hit(TONY, "repulsor", FOE, 12)));
	}

	@Test
	void threePlayersAreNoPair() {
		act(hit(TONY, "repulsor", FOE, 0));
		act(hit(THOR, "throw", FOE, 1));
		assertEquals("", act(hit(STEVE, "throw", FOE, 2)));
		assertEquals("assault", act(hit(THOR, "throw", FOE, 3)));
	}

	@Test
	void whatMadeAComboPreparesNoOther() {
		act(hit("strange", "whip", FOE, 0));
		act(hit(BRUCE, "punch", FOE, 1));
		assertEquals("vice", act(hit(BRUCE, "smash", FOE, 2)));
		assertEquals("", act(hit("strange", "bolt", FOE, 3)), "their blows are spent, the one that made it too");
		assertEquals("", act(hit(BRUCE, "punch", FOE, 4)));
		assertEquals("assault", act(hit("strange", "bolt", FOE, 5)));
	}

	@Test
	void severalBoundAtOnceAreAllCaught() {
		tracker.act(List.of(hit("strange", "whip", FOE, 0), hit("strange", "whip", OTHER, 0)), List.of(), m -> true);
		Match match = tracker.act(List.of(hit(BRUCE, "smash", FOE, 9), hit(BRUCE, "smash", "a third", 9), hit(BRUCE, "smash", OTHER, 9)), List.of(), m -> true).orElseThrow();
		assertEquals(List.of(FOE, OTHER), match.targets());
	}

	@Test
	void whatStandsIsOnlyTrueWhenAsked() {
		Deed guard = deed(STEVE, STANDS, "guard", null, 0, 5);
		assertEquals("fan", tracker.complete(List.of(hit(TONY, "repulsor", STEVE, 5)), List.of(guard), m -> true).orElseThrow().combo().id());
		assertEquals("", act(hit(THOR, "repulsor", STEVE, 6)), "he lowered it");
	}

	@Test
	void saysWhoCouldCompleteIt() {
		Deed struck = deed(THOR, LANDS, "lightning", TONY, 0, 0);
		act(struck);
		assertEquals(List.of("overcharge", "thunder"), tracker.awaited(struck, TONY).stream().map(TeamCombo::id).toList());
		assertEquals(List.of("thunder"), tracker.awaited(struck, BRUCE).stream().map(TeamCombo::id).toList(), "it is not him who was charged");
		assertEquals("overcharge", act(deed(TONY, CAST, "unibeam", null, 0, 1)));
		assertEquals(List.of("thunder"), tracker.awaited(deed(THOR, LANDS, "lightning", TONY, 0, 2), TONY).stream().map(TeamCombo::id).toList(), "it rests");

		Deed first = hit(TONY, "repulsor", FOE, 100), second = hit(TONY, "repulsor", FOE, 110);
		act(first);
		assertTrue(tracker.awaited(first, STEVE).isEmpty());
		act(second);
		assertEquals(List.of("assault"), tracker.awaited(second, STEVE).stream().map(TeamCombo::id).toList());
	}

	@Test
	void twoOfTheSameNameAreRefused() {
		assertThrows(IllegalStateException.class, () -> tracker.register(new Volley("vice", 3, 40)));
	}

	/** A web holds somebody, a blow is kept, a shoulder is left: neither casts nor hits. */
	@Test
	void whatIsNeitherACastNorABlowPreparesToo() {
		tracker.register(new Relay("charged_web", Step.of(BINDS, "web"), Step.of(LANDS, "lightning", "hammer"), Link.NEAR, 24, 60));
		tracker.register(new Relay("given_back", Step.of(FEEDS, "melee", "repulsor"), Step.of(CAST, "burst"), Link.TO_SECOND));
		tracker.register(new Relay("passenger", Step.of(CARRIES, "hover"), Step.of(LANDS, "landing"), Link.TO_SECOND, 0, 200));

		act(deed("peter", BINDS, "web", FOE, 0, 0));
		assertEquals("charged_web", act(deed(THOR, LANDS, "hammer", null, 3, 60)));
		act(deed("peter", BINDS, "web", FOE, 0, 1000));
		assertEquals("", act(hit(THOR, "hammer", FOE, 1010)), "a hammer that was not spun first says nothing of the kind");

		act(deed(STEVE, FEEDS, "melee", "tchalla", 0, 0));
		assertEquals("", act(deed("another panther", CAST, "burst", null, 0, 5)), "it was not given to them");
		assertEquals("given_back", act(deed("tchalla", CAST, "burst", null, 0, 60)));

		act(deed(TONY, CARRIES, "hover", "scott", 0, 0));
		assertEquals("passenger", act(deed("scott", LANDS, "landing", null, 40, 200)), "however far he falls");
		act(deed("wanda", CARRIES, "hover", "scott", 0, 1000));
		assertEquals("", act(deed("scott", LANDS, "landing", null, 0, 1201)));
	}

	/** The spells one sorcerer weaves alone have a memory of their own. */
	@Test
	void theCombosOfTheMysticArtsAreLeftAlone() {
		AbilityId whip = AbilityId.mcu("eldritch_whip"), bolt = AbilityId.mcu("eldritch_bolt"), bands = AbilityId.mcu("crimson_bands");
		ComboTracker spells = new ComboTracker();
		spells.register(new AbilityCombo(List.of(whip, whip, bolt), 30, bands));
		assertTrue(spells.cast("strange", whip, 0).isEmpty());
		act(hit("strange", "whip", FOE, 0));
		assertEquals("vice", act(hit(BRUCE, "smash", FOE, 5)));
		assertTrue(spells.cast("strange", whip, 10).isEmpty());
		act(hit("strange", "whip", FOE, 10));
		assertEquals(Optional.of(bands), spells.cast("strange", bolt, 20), "somebody else's combo in the middle does not cut it");
	}
}
