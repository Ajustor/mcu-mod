package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import java.util.ArrayList;
import com.mcumod.core.suit.SuitPiece;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Abilities;

/**
 * Suit flight, creative-style: while the player is allowed to fly, <b>double-tapping jump</b> toggles flight exactly
 * like in creative mode (vanilla client logic). This class only decides <i>whether</i> flight is allowed and drains
 * the suit while airborne.
 * <p>
 * Allowed when: survival/adventure, reactor installed, boots granting {@code mcu:hover_assist} (prototype rig,
 * Mark II, Mark III), ARC_ENERGY left and not overheated. Losing any condition in the air cuts the thrusters and
 * gives a few seconds of slow falling. In survival/adventure the suit owns {@code mayfly}: another mod granting
 * survival flight would be overridden.
 */
public final class HoverFlight {

	/** Per-tick drain while flying: 83 s on the first reactor, more with better ones ({@link com.mcumod.core.progression.ReactorCells}). */
	public static final float ARC_PER_TICK = 1.5f;
	/** Per-tick heat while flying (cooling -0.4 → net +0.15/tick: overheats after ~33 s of continuous flight). */
	public static final float HEAT_PER_TICK = 0.55f;
	private static final int SLOW_FALL_TICKS = 80;
	/** The Mark II ices up from this height, in about four seconds, and only thaws well below. */
	public static final int ICING_HEIGHT = 200, THAW_HEIGHT = 160;
	/** Vanilla melts 2 a tick; full frost is 140. */
	private static final int FROST_PER_TICK = 6;
	private static final Set<UUID> ICED = new HashSet<>();

	/** Another way to fly (Cloak of Levitation): who may, and what a tick in the air costs. No resource: nothing, ever. */
	public record Source(Predicate<ServerPlayer> allowed, ResourceType resource, float perTick) {

		public static Source free(Predicate<ServerPlayer> allowed) {
			return new Source(allowed, null, 0f);
		}

		private boolean lifts(ServerPlayer player, ResourcePool pool) {
			return allowed.test(player) && (resource == null || pool.isEnabled(resource) && pool.get(resource) > 0f);
		}
	}

	private static final List<Source> OTHERS = new ArrayList<>();

	public static void addSource(Source source) {
		OTHERS.add(source);
	}

	private static Source otherSource(ServerPlayer player, ResourcePool pool) {
		for (Source s : OTHERS) {
			if (s.lifts(player, pool)) return s;
		}
		return null;
	}

	private HoverFlight() {
	}

	/** Batched update, called every {@code period} ticks after the resource pool regenerated. */
	public static void update(ServerPlayer player, int period) {
		drive(player, period);
		// Told while standing too: one's own game then shows the take-off without waiting for the server.
		boolean powered = !player.isSpectator() && player.getAbilities().mayfly
				&& (IronManAbilities.suitOffers(player, IronManAbilities.HOVER)
				|| otherSource(player, player.getAttachedOrCreate(McuAttachments.RESOURCES)) != null);
		int state = !powered ? 0 : player.getAbilities().flying ? 2 : 1;
		if (player.getAttachedOrElse(McuAttachments.HERO_FLIGHT, 0) != state) player.setAttached(McuAttachments.HERO_FLIGHT, state);
	}

	private static void drive(ServerPlayer player, int period) {
		Abilities abilities = player.getAbilities();
		if (player.isCreative() || player.isSpectator()) {
			speed(player, SuitTraits.WALK_IN_THE_AIR);
			return;
		}
		ice(player, period);

		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		ResourcePool pool = caster.resources();
		boolean suit = canFly(player, pool);
		Source other = suit ? null : otherSource(player, pool);
		if (abilities.flying && other != null) {
			if (other.resource() != null) pool = pool.add(other.resource(), -other.perTick() * period);
			caster.setResources(pool);
		} else if (abilities.flying && suit) {
			float saving = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.COST));
			float cooling = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.HEAT));
			if (Artillery.isFiring(player)) cooling = 0f; // all of it comes at the end
			float cooled = PlayerCaster.cooling(player);
			ResourcePool drained = pool.add(ResourceType.ARC_ENERGY, -ARC_PER_TICK * SuitTraits.of(player, SuitPiece.BOOTS).drain() * saving * period / PlayerCaster.worth(player))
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
		return IronManAbilities.suitOffers(player, IronManAbilities.HOVER)
				&& !ICED.contains(player.getUUID())
				&& pool.get(ResourceType.ARC_ENERGY) > 0f
				&& !pool.isSaturated(ResourceType.OVERHEAT);
	}
}
