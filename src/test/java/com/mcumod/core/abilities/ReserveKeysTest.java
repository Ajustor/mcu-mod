package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.KeyAssignment;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Six keys, and two more places where things are offered: letters are weapons, words what the player learnt. */
class ReserveKeysTest {

	private static final ActionSlot R = ActionSlot.PRIMARY, G = ActionSlot.SECONDARY, V = ActionSlot.UTILITY, Z = ActionSlot.ULTIMATE, B = ActionSlot.SLOT_5, H = ActionSlot.SLOT_6,
			SEVEN = ActionSlot.SLOT_7, EIGHT = ActionSlot.SLOT_8;

	private final Map<ActionSlot, AbilityId> suit = new EnumMap<>(ActionSlot.class), powers = new EnumMap<>(ActionSlot.class), crouched = new EnumMap<>(ActionSlot.class);
	private final Set<AbilityId> broken = new HashSet<>();
	private final Set<ActionSlot> claimed = new HashSet<>();
	private InputRouter router;
	private boolean crouching;
	private HeroProgress progress = HeroProgress.NEW;
	private final AbilityCaster caster = new CastPipelineTest.FakeCaster() {
		@Override public boolean isCrouching() { return crouching; }
		@Override public Optional<AbilityId> assigned(ActionSlot slot) {
			String id = progress.assigned(slot);
			return id.isEmpty() ? Optional.empty() : Optional.of(AbilityId.parse(id));
		}
	};

	private static AbilityId id(String name) {
		return AbilityId.mcu(name);
	}

	@BeforeEach
	void setUp() {
		AbilityRegistry registry = new AbilityRegistry();
		for (String name : List.of("r", "g", "v", "z", "b", "h", "s6", "s7", "s8", "t6", "t7", "skill", "second", "web", "grenade", "drone")) {
			registry.register(new Ability() {
				@Override public AbilityId id() { return ReserveKeysTest.id(name); }
				@Override public AbilityCost cost() { return new AbilityCost(null, 0f, 0f, 0); }
				@Override public boolean checkPrerequisites(AbilityContext ctx) { return !broken.contains(id()); }
				@Override public boolean execute(AbilityContext ctx) { return true; }
			});
		}
		router = new InputRouter(registry);
		router.register(100, (c, slot) -> Optional.ofNullable(suit.get(slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.SUIT, 1)));
		router.register(50, (c, slot) -> Optional.ofNullable(powers.get(slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		router.registerCrouched(101, (c, slot) -> Optional.ofNullable(crouched.get(slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		router.claim((c, slot) -> claimed.contains(slot));
		router.takeTurns(List.of(id("web"), id("grenade"), id("drone")));
	}

	private void wears(Object... placed) {
		suit.clear();
		for (int i = 0; i < placed.length; i += 2) suit.put((ActionSlot) placed[i], id((String) placed[i + 1]));
	}

	private void put(ActionSlot slot, String ability) {
		progress = KeyAssignment.put(router, caster, progress, slot, id(ability));
		for (ActionSlot place : ActionSlot.reserve()) assertEquals("", progress.assigned(place), "nothing is ever put there");
	}

	/** R G V Z B H. */
	private String keys() {
		List<String> out = new ArrayList<>();
		for (ActionSlot slot : ActionSlot.keys()) out.add(router.resolve(caster, slot).map(grant -> grant.ability().path()).orElse("-"));
		return String.join(" ", out);
	}

	private List<String> left() {
		return router.withoutKey(caster).stream().map(AbilityId::path).toList();
	}

	@Test
	void sixKeysAndNothingToPressBeyond() {
		wears(SEVEN, "s7");
		assertEquals(List.of(R, G, V, Z, B, H), ActionSlot.keys());
		for (ActionSlot place : ActionSlot.reserve()) {
			assertFalse(place.isKey());
			assertTrue(router.resolve(caster, place).isEmpty());
			assertEquals(HeroProgress.NEW, KeyAssignment.put(router, caster, HeroProgress.NEW, place, id("s7")));
		}
	}

	@Test
	void whatIsInReserveTakesTheFreeKeys() {
		wears(EIGHT, "s8");
		assertEquals("- - - - s8 -", keys(), "somebody alone finds it without opening anything");
		wears(R, "r", G, "g", V, "v", Z, "z", H, "h", SEVEN, "s7");
		assertEquals("r g v z s7 h", keys());
		wears(R, "r", G, "g", V, "v", Z, "z", B, "b", SEVEN, "s7");
		assertEquals("r g v z b s7", keys(), "the sixth like the others");
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", SEVEN, "s7", EIGHT, "s8");
		assertEquals("r g s7 z b h", keys());
		assertEquals(List.of("s8"), left(), "told, not lost");
	}

	@Test
	void whatIsHiddenInReserveIsThereToo() {
		wears(SEVEN, "s7");
		powers.putAll(Map.of(SEVEN, id("t7"), EIGHT, id("t6")));
		assertEquals("- - t7 - s7 t6", keys(), "first what each place shows, then what was hidden");
		wears(R, "r", G, "g", V, "v", Z, "z", H, "h", SEVEN, "s7");
		assertEquals(List.of("t6", "t7"), left());
		put(G, "t6");
		put(R, "s7");
		assertEquals("t6", router.resolve(caster, G).orElseThrow().ability().path());
		assertEquals("s7", router.resolve(caster, R).orElseThrow().ability().path());
	}

	@Test
	void theKeysStayStill() {
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", SEVEN, "s7", EIGHT, "s8");
		put(Z, "s8");
		String before = keys();
		assertEquals("r g s7 s8 b h", before);
		for (String name : List.of("r", "s7", "s8", "z")) broken.add(id(name)); // in the air, under water, out of its hands
		assertEquals(before, keys());
		crouching = true;
		assertEquals(before, keys());
	}

	@Test
	void aClaimedKeyWaitsForWhatComesBack() {
		claimed.addAll(Set.of(B, H, V));
		wears(SEVEN, "s7");
		assertEquals("- - - s7 - -", keys());
		put(B, "s7");
		assertEquals("- - - - s7 -", keys(), "but the player does as they like");
	}

	@Test
	void theyAreExchangedWithTheKeys() {
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", SEVEN, "s7", EIGHT, "s8");
		assertEquals("r g s7 z b h", keys());
		put(Z, "s7");
		assertEquals("r g z s7 b h", keys());
		put(Z, "z");
		assertEquals("r g s7 z b h", keys());
		put(R, "s8");
		assertEquals("s8 g s7 z b h", keys());
		assertEquals(List.of("r"), left());
		progress = progress.assign(R, "");
		assertEquals("r g s7 z b h", keys());
	}

	@Test
	void aKeyGivenToAWeaponFallsBackInAnotherSuit() {
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", SEVEN, "s7", EIGHT, "s8");
		put(V, "s8");
		put(Z, "s7");
		assertEquals("r g s8 s7 b h", keys());
		broken.addAll(Set.of(id("s7"), id("s8")));
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", EIGHT, "s6");
		assertEquals("r g s6 z b h", keys(), "neither of them stays dead");
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h");
		assertEquals("r g - z b h", keys());
	}

	@Test
	void crouchingFollowsTheAbilityItDoubles() {
		wears(R, "r", G, "g", Z, "z", B, "b", H, "h", SEVEN, "s7", EIGHT, "s8");
		crouched.put(SEVEN, id("second"));
		crouching = true;
		assertEquals("r g second z b h", keys());
		put(R, "s7");
		assertEquals("second g r z b h", keys());
		put(R, "s8");
		assertEquals(List.of("s8", "g"), List.of(keys().split(" ")).subList(0, 2));
		put(Z, "second");
		assertEquals("second", router.resolve(caster, Z).orElseThrow().ability().path(), "or has a key of its own");
		crouching = false;
		assertEquals("second", router.resolve(caster, Z).orElseThrow().ability().path());
	}

	@Test
	void whatOnlyCrouchingGivesIsToldWhenItsKeyIsGone() {
		wears(R, "r", G, "g", V, "v", Z, "z", B, "b", H, "h", EIGHT, "s8");
		crouched.put(EIGHT, id("second"));
		assertEquals(List.of("s8", "second"), left());
		assertTrue(router.offers(caster).contains(id("second")));
		put(V, "s8");
		assertFalse(left().contains("second"));
		assertEquals("second", router.crouching(caster, V).orElseThrow().ability().path());
	}

	@Test
	void crouchingAloneOnAKeyKeepsIt() {
		wears(SEVEN, "s7");
		claimed.addAll(Set.of(R, G, V, B, H));
		crouched.put(Z, id("second"));
		assertEquals("- - - s7 - -", keys());
		crouching = true;
		assertEquals("- - - second - -", keys());
	}

	@Test
	void whatIsHeldGoesBeforeCrouching() {
		wears(Z, "z");
		crouched.put(Z, id("second"));
		router.register(210, (c, slot) -> slot == Z ? Optional.of(new AbilityProvider.Grant(id("skill"), AbilitySource.RELIC, 1)) : Optional.empty());
		crouching = true;
		assertEquals("skill", router.resolve(caster, Z).orElseThrow().ability().path());
	}

	/** The gadgets of Spider-Man: one key uses whichever is chosen. */
	@Test
	void theKeyFollowsThoseThatTakeTurns() {
		wears(R, "r", G, "g", V, "v", Z, "z", H, "h", SEVEN, "grenade");
		put(Z, "grenade");
		assertEquals("r g v grenade z h", keys());
		broken.addAll(Set.of(id("grenade"), id("web")));
		suit.put(SEVEN, id("drone"));
		assertEquals("r g v drone z h", keys());
		put(R, "drone");
		assertEquals("drone g v r z h".split(" ")[0], keys().split(" ")[0]);
		assertEquals(1, progress.loadout().stream().filter(one -> one.equals(id("web").toString())).count(), "one key, not two");
		suit.put(SEVEN, id("grenade"));
		assertEquals("grenade", keys().split(" ")[0]);
	}

	// ------------------------------------------------------------------------------------------------ saves from when there were eight

	private KeyAssignment.Moved move(ActionSlot... used) {
		KeyAssignment.Moved moved = KeyAssignment.moveFromReserve(router, caster, progress, List.of(used)::contains);
		progress = moved.progress();
		return moved;
	}

	@Test
	void whatWasOnTheLastTwoFindsAFreeKey() {
		wears(R, "r", Z, "z", H, "h");
		progress = progress.assign(EIGHT, id("skill").toString()).assign(SEVEN, id("s7").toString()).assign(B, id("b").toString());
		KeyAssignment.Moved moved = move();
		assertEquals(List.of(), moved.left());
		assertEquals(id("s7").toString(), progress.assigned(V));
		assertEquals(id("skill").toString(), progress.assigned(G));
		for (ActionSlot place : ActionSlot.reserve()) assertEquals("", progress.assigned(place));
		assertEquals(progress, move().progress(), "once");
	}

	@Test
	void orNoneRatherThanHideAnything() {
		wears(R, "r", Z, "z", H, "h");
		claimed.add(G);
		progress = progress.assign(EIGHT, id("skill").toString()).assign(SEVEN, id("s7").toString()).assign(B, id("b").toString());
		assertEquals(List.of(id("s7"), id("skill")), move(V).left());
		assertEquals(List.of(), move(V).left(), "told once");
		assertEquals(HeroProgress.NEW.assign(B, id("b").toString()), progress);
	}

	@Test
	void anOldSaveWithoutChoicesIsLeftAlone() {
		progress = new HeroProgress(Map.of("thor", 40), Map.of("x", 1), List.of());
		KeyAssignment.Moved moved = move();
		assertEquals(new HeroProgress(Map.of("thor", 40), Map.of("x", 1), List.of()), moved.progress());
		assertEquals(List.of(), moved.left());
	}

	/** From when there were eight, or five: it was told to go elsewhere, or is where it always was. */
	@Test
	void whatIsOnTheSixthStaysThere() {
		wears(R, "r");
		progress = progress.assign(H, id("skill").toString());
		assertEquals(List.of(), move().left());
		assertEquals("r - - - - skill", keys());
	}
}
