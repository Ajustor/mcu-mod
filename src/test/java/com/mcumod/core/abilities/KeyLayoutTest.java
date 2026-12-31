package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.KeyAssignment;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A suit puts A, B and C on the first three keys; SKILL is learned, and on none by itself. */
class KeyLayoutTest {

	private static final AbilityId A = AbilityId.mcu("a"), B = AbilityId.mcu("b"), C = AbilityId.mcu("c"), SKILL = AbilityId.mcu("skill");

	private final Map<ActionSlot, AbilityId> suit = new java.util.EnumMap<>(ActionSlot.class);
	private final Set<AbilityId> broken = new HashSet<>();
	private InputRouter router;
	private AbilityCaster caster;
	private HeroProgress progress = HeroProgress.NEW;

	@BeforeEach
	void setUp() {
		suit.putAll(Map.of(ActionSlot.PRIMARY, A, ActionSlot.SECONDARY, B, ActionSlot.UTILITY, C));
		AbilityRegistry registry = new AbilityRegistry();
		for (AbilityId id : Set.of(A, B, C, SKILL)) {
			registry.register(new Ability() {
				@Override public AbilityId id() { return id; }
				@Override public AbilityCost cost() { return new AbilityCost(null, 0f, 0f, 0); }
				@Override public boolean checkPrerequisites(AbilityContext ctx) { return !broken.contains(id); }
				@Override public boolean execute(AbilityContext ctx) { return true; }
			});
		}
		router = new InputRouter(registry);
		router.register(0, (c, slot) -> Optional.ofNullable(suit.get(slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.SUIT, 1)));
		// Only the player's choices matter here.
		caster = (AbilityCaster) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{AbilityCaster.class}, (proxy, method, args) -> {
			if (method.getName().equals("isCrouching")) return false;
			if (!method.getName().equals("assigned")) throw new UnsupportedOperationException(method.getName());
			String id = progress.assigned((ActionSlot) args[0]);
			return id.isEmpty() ? Optional.empty() : Optional.of(AbilityId.parse(id));
		});
	}

	private void put(ActionSlot slot, AbilityId ability) {
		progress = KeyAssignment.put(router, caster, progress, slot, ability);
	}

	/** Keys 1 to 4, "-" for nothing. */
	private String keys() {
		StringBuilder out = new StringBuilder();
		for (ActionSlot slot : new ActionSlot[]{ActionSlot.PRIMARY, ActionSlot.SECONDARY, ActionSlot.UTILITY, ActionSlot.ULTIMATE}) {
			out.append(router.resolve(caster, slot).map(g -> g.ability().path()).orElse("-")).append(' ');
		}
		return out.toString().trim();
	}

	@Test
	void twoSuitWeaponsAreExchanged() {
		put(ActionSlot.PRIMARY, B);
		assertEquals("b a c -", keys());
		put(ActionSlot.PRIMARY, C);
		assertEquals("c a b -", keys());
		assertEquals(Set.of(), router.withoutKey(caster));
	}

	@Test
	void movedToAnEmptyKeyItLeavesItsOwn() {
		put(ActionSlot.ULTIMATE, A);
		assertEquals("- b c a", keys());
		put(ActionSlot.PRIMARY, A);
		assertEquals("a b c -", keys());
		assertEquals(HeroProgress.NEW, progress);
	}

	@Test
	void aSkillTakesAKeyAndWhatItReplacedIsNotLost() {
		put(ActionSlot.PRIMARY, SKILL);
		assertEquals("skill b c -", keys());
		assertEquals(Set.of(A), router.withoutKey(caster));
		put(ActionSlot.ULTIMATE, A);
		assertEquals("skill b c a", keys());
		put(ActionSlot.ULTIMATE, SKILL);
		assertEquals("a b c skill", keys());
	}

	@Test
	void aChoiceThatCannotWorkLeavesTheKeyToTheSuit() {
		put(ActionSlot.PRIMARY, SKILL);
		broken.add(SKILL);
		assertEquals("a b c -", keys());
		broken.clear();
		assertEquals("skill b c -", keys());
	}

	@Test
	void anotherSuitKeepsTheChoices() {
		put(ActionSlot.PRIMARY, B);
		suit.clear();
		suit.put(ActionSlot.SECONDARY, C);
		broken.add(B);
		assertEquals("- c - -", keys());
	}

	/** An ability that is on no key any more: what is there instead takes its place. */
	private void replace(AbilityId old, AbilityId now) {
		progress = KeyAssignment.replace(router, caster, progress, old, now);
	}

	@Test
	void aKeyIsKeptForWhatReplacesItsAbility() {
		AbilityId old = AbilityId.mcu("old");
		progress = progress.assign(ActionSlot.SLOT_5, old.toString());
		replace(old, SKILL);
		assertEquals(SKILL.toString(), progress.assigned(ActionSlot.SLOT_5));
		HeroProgress once = progress;
		replace(old, SKILL);
		assertEquals(once, progress, "nothing more the second time");
	}

	@Test
	void theKeyThatAlreadyHasItFollowsTheEquipmentAgain() {
		AbilityId old = AbilityId.mcu("old");
		progress = progress.assign(ActionSlot.UTILITY, old.toString());
		replace(old, C);
		assertEquals("", progress.assigned(ActionSlot.UTILITY));
		assertEquals("a b c -", keys());
	}

	@Test
	void nothingIsOnTwoKeysBecauseOfThat() {
		AbilityId old = AbilityId.mcu("old");
		progress = progress.assign(ActionSlot.ULTIMATE, SKILL.toString()).assign(ActionSlot.PRIMARY, old.toString());
		replace(old, SKILL);
		assertEquals("", progress.assigned(ActionSlot.PRIMARY));
		assertEquals(SKILL.toString(), progress.assigned(ActionSlot.ULTIMATE));
	}
}
