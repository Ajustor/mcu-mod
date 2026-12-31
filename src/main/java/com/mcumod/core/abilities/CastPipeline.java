package com.mcumod.core.abilities;

import java.util.Optional;

/**
 * The single entry point for every ability (suits, powers, magic). Server-side only.
 *
 * <ol>
 *   <li>prerequisites (equipment, worthiness, state)</li>
 *   <li>resource + heat + cooldown checks (nothing is consumed yet)</li>
 *   <li>server execution</li>
 *   <li>commit costs, start cooldown, emit the client event</li>
 * </ol>
 * Costs are committed only if execution succeeded, so a failed cast never drains energy.
 */
public final class CastPipeline {

	private final AbilityRegistry registry;
	private final InputRouter router;
	private final ChannelTracker channels = new ChannelTracker();

	public CastPipeline(AbilityRegistry registry, InputRouter router) {
		this.registry = registry;
		this.router = router;
	}

	/** Held abilities currently running. */
	public ChannelTracker channels() {
		return channels;
	}

	/** Entry point for key presses: resolves the slot, then casts. */
	public CastResult castSlot(AbilityCaster caster, ActionSlot slot) {
		if (channels.isSpent(caster, slot)) return CastResult.ON_COOLDOWN;
		Optional<AbilityProvider.Grant> grant = router.resolve(caster, slot);
		if (grant.isEmpty()) return CastResult.UNKNOWN_ABILITY;
		AbilityProvider.Grant g = grant.get();
		return cast(g.ability(), new AbilityContext(caster, slot, g.source(), g.tier()));
	}

	/** Casts what a combo produced, on top of the cast (or channel) that completed it. */
	public CastResult triggerCombo(AbilityId id, AbilityCaster caster) {
		return cast(id, new AbilityContext(caster, ActionSlot.PRIMARY, AbilitySource.INNATE, 1));
	}

	public CastResult cast(AbilityId id, AbilityContext ctx) {
		Optional<Ability> found = registry.get(id);
		if (found.isEmpty()) return CastResult.UNKNOWN_ABILITY;
		Ability ability = found.get();
		AbilityCaster caster = ctx.caster();
		AbilityCost cost = caster.adjustCost(ability, ability.cost());
		long now = caster.gameTime();

		// 1. prerequisites
		if (!caster.isUnlocked(id)) return CastResult.LOCKED;
		if (channels.isChanneling(caster)) return CastResult.ON_COOLDOWN;
		if (!ability.checkPrerequisites(ctx)) return CastResult.PREREQUISITE_FAILED;
		if (ability.endPrevious(ctx)) return CastResult.SUCCESS;

		// 2. resources / heat / cooldown — check only
		ResourcePool pool = caster.resources();
		if (cost.resource() != null) {
			if (!pool.isEnabled(cost.resource())) return CastResult.RESOURCE_DISABLED;
			if (!pool.canAfford(cost.resource(), cost.amount())) return CastResult.NOT_ENOUGH_RESOURCE;
		}
		if (cost.heat() > 0 && pool.isSaturated(ResourceType.OVERHEAT)) return CastResult.OVERHEATED;
		if (!caster.cooldowns().isReady(id.toString(), now)) return CastResult.ON_COOLDOWN;

		// 3. execution
		if (!caster.perform(ability, !(ability instanceof ChanneledAbility), () -> ability.execute(ctx))) return CastResult.EXECUTION_FAILED;

		// 4. commit + client event. Re-read the pool: execute() may legitimately have changed it.
		ResourcePool before = caster.resources(), after = before;
		if (cost.resource() != null) after = after.add(cost.resource(), -cost.amount());
		if (cost.heat() > 0) after = after.add(ResourceType.OVERHEAT, cost.heat());
		caster.setResources(after);
		caster.setCooldowns(caster.cooldowns().start(id.toString(), now, cost.cooldownTicks()));
		caster.emitCastEvent(id, ctx.slot());
		caster.onCast(ability);
		if (ability instanceof ChanneledAbility channeled) channels.begin(channeled, ctx, cost.amount(), after.get(ResourceType.OVERHEAT) - before.get(ResourceType.OVERHEAT));
		return CastResult.SUCCESS;
	}
}
