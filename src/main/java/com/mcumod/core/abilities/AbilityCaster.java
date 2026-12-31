package com.mcumod.core.abilities;

import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Whoever casts: a player today, a boss/NPC tomorrow. Server-side only. The pipeline talks to this
 * interface so it stays engine-agnostic (and unit-testable).
 */
public interface AbilityCaster {

	ResourcePool resources();

	void setResources(ResourcePool pool);

	CooldownTracker cooldowns();

	void setCooldowns(CooldownTracker cooldowns);

	/** Absolute server game time, in ticks. */
	long gameTime();

	/**
	 * Step 4 of the pipeline: broadcast a visual/audio event to every client tracking this caster
	 * (and the caster itself).
	 */
	void emitCastEvent(AbilityId ability, ActionSlot slot);

	/** Stable identity of the caster (channels are tracked by it). */
	default Object key() {
		return this;
	}

	/** Skill tree gate: false while the skill unlocking this ability has not been learned. */
	default boolean isUnlocked(AbilityId ability) {
		return true;
	}

	/** Applies the caster's passives (cheaper, cooler, faster). */
	default AbilityCost adjustCost(Ability ability, AbilityCost cost) {
		return cost;
	}

	/** Crouching gives some keys a second ability. */
	default boolean isCrouching() {
		return false;
	}

	/** Ability the player put on this key, if any. */
	default Optional<AbilityId> assigned(ActionSlot slot) {
		return Optional.empty();
	}

	/** Share of the preparation of a held ability this caster no longer needs, 0 to 1. */
	default float chargeSkipped(Ability ability) {
		return 0f;
	}

	/** A channel started ({@code ability}), {@code ahead} ticks into its preparation, or ended (null). */
	default void channelChanged(AbilityId ability, int ahead) {
	}

	/**
	 * Runs what an ability does, every time it does something. @param counts whether that is when it takes effect: at once, or for a held one
	 * on the first tick after its charge
	 */
	default boolean perform(Ability ability, boolean counts, BooleanSupplier act) {
		return act.getAsBoolean();
	}

	/** After every successful cast. */
	default void onCast(Ability ability) {
	}

	/** Underlying game object (e.g. {@code ServerPlayer}), for ability implementations. */
	<T> Optional<T> handle(Class<T> type);
}
