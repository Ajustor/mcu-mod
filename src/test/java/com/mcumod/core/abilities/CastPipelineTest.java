package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CastPipelineTest {

	static class FakeCaster implements AbilityCaster {
		ResourcePool pool = ResourcePool.createDefault();
		CooldownTracker cooldowns = CooldownTracker.EMPTY;
		long time = 100;
		final List<AbilityId> events = new ArrayList<>();

		@Override public ResourcePool resources() { return pool; }
		@Override public void setResources(ResourcePool p) { pool = p; }
		@Override public CooldownTracker cooldowns() { return cooldowns; }
		@Override public void setCooldowns(CooldownTracker c) { cooldowns = c; }
		@Override public long gameTime() { return time; }
		@Override public void emitCastEvent(AbilityId a, ActionSlot s) { events.add(a); }
		@Override public <T> Optional<T> handle(Class<T> type) { return Optional.empty(); }
	}

	static final AbilityId SHOT = AbilityId.mcu("test_shot");
	static final AbilityCost COST = new AbilityCost(ResourceType.ARC_ENERGY, 100f, 30f, 10);

	FakeCaster caster;
	CastPipeline pipeline;
	boolean executeResult;
	int executions;
	boolean endsPrevious;

	@BeforeEach
	void setUp() {
		executeResult = true;
		executions = 0;
		endsPrevious = false;
		AbilityRegistry registry = new AbilityRegistry();
		registry.register(new Ability() {
			@Override public AbilityId id() { return SHOT; }
			@Override public AbilityCost cost() { return COST; }
			@Override public boolean endPrevious(AbilityContext ctx) { return endsPrevious; }
			@Override public boolean execute(AbilityContext ctx) { executions++; return executeResult; }
		});
		InputRouter router = new InputRouter(registry);
		router.register(0, (c, slot) -> slot == ActionSlot.PRIMARY
				? Optional.of(new AbilityProvider.Grant(SHOT, AbilitySource.SUIT, 1)) : Optional.empty());
		pipeline = new CastPipeline(registry, router);
		caster = new FakeCaster();
	}

	@Test
	void endingWhatWasStartedIsFreeEvenWithNothingLeft() {
		endsPrevious = true;
		caster.pool = caster.pool.add(ResourceType.ARC_ENERGY, -100000f);
		caster.cooldowns = caster.cooldowns.start(SHOT.toString(), caster.time, 50);
		ResourcePool before = caster.pool;
		assertEquals(CastResult.SUCCESS, pipeline.castSlot(caster, ActionSlot.PRIMARY));
		assertEquals(before, caster.pool);
		assertEquals(0, executions);
	}

	@Test
	void successConsumesHeatsCoolsAndEmits() {
		assertEquals(CastResult.SUCCESS, pipeline.castSlot(caster, ActionSlot.PRIMARY));
		assertEquals(900f, caster.pool.get(ResourceType.ARC_ENERGY));
		assertEquals(30f, caster.pool.get(ResourceType.OVERHEAT));
		assertEquals(List.of(SHOT), caster.events);
		assertEquals(10, caster.cooldowns.remaining(SHOT.toString(), caster.time));
	}

	@Test
	void cooldownBlocksUntilExpired() {
		pipeline.castSlot(caster, ActionSlot.PRIMARY);
		assertEquals(CastResult.ON_COOLDOWN, pipeline.castSlot(caster, ActionSlot.PRIMARY));
		caster.time += 10;
		assertEquals(CastResult.SUCCESS, pipeline.castSlot(caster, ActionSlot.PRIMARY));
	}

	@Test
	void notEnoughEnergyDoesNotExecute() {
		caster.pool = caster.pool.with(ResourceType.ARC_ENERGY, 50f);
		assertEquals(CastResult.NOT_ENOUGH_RESOURCE, pipeline.castSlot(caster, ActionSlot.PRIMARY));
		assertEquals(0, executions);
	}

	@Test
	void overheatBlocks() {
		caster.pool = caster.pool.with(ResourceType.OVERHEAT, ResourceType.OVERHEAT.max());
		assertEquals(CastResult.OVERHEATED, pipeline.castSlot(caster, ActionSlot.PRIMARY));
	}

	@Test
	void failedExecutionCostsNothing() {
		executeResult = false;
		assertEquals(CastResult.EXECUTION_FAILED, pipeline.castSlot(caster, ActionSlot.PRIMARY));
		assertEquals(ResourceType.ARC_ENERGY.max(), caster.pool.get(ResourceType.ARC_ENERGY));
		assertTrue(caster.cooldowns.isReady(SHOT.toString(), caster.time));
		assertTrue(caster.events.isEmpty());
	}

	@Test
	void unmappedSlotIsUnknown() {
		assertEquals(CastResult.UNKNOWN_ABILITY, pipeline.castSlot(caster, ActionSlot.ULTIMATE));
	}

	/** Practice skips part of the preparation, and the effect then lasts exactly as long as anybody's. */
	@Test
	void practiceShortensThePreparationOnly() {
		assertArrayEquals(new int[] {20, 30}, chargedAndEffect(0f));
		assertArrayEquals(new int[] {10, 30}, chargedAndEffect(0.5f));
	}

	private int[] chargedAndEffect(float skipped) {
		int[] ticks = new int[2];
		AbilityRegistry registry = new AbilityRegistry();
		AbilityId spell = AbilityId.mcu("test_spell");
		registry.register(new ChanneledAbility() {
			@Override public AbilityId id() { return spell; }
			@Override public AbilityCost cost() { return AbilityCost.free(0); }
			@Override public AbilityCost upkeep() { return AbilityCost.free(0); }
			@Override public int chargeTicks() { return 20; }
			@Override public int maxTicks() { return 50; }
			@Override public boolean channelTick(AbilityContext ctx, int elapsed) {
				ticks[elapsed <= 20 ? 0 : 1]++;
				return true;
			}
		});
		InputRouter router = new InputRouter(registry);
		router.register(0, (c, slot) -> Optional.of(new AbilityProvider.Grant(spell, AbilitySource.SPELL, 1)));
		CastPipeline p = new CastPipeline(registry, router);
		FakeCaster practised = new FakeCaster() {
			@Override public float chargeSkipped(Ability ability) { return skipped; }
		};
		p.castSlot(practised, ActionSlot.UTILITY);
		for (int i = 0; i < 200 && p.channels().isChanneling(practised); i++) p.channels().tick(practised);
		return ticks;
	}

	private record Held(AbilityId id, boolean untilReleased, boolean wasted) implements ChanneledAbility {
		@Override public AbilityCost cost() { return new AbilityCost(ResourceType.ARC_ENERGY, 100f, 40f, 300); }
		@Override public AbilityCost upkeep() { return AbilityCost.free(0); }
		@Override public int chargeTicks() { return 0; }
		@Override public int maxTicks() { return 50; }
		@Override public boolean wasted(AbilityContext ctx, int elapsed) { return wasted; }
		@Override public boolean channelTick(AbilityContext ctx, int elapsed) { return true; }
	}

	private CastPipeline with(ChanneledAbility ability) {
		AbilityRegistry registry = new AbilityRegistry();
		registry.register(ability);
		InputRouter router = new InputRouter(registry);
		router.register(0, (c, slot) -> Optional.of(new AbilityProvider.Grant(ability.id(), AbilitySource.SUIT, 1)));
		return new CastPipeline(registry, router);
	}

	@Test
	void whatCameToNothingIsGivenBack() {
		AbilityId id = AbilityId.mcu("test_wasted");
		CastPipeline p = with(new Held(id, true, true));
		caster.pool = caster.pool.with(ResourceType.ARC_ENERGY, 500f).with(ResourceType.OVERHEAT, 80f);
		assertEquals(CastResult.SUCCESS, p.castSlot(caster, ActionSlot.SLOT_5));
		assertEquals(400f, caster.pool.get(ResourceType.ARC_ENERGY));
		assertEquals(100f, caster.pool.get(ResourceType.OVERHEAT));
		p.channels().tick(caster);
		p.channels().release(caster, ActionSlot.SLOT_5);
		assertEquals(500f, caster.pool.get(ResourceType.ARC_ENERGY));
		assertEquals(80f, caster.pool.get(ResourceType.OVERHEAT), "only the heat it added");
		assertTrue(caster.cooldowns.isReady(id.toString(), caster.time));
	}

	@Test
	void onePressIsEnoughForWhatGoesOnByItself() {
		AbilityId id = AbilityId.mcu("test_alone");
		CastPipeline p = with(new Held(id, false, false));
		p.castSlot(caster, ActionSlot.ULTIMATE);
		p.channels().release(caster, ActionSlot.ULTIMATE);
		assertTrue(p.channels().isChanneling(caster));
		for (int i = 0; i < 60; i++) p.channels().tick(caster);
		assertFalse(p.channels().isChanneling(caster));
		assertEquals(300, caster.cooldowns.remaining(id.toString(), caster.time));
		caster.time += 300;
		assertEquals(CastResult.OVERHEATED, castHot(p), "or the next press would be lost");
		assertEquals(CastResult.SUCCESS, p.castSlot(caster, ActionSlot.ULTIMATE));
	}

	/** What the team combos listen to: a held ability counts once its charge is over, and only then. */
	@Test
	void aHeldAbilityCountsOnceItsChargeIsOver() {
		List<String> done = new ArrayList<>();
		FakeCaster heard = new FakeCaster() {
			@Override public boolean perform(Ability ability, boolean counts, java.util.function.BooleanSupplier act) {
				if (counts) done.add(ability.id().path());
				return act.getAsBoolean();
			}
		};
		pipeline.castSlot(heard, ActionSlot.PRIMARY);
		assertEquals(List.of("test_shot"), done);
		done.clear();
		int[] ticks = {0};
		CastPipeline p = with(new ChanneledAbility() {
			@Override public AbilityId id() { return AbilityId.mcu("test_held"); }
			@Override public AbilityCost cost() { return AbilityCost.free(0); }
			@Override public AbilityCost upkeep() { return AbilityCost.free(0); }
			@Override public int chargeTicks() { return 20; }
			@Override public int maxTicks() { return 50; }
			@Override public boolean channelTick(AbilityContext ctx, int elapsed) {
				ticks[0] = elapsed;
				return true;
			}
		});
		p.castSlot(heard, ActionSlot.SLOT_5);
		for (int i = 0; i < 20; i++) p.channels().tick(heard);
		assertTrue(done.isEmpty(), "still gathering");
		p.channels().tick(heard);
		assertEquals(21, ticks[0]);
		for (int i = 0; i < 9; i++) p.channels().tick(heard);
		p.channels().release(heard, ActionSlot.SLOT_5);
		assertEquals(List.of("test_held"), done);
	}

	private CastResult castHot(CastPipeline p) {
		ResourcePool cool = caster.pool;
		caster.pool = cool.with(ResourceType.OVERHEAT, ResourceType.OVERHEAT.max());
		CastResult result = p.castSlot(caster, ActionSlot.ULTIMATE);
		caster.pool = cool;
		return result;
	}

	/** The portal: opens after two ticks of holding, and a press next to it closes it. */
	@Test
	void keyStillHeldDoesNotUndoWhatItJustDid() {
		boolean[] open = {false};
		AbilityRegistry registry = new AbilityRegistry();
		AbilityId portal = AbilityId.mcu("test_portal");
		registry.register(new ChanneledAbility() {
			@Override public AbilityId id() { return portal; }
			@Override public AbilityCost cost() { return AbilityCost.free(0); }
			@Override public AbilityCost upkeep() { return AbilityCost.free(0); }
			@Override public int maxTicks() { return 100; }
			@Override public boolean endPrevious(AbilityContext ctx) {
				boolean was = open[0];
				open[0] = false;
				return was;
			}
			@Override public boolean channelTick(AbilityContext ctx, int elapsed) {
				open[0] = elapsed >= 2;
				return !open[0];
			}
		});
		InputRouter router = new InputRouter(registry);
		router.register(0, (c, slot) -> Optional.of(new AbilityProvider.Grant(portal, AbilitySource.SPELL, 1)));
		CastPipeline p = new CastPipeline(registry, router);

		assertEquals(CastResult.SUCCESS, p.castSlot(caster, ActionSlot.UTILITY));
		for (int i = 0; i < 5; i++) {
			p.channels().tick(caster);
			assertEquals(CastResult.ON_COOLDOWN, p.castSlot(caster, ActionSlot.UTILITY)); // keyboard repeat
		}
		assertTrue(open[0]);

		p.channels().release(caster, ActionSlot.UTILITY);
		assertEquals(CastResult.SUCCESS, p.castSlot(caster, ActionSlot.UTILITY));
		assertFalse(open[0]);
	}

	/** The flamethrower: overheating does not cut it, only letting go or an empty tank does. */
	@Test
	void heldAbilityLastsUntilReleasedOrOutOfFuel() {
		AbilityRegistry registry = new AbilityRegistry();
		AbilityId flames = AbilityId.mcu("test_flames");
		registry.register(new ChanneledAbility() {
			@Override public AbilityId id() { return flames; }
			@Override public AbilityCost cost() { return AbilityCost.free(0); }
			@Override public AbilityCost upkeep() { return new AbilityCost(ResourceType.ARC_ENERGY, 1f, 1f, 0); }
			@Override public boolean channelTick(AbilityContext ctx, int elapsed) { return true; }
		});
		InputRouter router = new InputRouter(registry);
		router.register(0, (c, slot) -> Optional.of(new AbilityProvider.Grant(flames, AbilitySource.SUIT, 1)));
		CastPipeline p = new CastPipeline(registry, router);

		p.castSlot(caster, ActionSlot.PRIMARY);
		for (int i = 0; i < 900; i++) p.channels().tick(caster);
		assertTrue(caster.pool.isSaturated(ResourceType.OVERHEAT));
		assertTrue(p.channels().isChanneling(caster));
		p.channels().release(caster, ActionSlot.PRIMARY);
		assertFalse(p.channels().isChanneling(caster));

		p.castSlot(caster, ActionSlot.PRIMARY);
		for (int i = 0; i < 100; i++) p.channels().tick(caster);
		assertTrue(p.channels().isChanneling(caster));
		p.channels().tick(caster);
		assertFalse(p.channels().isChanneling(caster));
	}

	@Test
	void disabledResourceIsRefused() {
		AbilityRegistry registry = new AbilityRegistry();
		AbilityId spell = AbilityId.mcu("p2_test_spell");
		registry.register(new Ability() {
			@Override public AbilityId id() { return spell; }
			@Override public AbilityCost cost() { return new AbilityCost(ResourceType.MYSTIC_MANA, 1f, 0f, 0); }
			@Override public boolean execute(AbilityContext ctx) { return true; }
		});
		CastPipeline p = new CastPipeline(registry, new InputRouter(registry));
		assertEquals(CastResult.RESOURCE_DISABLED,
				p.cast(spell, new AbilityContext(caster, ActionSlot.PRIMARY, AbilitySource.SPELL, 1)));
	}
}
