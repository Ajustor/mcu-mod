package com.mcumod.core.abilities;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Running channels, one per caster at most. Server-side only; nothing is saved (a relog ends the channel). */
public final class ChannelTracker {

	private static final class Active {
		final ChanneledAbility ability;
		final ActionSlot slot;
		final AbilitySource source;
		final int tier;
		/** What it took at the start. */
		final float paid, heat;
		int elapsed;
		/** Its key is up again, though it goes on. */
		boolean released;

		Active(ChanneledAbility ability, AbilityContext ctx, float paid, float heat) {
			this.ability = ability;
			this.slot = ctx.slot();
			this.source = ctx.source();
			this.tier = ctx.tier();
			this.paid = paid;
			this.heat = heat;
		}
	}

	private final Map<Object, Active> active = new HashMap<>();
	/** Keys still down after their channel ended by itself. */
	private final Map<Object, Set<ActionSlot>> spent = new HashMap<>();

	public boolean isChanneling(AbilityCaster caster) {
		return active.containsKey(caster.key());
	}

	/**
	 * A key held down keeps sending presses (keyboard repeat). Once its channel is over they mean nothing until it is
	 * let go: they would close the portal it just opened.
	 */
	boolean isSpent(AbilityCaster caster, ActionSlot slot) {
		return spent.getOrDefault(caster.key(), Set.of()).contains(slot);
	}

	void begin(ChanneledAbility ability, AbilityContext ctx, float paid, float heat) {
		// Practice: one starts part of the way into the preparation. Everything else keeps counting from the same clock.
		Active a = new Active(ability, ctx, paid, heat);
		a.elapsed = Math.round(ability.chargeTicks() * ctx.caster().chargeSkipped(ability));
		active.put(ctx.caster().key(), a);
		ctx.caster().channelChanged(ability.id(), a.elapsed);
	}

	/** Once per server tick and per caster. */
	public void tick(AbilityCaster caster) {
		Active a = active.get(caster.key());
		if (a == null) return;
		AbilityContext ctx = context(caster, a);
		if (!a.ability.checkPrerequisites(ctx) || !payUpkeep(caster, a.ability)) {
			end(caster);
			return;
		}
		a.elapsed++;
		if (!caster.perform(a.ability, a.elapsed == a.ability.chargeTicks() + 1, () -> a.ability.channelTick(ctx, a.elapsed)) || a.elapsed >= a.ability.maxTicks()) end(caster);
	}

	/** The key that started the channel was released. */
	public void release(AbilityCaster caster, ActionSlot slot) {
		Active a = active.get(caster.key());
		if (a != null && a.slot == slot) {
			a.released = true;
			if (a.ability.untilReleased()) end(caster);
		}
		Set<ActionSlot> down = spent.get(caster.key());
		if (down != null && down.remove(slot) && down.isEmpty()) spent.remove(caster.key());
	}

	public void hurt(AbilityCaster caster) {
		Active a = active.get(caster.key());
		if (a != null && a.ability.brokenByDamage()) end(caster);
	}

	public void end(AbilityCaster caster) {
		Active a = active.remove(caster.key());
		if (a == null) return;
		if (!a.released || a.ability.untilReleased()) spent.computeIfAbsent(caster.key(), key -> EnumSet.noneOf(ActionSlot.class)).add(a.slot);
		AbilityContext ctx = context(caster, a);
		String id = a.ability.id().toString();
		boolean wasted = a.ability.wasted(ctx, a.elapsed);
		caster.perform(a.ability, false, () -> {
			a.ability.channelEnd(ctx, a.elapsed);
			return true;
		});
		if (wasted) {
			ResourcePool pool = caster.resources().add(ResourceType.OVERHEAT, -a.heat);
			caster.setResources(a.ability.cost().resource() == null ? pool : pool.add(a.ability.cost().resource(), a.paid));
			caster.setCooldowns(caster.cooldowns().cancel(id));
		} else {
			caster.setCooldowns(caster.cooldowns().start(id, caster.gameTime(), caster.adjustCost(a.ability, a.ability.cost()).cooldownTicks()));
		}
		caster.channelChanged(null, 0);
	}

	/** The caster left the game: drop the state without side effects. */
	public void forget(Object key) {
		active.remove(key);
		spent.remove(key);
	}

	private static AbilityContext context(AbilityCaster caster, Active a) {
		return new AbilityContext(caster, a.slot, a.source, a.tier);
	}

	private static boolean payUpkeep(AbilityCaster caster, ChanneledAbility ability) {
		AbilityCost upkeep = caster.adjustCost(ability, ability.upkeep());
		ResourcePool pool = caster.resources();
		if (upkeep.resource() != null && !pool.canAfford(upkeep.resource(), upkeep.amount())) return false;
		// Heat does not cut what is held, only what would start next: running out of fuel does.
		ResourcePool next = pool;
		if (upkeep.resource() != null) next = next.add(upkeep.resource(), -upkeep.amount());
		if (upkeep.heat() > 0) next = next.add(ResourceType.OVERHEAT, upkeep.heat());
		if (next != pool) caster.setResources(next);
		return true;
	}
}
