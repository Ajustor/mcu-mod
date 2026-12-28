package com.mcumod.core.abilities;

/**
 * An ability that lasts while its key is held (flamethrower, unibeam, incantations). {@link #cost()} is paid once at
 * the start by the pipeline, {@link #upkeep()} every tick. {@link #execute} runs at the start and may refuse.
 */
public interface ChanneledAbility extends Ability {

	/** Per-tick cost ({@code cooldownTicks} ignored); {@link #cost()}'s cooldown restarts when the channel ends. */
	AbilityCost upkeep();

	/** Incantations stop by themselves after this many ticks. Others last until the key is let go or there is nothing left to pay with. */
	default int maxTicks() {
		return Integer.MAX_VALUE;
	}

	/** Ticks of charge before it takes effect; shown on the HUD. Releasing earlier cancels it. */
	default int chargeTicks() {
		return 0;
	}

	/** Taking damage breaks the channel (incantations). */
	default boolean brokenByDamage() {
		return false;
	}

	/** Lasts as long as the key is held. Otherwise one press is enough: it goes on by itself up to {@link #maxTicks()}. */
	default boolean untilReleased() {
		return true;
	}

	/** Asked as it ends, before {@link #channelEnd}: true if it came to nothing. All it cost at the start is then given back, cooldown included. */
	default boolean wasted(AbilityContext ctx, int elapsed) {
		return false;
	}

	@Override
	default boolean execute(AbilityContext ctx) {
		return true;
	}

	/** Called every tick with {@code elapsed} = 1, 2, 3... Return false to end the channel. */
	boolean channelTick(AbilityContext ctx, int elapsed);

	/** Called once however the channel ends. */
	default void channelEnd(AbilityContext ctx, int elapsed) {
	}
}
