package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.combat.FastMoves;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import java.util.ArrayList;
import com.mcumod.core.suit.SuitPiece;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;

/**
 * Suit flight, creative-style: while the player is allowed to fly, <b>double-tapping jump</b> toggles flight exactly
 * like in creative mode (vanilla client logic). This class only decides <i>whether</i> flight is allowed and drains
 * the suit while airborne.
 * <p>
 * Allowed when: survival/adventure, reactor installed, boots of a suit that {@code flies} (all but the Mark I and
 * the Mark V), ARC_ENERGY left and not overheated. Losing any condition in the air cuts the thrusters and
 * gives a few seconds of slow falling. A reactor fills up all the time, so that there is always a crumb in it: it is enough for whoever is up
 * already, nobody takes off on it ({@link #ARC_TO_START}). In survival/adventure the suit owns {@code mayfly}: another mod granting
 * survival flight would be overridden.
 */
public final class HoverFlight {

	/** Per-tick drain while flying: 8 min on the first reactor in the first suits, more with better ones ({@link com.mcumod.core.progression.ReactorCells}). */
	public static final float ARC_PER_TICK = 1.5f;
	/** Per-tick heat while flying (cooling -0.4 → net +0.15/tick: overheats after ~33 s of continuous flight). */
	public static final float HEAT_PER_TICK = 0.55f;
	/** Energy it takes to leave the ground, a twentieth of the gauge: four seconds of flight on the first reactor. */
	public static final float ARC_TO_START = 50f;
	/** The same while still falling for want of it: more than the reactor gives back on the way down, but not than what a friend can give. */
	public static final float ARC_TO_RESTART = 250f;
	private static final int SLOW_FALL_TICKS = 80;
	/** The Mark II ices up from this height, in about four seconds, and only thaws well below. */
	public static final int ICING_HEIGHT = 200, THAW_HEIGHT = 160;
	/** Vanilla melts 2 a tick; full frost is 140. */
	private static final int FROST_PER_TICK = 6;
	private static final Set<UUID> ICED = new HashSet<>();

	/**
	 * Another way to fly (Cloak of Levitation, a weapon of Thor).
	 *
	 * @param allowed  who may
	 * @param resource what it lives on; null for nothing, ever
	 * @param perTick  what a tick in the air costs
	 * @param toStart  what has to be there to leave the ground, or whoever is at the end of it would go up and down
	 * @param pulls    something held flies, and its owner behind it: for the body, and for who loses it up there
	 */
	public record Source(Predicate<ServerPlayer> allowed, ResourceType resource, float perTick, float toStart, boolean pulls) {

		public Source(Predicate<ServerPlayer> allowed, ResourceType resource, float perTick) {
			this(allowed, resource, perTick, 0f, false);
		}

		public static Source free(Predicate<ServerPlayer> allowed) {
			return new Source(allowed, null, 0f);
		}

		/** Whether that much is enough. Once in the air, it goes on to the last drop. */
		public boolean lifts(float left, boolean already) {
			return left > 0f && (already || left >= toStart);
		}
	}

	/** Of {@link McuAttachments#HERO_FLIGHT}. */
	private static final int READY = 1, UP = 2, PULLED = 4, SUIT = 8, SPENT_BOOST = 16, PUSHED = 32;

	private static final List<Source> OTHERS = new ArrayList<>();
	/** What carries each of those who fly otherwise than with a suit, or would. */
	private static final Map<UUID, Source> CARRIED = new HashMap<>();
	/** Fell for want of what it takes to start: what comes back on the way down is for the next take-off, not to bounce on. */
	private static final Set<UUID> SPENT = new HashSet<>();
	/** The same for those whose suit let them down. */
	private static final Set<UUID> DRY = new HashSet<>();
	/** Know that their suit has not enough left to fly. Forgotten once it has plenty again: between two shots it may lack it many times. */
	private static final Set<UUID> TOLD = new HashSet<>();

	/** What air leaves of the speed each tick (vanilla). */
	public static final double DRAG = 0.91;
	/** Ticks it takes the air to stop whoever no longer flies, or flies slower. */
	private static final int FADES = 10;

	private record Flown(double pace, int at) {
	}

	private static final Map<ServerPlayer, Flown> FLOWN = new WeakHashMap<>();

	static {
		FastMoves.register(HoverFlight::pace);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ICED.clear();
			CARRIED.clear();
			SPENT.clear();
			DRY.clear();
			TOLD.clear();
		});
	}

	/** Blocks a tick, sprinting, once at full speed. */
	public static double full(float flyingSpeed) {
		return flyingSpeed * 2 * 0.98 / (1 - DRAG);
	}

	private static double pace(ServerPlayer player) {
		boolean flies = player.getAbilities().flying && !player.isCreative() && !player.isSpectator();
		double now = flies ? full(player.getAbilities().getFlyingSpeed()) * FlightBoost.reach(player) : 0;
		Flown last = FLOWN.get(player);
		double before = last == null || player.tickCount < last.at || player.tickCount > last.at + FADES ? 0 : last.pace;
		if (flies && now >= before) FLOWN.put(player, new Flown(now, player.tickCount));
		return Math.max(now, before);
	}

	public static void addSource(Source source) {
		OTHERS.add(source);
	}

	/** Whoever is in the air stays with what carries them for as long as it can. */
	private static Source otherSource(ServerPlayer player, ResourcePool pool) {
		Source last = player.getAbilities().flying ? CARRIED.get(player.getUUID()) : null;
		if (last != null && lifts(last, player, pool, true)) return last;
		for (Source s : OTHERS) {
			if (lifts(s, player, pool, last == null && player.getAbilities().flying)) return s;
		}
		return null;
	}

	private static boolean lifts(Source source, ServerPlayer player, ResourcePool pool, boolean already) {
		if (source.toStart() > 0f && SPENT.contains(player.getUUID()) && FallGuard.isFalling(player)) return false;
		return source.allowed().test(player) && (source.resource() == null || pool.isEnabled(source.resource()) && source.lifts(pool.get(source.resource()), already));
	}

	/** Allowed to fly, or flying. Both sides know. */
	public static boolean isReady(Player player) {
		return (state(player) & (READY | UP)) != 0;
	}

	public static boolean isUp(Player player) {
		return (state(player) & UP) != 0;
	}

	/** By what they hold, and not by what they wear. */
	public static boolean isPulled(Player player) {
		return (state(player) & PULLED) != 0;
	}

	/** By a suit, and not otherwise. */
	static boolean isSuit(Player player) {
		return (state(player) & SUIT) != 0;
	}

	/** Too little is left for {@link FlightBoost}. */
	static boolean isSpent(Player player) {
		return (state(player) & SPENT_BOOST) != 0;
	}

	/** By {@link FlightBoost}: for whoever looks on. */
	static boolean isPushed(Player player) {
		return (state(player) & PUSHED) != 0;
	}

	private static int state(Player player) {
		return player.getAttachedOrElse(McuAttachments.HERO_FLIGHT, 0);
	}

	private HoverFlight() {
	}

	/** Batched update, called every {@code period} ticks after the resource pool regenerated. */
	public static void update(ServerPlayer player, int period) {
		drive(player, period);
		tell(player);
	}

	/** The suit that has just shut on somebody who falls holds them up. @return whether it can */
	public static boolean takeOff(ServerPlayer player) {
		update(player, 0);
		if (!player.getAbilities().mayfly) return false;
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		update(player, 0);
		return true;
	}

	/** Out of the air at once, without the slow fall. */
	static void stop(ServerPlayer player) {
		if (player.isSpectator() || !player.getAbilities().flying) return;
		player.getAbilities().flying = false;
		player.onUpdateAbilities();
		update(player, 0);
	}

	private static void tell(ServerPlayer player) {
		// Told while standing too: one's own game then shows the take-off without waiting for the server.
		boolean may = !player.isSpectator() && player.getAbilities().mayfly;
		// Boots without energy carry nobody: whoever is still up has something else.
		boolean suit = may && IronManAbilities.canHover(player) && (player.isCreative() || canFly(player, PlayerCaster.resources(player)));
		Source other = may && !suit ? otherSource(player, player.getAttachedOrCreate(McuAttachments.RESOURCES)) : null;
		if (other == null) CARRIED.remove(player.getUUID());
		else CARRIED.put(player.getUUID(), other);
		int state = !suit && other == null ? 0 : player.getAbilities().flying ? UP : READY;
		if (other != null && other.pulls()) state |= PULLED;
		boolean leaves = state == (UP | PULLED) && !isUp(player);
		if (suit) state |= SUIT;
		if (state != 0 && !player.isCreative() && FlightBoost.isSpent(PlayerCaster.resources(player), suit ? ResourceType.ARC_ENERGY : other.resource(), isSpent(player))) state |= SPENT_BOOST;
		if (state != 0 && FlightBoost.isPushing(player)) state |= PUSHED;
		if (state(player) != state) player.setAttached(McuAttachments.HERO_FLIGHT, state);
		if (leaves) ThorFlight.takeOff(player);
	}

	private static void drive(ServerPlayer player, int period) {
		Abilities abilities = player.getAbilities();
		if (player.isCreative() || player.isSpectator()) {
			speed(player, SuitTraits.WALK_IN_THE_AIR);
			return;
		}
		ice(player, period);

		if (!FallGuard.isFalling(player)) DRY.remove(player.getUUID());
		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		ResourcePool pool = caster.resources();
		if (pool.get(ResourceType.ARC_ENERGY) >= ARC_TO_RESTART) TOLD.remove(player.getUUID());
		boolean suit = canFly(player, pool);
		Source other = suit ? null : otherSource(player, pool);
		if (abilities.flying && other != null) {
			if (other.resource() != null) pool = pool.add(other.resource(), -other.perTick() * FlightBoost.cost(player, false) * period);
			caster.setResources(pool);
		} else if (abilities.flying && suit) {
			float saving = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.COST));
			float cooling = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.HEAT));
			if (Artillery.isFiring(player)) cooling = 0f; // all of it comes at the end
			float cooled = PlayerCaster.cooling(player);
			ResourcePool drained = pool.add(ResourceType.ARC_ENERGY, -ARC_PER_TICK * SuitTraits.of(player, SuitPiece.BOOTS).drain() * FlightBoost.cost(player, true) * saving * period / PlayerCaster.worth(player))
					.add(ResourceType.OVERHEAT, HEAT_PER_TICK * cooling * (1f - cooled) * period);
			caster.setResources(drained);
			pool = drained;
		}

		boolean allowed = canFly(player, pool) || otherSource(player, pool) != null;
		speed(player, canFly(player, pool) ? SuitTraits.of(player, SuitPiece.BOOTS).flySpeed() : SuitTraits.WALK_IN_THE_AIR);
		if (allowed == abilities.mayfly) return;
		if (!allowed && abilities.flying && !player.onGround() && !ICED.contains(player.getUUID())) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS, 0, false, false, true));
		}
		if (!allowed && isGrounded(player, pool)) {
			boolean falls = abilities.flying && !player.onGround();
			if (falls) {
				FallGuard.untilLanding(player);
				DRY.add(player.getUUID());
			}
			if (TOLD.add(player.getUUID()) || falls) player.sendOverlayMessage(Component.translatable("message.mcu.no_thrust", Math.round(100 * ARC_TO_START / ResourceType.ARC_ENERGY.max())));
		}
		// A few seconds are not enough from up there, and what is held is lost more easily than what is worn.
		Source last = CARRIED.get(player.getUUID());
		if (!allowed && last != null && last.pulls()) {
			FallGuard.untilLanding(player);
			if (pool.get(last.resource()) < last.toStart()) SPENT.add(player.getUUID());
			else SPENT.remove(player.getUUID());
		}
		abilities.mayfly = allowed;
		if (!allowed) abilities.flying = false;
		player.onUpdateAbilities();
	}

	/** Saved with the player: always put back to normal by whoever no longer flies with a suit. */
	private static void speed(ServerPlayer player, float speed) {
		if (player.getAbilities().getFlyingSpeed() == speed) return;
		player.getAbilities().setFlyingSpeed(speed);
		player.onUpdateAbilities();
	}

	private static void ice(ServerPlayer player, int period) {
		boolean mark2 = SuitTraits.of(player, SuitPiece.BOOTS).ices();
		if (mark2 && player.getY() >= ICING_HEIGHT && !player.onGround()) {
			player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 20, player.getTicksFrozen() + FROST_PER_TICK * period));
			if (player.isFullyFrozen() && ICED.add(player.getUUID())) {
				player.sendOverlayMessage(Component.translatable("message.mcu.iced"));
			}
		} else if (!mark2 || player.getY() < THAW_HEIGHT || player.onGround() && !player.isFullyFrozen()) {
			ICED.remove(player.getUUID());
		}
	}

	public static boolean canFly(ServerPlayer player, ResourcePool pool) {
		return isAble(player, pool) && hasThrust(player, pool);
	}

	/** Their suit would fly, had it the energy. */
	public static boolean isGrounded(ServerPlayer player, ResourcePool pool) {
		return isAble(player, pool) && !hasThrust(player, pool);
	}

	/** The boots are there and nothing is wrong with them, whatever is left to run on. */
	static boolean isAble(ServerPlayer player, ResourcePool pool) {
		return IronManAbilities.canHover(player) && !ICED.contains(player.getUUID()) && !pool.isSaturated(ResourceType.OVERHEAT);
	}

	private static boolean hasThrust(ServerPlayer player, ResourcePool pool) {
		boolean already = player.getAbilities().flying && !CARRIED.containsKey(player.getUUID());
		return lifts(pool.get(ResourceType.ARC_ENERGY), already, DRY.contains(player.getUUID()) && FallGuard.isFalling(player));
	}

	/** Whether that much energy is enough for a suit. @param already it carries its wearer; spent: they fall because it no longer could */
	static boolean lifts(float left, boolean already, boolean spent) {
		return left > 0f && (already || left >= (spent ? ARC_TO_RESTART : ARC_TO_START));
	}
}
