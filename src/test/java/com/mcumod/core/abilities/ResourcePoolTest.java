package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ResourcePoolTest {

	@Test
	void defaultPoolHasManaRegisteredButDisabled() {
		ResourcePool pool = ResourcePool.createDefault();
		assertTrue(pool.isEnabled(ResourceType.ARC_ENERGY));
		assertTrue(pool.isEnabled(ResourceType.STAMINA));
		assertTrue(pool.isEnabled(ResourceType.OVERHEAT));
		assertFalse(pool.isEnabled(ResourceType.MYSTIC_MANA));
		assertTrue(pool.values().containsKey("mystic_mana"));
		assertFalse(pool.canAfford(ResourceType.MYSTIC_MANA, 1f));
	}

	@Test
	void valuesAreClampedAndImmutable() {
		ResourcePool a = ResourcePool.createDefault();
		ResourcePool b = a.add(ResourceType.ARC_ENERGY, -5000f);
		assertEquals(0f, b.get(ResourceType.ARC_ENERGY));
		assertEquals(ResourceType.ARC_ENERGY.max(), a.get(ResourceType.ARC_ENERGY));
		assertEquals(ResourceType.OVERHEAT.max(), a.add(ResourceType.OVERHEAT, 9999f).get(ResourceType.OVERHEAT));
	}

	@Test
	void tickRegeneratesEnabledAndDissipatesHeat() {
		ResourcePool pool = ResourcePool.createDefault()
				.with(ResourceType.ARC_ENERGY, 0f)
				.with(ResourceType.OVERHEAT, 10f)
				.with(ResourceType.MYSTIC_MANA, 0f)
				.tick();
		assertEquals(ResourceType.ARC_ENERGY.regenPerTick(), pool.get(ResourceType.ARC_ENERGY), 1e-6);
		assertEquals(10f + ResourceType.OVERHEAT.regenPerTick(), pool.get(ResourceType.OVERHEAT), 1e-6);
		assertEquals(0f, pool.get(ResourceType.MYSTIC_MANA), "disabled gauge must not regen");
	}

	@Test
	void tickReturnsSameInstanceWhenIdle() {
		ResourcePool full = ResourcePool.createDefault();
		assertSame(full, full.tick(), "no change -> no new instance -> no network sync");
	}

	@Test
	void unknownIdsFromNewerPhasesSurvive() {
		ResourcePool pool = new ResourcePool(Map.of("future_gauge", 42f), Set.of("future_gauge"));
		ResourcePool after = pool.add(ResourceType.ARC_ENERGY, 1f).tick();
		assertEquals(42f, after.values().get("future_gauge"));
	}
}
