package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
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

	/** Per-tick drain while flying (regen +1.5 → net -1/tick: ~50 s of flight from a full reactor). */
	public static final float ARC_PER_TICK = 2.5f;
	/** Per-tick heat while flying (cooling -0.4 → net +0.15/tick: overheats after ~33 s of continuous flight). */
	public static final float HEAT_PER_TICK = 0.55f;
	private static final int SLOW_FALL_TICKS = 80;

	/** Another way to fly (Cloak of Levitation): who may, and what a tick in the air costs. */
	public record Source(Predicate<ServerPlayer> allowed, ResourceType resource, float perTick) {
	}

	private static final List<Source> OTHERS = new ArrayList<>();

	public static void addSource(Source source) {
		OTHERS.add(source);
	}

	private static Source otherSource(ServerPlayer player, ResourcePool pool) {
		for (Source s : OTHERS) {
			if (s.allowed().test(player) && pool.isEnabled(s.resource()) && pool.get(s.resource()) > 0f) return s;
		}
		return null;
	}

	private HoverFlight() {
	}

	/** Batched update, called every {@code period} ticks after the resource pool regenerated. */
	public static void update(ServerPlayer player, int period) {
		if (player.isCreative() || player.isSpectator()) return;
		Abilities abilities = player.getAbilities();

		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		boolean suit = canFly(player, pool);
		Source other = suit ? null : otherSource(player, pool);
		if (abilities.flying && other != null) {
			pool = pool.add(other.resource(), -other.perTick() * period);
			player.setAttached(McuAttachments.RESOURCES, pool);
		} else if (abilities.flying && suit) {
			float saving = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.COST));
			float cooling = 1f - Math.min(0.75f, HeroPowers.bonus(player, IronManAbilities.PATH, Passive.HEAT));
			ResourcePool drained = pool.add(ResourceType.ARC_ENERGY, -ARC_PER_TICK * saving * period)
					.add(ResourceType.OVERHEAT, HEAT_PER_TICK * cooling * period);
			player.setAttached(McuAttachments.RESOURCES, drained);
			pool = drained;
		}

		boolean allowed = canFly(player, pool) || otherSource(player, pool) != null;
		if (allowed == abilities.mayfly) return;
		if (!allowed && abilities.flying && !player.onGround()) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS, 0, false, false, true));
		}
		abilities.mayfly = allowed;
		if (!allowed) abilities.flying = false;
		player.onUpdateAbilities();
	}

	public static boolean canFly(ServerPlayer player, ResourcePool pool) {
		return player.getAttachedOrCreate(McuAttachments.HERO_PROFILE).ironMan()
				&& IronManAbilities.suitOffers(player, IronManAbilities.HOVER)
				&& pool.get(ResourceType.ARC_ENERGY) > 0f
				&& !pool.isSaturated(ResourceType.OVERHEAT);
	}
}
