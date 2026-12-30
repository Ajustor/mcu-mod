package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Wasp. The same particles as Ant-Man, so the same path and the same size ({@link AntAbilities}, {@link PymSize}), but
 * wings and stingers where he has giants and ants. The wings only carry somebody small.
 */
public final class WaspAbilities {

	public static final AbilityId STING = AbilityId.mcu("wasp_sting");
	public static final AbilityId DIVE = AbilityId.mcu("wasp_dive");
	public static final double STING_RANGE = 20;
	/** Two bolts, one from each wrist. */
	private static final float BOLT = 7f, RAM = 9f, PLAYERS = 0.5f;
	/** More than one gets back by breathing: a minute and a half at most. */
	private static final float WINGS = 0.56f;
	private static final int RAMS = 12;
	private static final double REACH = 0.9;

	/** Somebody small going through a crowd: until when, from where, and who has already felt it. */
	private static final class Ram {
		private final long until;
		private final Set<LivingEntity> hit = new HashSet<>();
		private Vec3 last;

		private Ram(long until, Vec3 last) {
			this.until = until;
			this.last = last;
		}
	}

	private static final Map<ServerPlayer, Ram> RAMMING = new WeakHashMap<>();

	private WaspAbilities() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Sting());
		registry.register(new Dive());
		HoverFlight.addSource(new HoverFlight.Source(WaspAbilities::flies, ResourceType.STAMINA, WINGS));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(RAMMING.keySet())) ram(player);
		});
	}

	public static boolean suited(Player player) {
		return SpiderAbilities.wears(player, Phase3Suits.WASP);
	}

	private static boolean able(Player player) {
		return suited(player) && AntAbilities.able(player);
	}

	/** Double space, once small. */
	private static boolean flies(ServerPlayer player) {
		return able(player) && PymSize.isSmall(player);
	}

	private static float damage(ServerPlayer player, LivingEntity target, float base) {
		return HeroPowers.damage(player, AntAbilities.PATH, base) * (target instanceof Player ? PLAYERS : 1);
	}

	private static void ram(ServerPlayer player) {
		Ram ram = RAMMING.get(player);
		if (player.isRemoved() || !player.isAlive() || !able(player) || player.level().getGameTime() > ram.until) {
			RAMMING.remove(player);
			return;
		}
		Vec3 now = player.position();
		if (now.distanceTo(ram.last) < 8) { // else taken elsewhere
			for (LivingEntity e : Combat.around(player, new AABB(ram.last, now).inflate(REACH + 1))) {
				AABB box = e.getBoundingBox().inflate(REACH);
				if (!box.contains(now) && box.clip(ram.last, now).isEmpty() || !ram.hit.add(e)) continue;
				Combat.burn(e, player.level(), player.damageSources().playerAttack(player), damage(player, e, RAM));
				Combat.knock(e, player.getLookAngle(), 0.9, 0.35);
			}
		}
		ram.last = now;
	}

	private static final class Sting extends PlayerAbility {
		Sting() {
			super(STING, AntAbilities.PATH, AntAbilities.stamina(8f, 14));
		}

		@Override
		protected boolean canUse(Player player) {
			return able(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Combat.alongBeam(player, Combat.lookEnd(player, STING_RANGE), 0.4).stream().findFirst().ifPresent(e -> {
				Combat.burn(e, level, player.damageSources().playerAttack(player), damage(player, e, BOLT) * AntTactics.sting(player));
				Combat.knock(e, player.getLookAngle(), 0.3, 0.08);
			});
			return true;
		}
	}

	/** Shrinks, and goes straight through whoever is ahead. */
	private static final class Dive extends PlayerAbility {
		Dive() {
			super(DIVE, AntAbilities.PATH, AntAbilities.stamina(22f, 100));
		}

		@Override
		protected boolean canUse(Player player) {
			return able(player) && AntAbilities.free(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!PymSize.isSmall(player)) PymSize.ask(player, PymSize.SMALL);
			RAMMING.put(player, new Ram(level.getGameTime() + RAMS, player.position()));
			player.setDeltaMovement(player.getLookAngle().scale(1.7).add(0, player.onGround() ? 0.15 : 0, 0));
			player.syncVelocity = true;
			FallGuard.protect(player, 100);
			return true;
		}
	}
}
