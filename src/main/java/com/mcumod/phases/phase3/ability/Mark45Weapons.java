package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase3.entity.SwarmDart;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Equipment of the Mark 45, for a sky full of machines: F.R.I.D.A.Y. aims at everyone at once, and both hands at one. */
public final class Mark45Weapons {

	public static final AbilityId DARTS = AbilityId.mcu("swarm_darts");
	public static final AbilityId BEAM = AbilityId.mcu("converging_beam");

	public static final int VOLLEY = 8;
	/** However few there are, no one gets the whole volley. */
	public static final int EACH = 3;
	public static final double DART_RANGE = 26, BEAM_RANGE = 28;
	private static final float DART = 4.5f, DART_PLAYERS = 0.35f, BEAM_PLAYERS = 0.1f; // held to the end, it leaves a player standing
	private static final int BEAM_MAX = 90;

	/** Whom each one's hands are on, and for how many ticks. */
	private record Focus(LivingEntity target, int ticks) {
	}

	private static final Map<ServerPlayer, Focus> FOCUS = new WeakHashMap<>();

	private Mark45Weapons() {
	}

	static void register(AbilityRegistry registry) {
		HeroHealth.add("mark45", 22);
		SuitTraits.add("mark45", SuitTraits.flight(0.075f, 0.55f, true, 0.06));
		registry.register(new Darts());
		registry.register(new Beam());
	}

	/** Which target each dart of a volley is for: one each, then round again, never more than {@link #EACH}. */
	public static List<Integer> share(int targets) {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; targets > 0 && i < Math.min(VOLLEY, targets * EACH); i++) out.add(i % targets);
		return out;
	}

	/** Damage of a beam, every other tick, once it has been on the same target for so long: from 1 to 3 in two seconds. */
	public static float focused(int ticks) {
		return 1f + 2f * Math.min(1f, ticks / 40f);
	}

	/** Those who are after somebody, not the cow behind them; and whoever is looked at. */
	private static List<LivingEntity> foes(ServerPlayer player) {
		LivingEntity aimed = Phase3SuitWeapons.aimed(player, DART_RANGE);
		List<LivingEntity> foes = new ArrayList<>();
		if (aimed != null) foes.add(aimed);
		for (LivingEntity e : Combat.inRadius(player, player.getEyePosition(), DART_RANGE)) {
			boolean hostile = e instanceof Enemy || e instanceof Player || e == player.getLastHurtByMob() || e instanceof Mob mob && mob.getTarget() == player;
			if (e != aimed && hostile && foes.size() < VOLLEY && player.hasLineOfSight(e)) foes.add(e);
		}
		return foes;
	}

	private static final class Darts extends PlayerAbility {
		Darts() {
			super(DARTS, IronManAbilities.PATH, SuitWeapons.arc(130f, 12f, 130));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, DARTS);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> foes = foes(player);
			if (foes.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			List<Integer> share = share(foes.size());
			Vec3 side = Vec3.directionFromRotation(0f, player.getYRot() + 90f);
			for (int i = 0; i < share.size(); i++) {
				double fan = share.size() == 1 ? 0 : 2.0 * i / (share.size() - 1) - 1;
				SwarmDart dart = new SwarmDart(level, player, foes.get(share.get(i)), HeroPowers.damage(player, IronManAbilities.PATH, DART), DART_PLAYERS);
				dart.setPos(player.getEyePosition().add(side.scale(Math.signum(fan + 0.01) * 0.45)).add(0, 0.05, 0));
				dart.setDeltaMovement(side.scale(fan * 0.55).add(player.getLookAngle().scale(0.35)).add(0, 0.5 - 0.15 * Math.abs(fan), 0));
				level.addFreshEntity(dart);
			}
			return true;
		}
	}

	/** Both palms on the same enemy: weak at first, it burns deeper the longer it stays on them. */
	private static final class Beam extends PlayerAbility.Channeled {
		Beam() {
			super(BEAM, IronManAbilities.PATH, SuitWeapons.arc(50f, 5f, 90), SuitWeapons.arc(2.5f, 0.5f, 0), 6, BEAM_MAX);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, BEAM);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			LivingEntity target = Combat.alongBeam(player, Combat.lookEnd(player, BEAM_RANGE), 0.35).stream().findFirst().orElse(null);
			Focus before = FOCUS.get(player);
			int on = target != null && before != null && before.target == target ? before.ticks + 1 : 0;
			FOCUS.put(player, new Focus(target, on));
			if (target != null && tick % 2 == 0) Combat.burn(target, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, focused(on), BEAM_PLAYERS));
			return canUse(player);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(FOCUS::remove);
		}
	}
}
