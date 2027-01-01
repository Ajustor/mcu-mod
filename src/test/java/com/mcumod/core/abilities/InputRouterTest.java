package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.KeyAssignment;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** HERO is what the player put on the first key, SUIT what they wear puts on the second, SECOND what crouching makes of it; TAKEN takes all the keys. */
class InputRouterTest {

	private static final AbilityId HERO = AbilityId.mcu("hero"), SUIT = AbilityId.mcu("suit"), SECOND = AbilityId.mcu("second"), TAKEN = AbilityId.mcu("taken");

	private InputRouter router;
	private boolean taken, crouches;
	private HeroProgress progress = HeroProgress.NEW;

	private final AbilityCaster caster = new AbilityCaster() {
		@Override public ResourcePool resources() { throw new UnsupportedOperationException(); }
		@Override public void setResources(ResourcePool pool) { throw new UnsupportedOperationException(); }
		@Override public CooldownTracker cooldowns() { throw new UnsupportedOperationException(); }
		@Override public void setCooldowns(CooldownTracker cooldowns) { throw new UnsupportedOperationException(); }
		@Override public long gameTime() { return 0; }
		@Override public void emitCastEvent(AbilityId ability, ActionSlot slot) { }
		@Override public boolean isCrouching() { return crouches; }
		@Override public <T> Optional<T> handle(Class<T> type) { return Optional.empty(); }
		@Override public Optional<AbilityId> assigned(ActionSlot slot) {
			String id = progress.assigned(slot);
			return id.isEmpty() ? Optional.empty() : Optional.of(AbilityId.parse(id));
		}
	};

	@BeforeEach
	void setUp() {
		AbilityRegistry registry = new AbilityRegistry();
		for (AbilityId id : List.of(HERO, SUIT, SECOND, TAKEN)) {
			registry.register(new Ability() {
				@Override public AbilityId id() { return id; }
				@Override public AbilityCost cost() { return AbilityCost.FREE; }
				@Override public boolean execute(AbilityContext ctx) { return true; }
			});
		}
		router = new InputRouter(registry);
		router.register(0, (c, slot) -> grant(slot == ActionSlot.SECONDARY ? SUIT : null));
		router.registerCrouched(10, (c, slot) -> grant(slot == ActionSlot.SECONDARY ? SECOND : null));
		router.takeOver(c -> taken, (c, slot) -> grant(slot == ActionSlot.SLOT_6 ? null : TAKEN));
		progress = HeroProgress.NEW.assign(ActionSlot.PRIMARY, HERO.toString());
	}

	private static Optional<AbilityProvider.Grant> grant(AbilityId id) {
		return Optional.ofNullable(id).map(one -> new AbilityProvider.Grant(one, AbilitySource.INNATE, 1));
	}

	private List<Optional<AbilityId>> pressed() {
		return ActionSlot.keys().stream().map(slot -> router.resolve(caster, slot).map(AbilityProvider.Grant::ability)).toList();
	}

	/** The sixth key as well, though nothing is done with it: what the player has there does not come through. */
	private void onlyTaken() {
		progress = progress.assign(ActionSlot.SLOT_6, SUIT.toString());
		Optional<AbilityId> it = Optional.of(TAKEN);
		assertEquals(List.of(it, it, it, it, it, Optional.empty()), pressed());
	}

	@Test
	void takingOverGoesBeforeWhatThePlayerChoseAndWears() {
		taken = true;
		onlyTaken();
	}

	@Test
	void crouchingDoesNotGetAroundIt() {
		crouches = true;
		assertEquals(Optional.of(SECOND), pressed().get(1));
		taken = true;
		onlyTaken();
	}

	@Test
	void theKeysOfTheHeroAreStillThereUnderneath() {
		taken = true;
		assertEquals(HERO, router.standing(caster, ActionSlot.PRIMARY).orElseThrow().ability());
		assertEquals(Optional.of(HERO), router.chosen(caster, ActionSlot.PRIMARY));
		assertEquals(SECOND, router.crouching(caster, ActionSlot.SECONDARY).orElseThrow().ability());
		assertFalse(router.offers(caster).contains(TAKEN));
		assertFalse(router.withoutKey(caster).contains(TAKEN));
	}

	@Test
	void nothingIsLeftOfItAfterwards() {
		List<Optional<AbilityId>> before = pressed();
		taken = true;
		pressed();
		taken = false;
		assertEquals(before, pressed());
	}

	@Test
	void choosingKeysMeanwhileIsTheSameAsBefore() {
		HeroProgress calm = KeyAssignment.put(router, caster, progress, ActionSlot.PRIMARY, SUIT);
		taken = true;
		assertEquals(calm, KeyAssignment.put(router, caster, progress, ActionSlot.PRIMARY, SUIT));
	}

	@Test
	void aPlaceInReserveIsNotAKey() {
		taken = true;
		assertTrue(router.resolve(caster, ActionSlot.SLOT_6).isEmpty());
	}
}
