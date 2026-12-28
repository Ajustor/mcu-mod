package com.mcumod.core.abilities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Base of the abilities cast by players: identity, cost and path as data, plus typed access to the player. */
public abstract class PlayerAbility implements Ability {

	private final AbilityId id;
	private final String path;
	private final AbilityCost cost;

	protected PlayerAbility(AbilityId id, String path, AbilityCost cost) {
		this.id = id;
		this.path = path;
		this.cost = cost;
	}

	@Override
	public final AbilityId id() {
		return id;
	}

	@Override
	public final String path() {
		return path;
	}

	@Override
	public final AbilityCost cost() {
		return cost;
	}

	/** Prerequisites. Also runs on the client (HUD), so only read synced state. */
	protected abstract boolean canUse(Player player);

	protected abstract boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx);

	/** What it costs this player, as a share of its cost and upkeep. */
	protected float expense(Player player) {
		return 1f;
	}

	/** Share of the preparation this player does without. */
	protected float skips(Player player) {
		return 0f;
	}

	/** Ticks this player has more, between two gestures, for a combo this one completes. */
	protected int patience(Player player) {
		return 0;
	}

	/** What the others have to know of how this player does it, since they are not told what one has learnt. 0: like everybody. */
	protected int form(Player player) {
		return 0;
	}

	@Override
	public final boolean checkPrerequisites(AbilityContext ctx) {
		return ctx.caster().handle(Player.class).map(p -> p.isAlive() && canUse(p)).orElse(false);
	}

	@Override
	public final boolean execute(AbilityContext ctx) {
		ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
		return player != null && run(player, (ServerLevel) player.level(), ctx);
	}

	/** Same, for abilities held down. */
	public abstract static class Channeled extends PlayerAbility implements ChanneledAbility {

		private final AbilityCost upkeep;
		private final int chargeTicks;
		private final int maxTicks;

		/** Lasts as long as the key is held and the upkeep can be paid. */
		protected Channeled(AbilityId id, String path, AbilityCost cost, AbilityCost upkeep, int chargeTicks) {
			this(id, path, cost, upkeep, chargeTicks, Integer.MAX_VALUE);
		}

		protected Channeled(AbilityId id, String path, AbilityCost cost, AbilityCost upkeep, int chargeTicks, int maxTicks) {
			super(id, path, cost);
			this.upkeep = upkeep;
			this.chargeTicks = chargeTicks;
			this.maxTicks = maxTicks;
		}

		@Override
		public final AbilityCost upkeep() {
			return upkeep;
		}

		@Override
		public final int chargeTicks() {
			return chargeTicks;
		}

		@Override
		public final int maxTicks() {
			return maxTicks;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return true;
		}

		/** One tick once charged; {@code tick} starts at 1. Return false to stop. */
		protected abstract boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick);

		@Override
		public final boolean channelTick(AbilityContext ctx, int elapsed) {
			if (elapsed <= chargeTicks) return true;
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			return player != null && sustain(player, (ServerLevel) player.level(), ctx, elapsed - chargeTicks);
		}
	}
}
