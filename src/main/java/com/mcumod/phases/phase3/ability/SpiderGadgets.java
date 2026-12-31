package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.entity.ScoutDrone;
import com.mcumod.phases.phase3.entity.WebGrenade;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What Stark put in the suits of Spider-Man besides the webs. One key chooses, another uses what was chosen, as with the
 * weapons of the Mark 50. The bare web-shooters have none of it.
 */
public final class SpiderGadgets {

	/** In the order the key goes through them. */
	public enum Gadget {
		ELECTRIC_WEB, WEB_GRENADE, SCOUT_DRONE;

		public final AbilityId id = AbilityId.mcu(name().toLowerCase(java.util.Locale.ROOT));
		private static final Gadget[] ALL = values();

		public static Gadget of(Player player) {
			return at(player.getAttachedOrElse(McuAttachments.SPIDER_GADGET, 0));
		}

		/** Round and round, both ways. */
		public static Gadget at(int index) {
			return ALL[Math.floorMod(index, ALL.length)];
		}
	}

	public static final AbilityId SWITCH = AbilityId.mcu("gadget_switch");

	public static final double SHOCK_RANGE = 24, ARC_RANGE = 3.5, BURST_RADIUS = 3.5, DRONE_RANGE = 24;
	/** How many the current jumps to. */
	public static final int ARCS = 3;
	/** Share of the damage left against another player, and of the time in webs. */
	private static final float PLAYERS = 0.5f;

	private SpiderGadgets() {
	}

	static void register(AbilityRegistry registry) {
		Renunciation.ends(SpiderAbilities.PATH, player -> {
			for (ScoutDrone drone : player.level().getEntities(Phase3Entities.SCOUT_DRONE, d -> d.owner() == player)) drone.recall();
		});
		registry.register(new Switch());
		registry.register(new Electric());
		registry.register(new Grenade());
		registry.register(new Drone());
	}

	private static boolean equipped(Player player) {
		return SpiderAbilities.spider(player) && SpiderAbilities.suited(player);
	}

	private static float damage(ServerPlayer player, LivingEntity target, float base) {
		return HeroPowers.damage(player, SpiderAbilities.PATH, base) * (target instanceof Player ? PLAYERS : 1);
	}

	/** Another player gets out of these twice as fast. */
	public static int hold(boolean player, int ticks) {
		return player ? Math.round(ticks * PLAYERS) : ticks;
	}

	private static void wrap(ServerPlayer player, LivingEntity target, int ticks) {
		SpiderAbilities.bind(player, target, hold(target instanceof Player, ticks));
	}

	/** Whom the current jumps to from there. Both sides ask. */
	public static List<LivingEntity> arcs(Player player, LivingEntity from) {
		return Combat.inRadius(player, from.getBoundingBox().getCenter(), ARC_RANGE).stream().filter(e -> e != from).limit(ARCS).toList();
	}

	/** A web grenade opens there. */
	public static void burst(ServerPlayer player, ServerLevel level, Vec3 at) {
		TeamCombos.later(player, Gadget.WEB_GRENADE.id, () -> {
			for (LivingEntity e : Combat.inRadius(player, at, BURST_RADIUS)) {
				e.hurtServer(level, player.damageSources().playerAttack(player), damage(player, e, 2f));
				wrap(player, e, 70);
			}
		});
		level.sendParticles(ParticleTypes.ITEM_COBWEB, at.x, at.y + 0.3, at.z, 120, 1.4, 0.6, 1.4, 0.12);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 14, 0.6, 0.2, 0.6, 0.08);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.COBWEB_BREAK, SoundSource.PLAYERS, 1.2f, 0.7f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.5f, 1.8f);
	}

	private abstract static class Tool extends PlayerAbility {
		private final Gadget gadget;

		Tool(Gadget gadget, AbilityCost cost) {
			super(gadget.id, SpiderAbilities.PATH, cost);
			this.gadget = gadget;
		}

		@Override
		protected boolean canUse(Player player) {
			return equipped(player) && Gadget.of(player) == gadget;
		}
	}

	/** A web with a current in it, that jumps to whoever stands close. */
	private static final class Electric extends Tool {
		Electric() {
			super(Gadget.ELECTRIC_WEB, SpiderAbilities.stamina(18f, 60));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = SpiderAbilities.aimed(player, SHOCK_RANGE);
			if (target == null) return true; // the web flies all the same
			List<LivingEntity> others = arcs(player, target);
			shock(player, level, target, 6f, 60);
			for (LivingEntity e : others) shock(player, level, e, 3.5f, 35);
			return true;
		}

		private static void shock(ServerPlayer player, ServerLevel level, LivingEntity target, float damage, int ticks) {
			target.hurtServer(level, player.damageSources().playerAttack(player), damage(player, target, damage));
			wrap(player, target, ticks);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.5), target.getZ(), 16, 0.3, 0.5, 0.3, 0.25);
		}
	}

	private static final class Grenade extends Tool {
		Grenade() {
			super(Gadget.WEB_GRENADE, SpiderAbilities.stamina(22f, 100));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			WebGrenade grenade = new WebGrenade(level, player);
			grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), -6f, 1.25f, 0.2f);
			return level.addFreshEntity(grenade);
		}
	}

	/** Sent where one looks; called back by the same key. */
	private static final class Drone extends Tool {
		Drone() {
			super(Gadget.SCOUT_DRONE, SpiderAbilities.stamina(12f, 30));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<? extends ScoutDrone> out = level.getEntities(com.mcumod.phases.phase3.entity.Phase3Entities.SCOUT_DRONE, d -> d.owner() == player);
			if (!out.isEmpty()) {
				out.forEach(ScoutDrone::recall);
				return true;
			}
			// A little short of the wall, and above the ground.
			Vec3 end = Combat.lookEnd(player, DRONE_RANGE);
			return level.addFreshEntity(new ScoutDrone(level, player, end.subtract(player.getLookAngle().scale(0.8)).add(0, 0.6, 0)));
		}
	}

	/** Next gadget; the one before when crouching. */
	private static final class Switch extends PlayerAbility {
		Switch() {
			super(SWITCH, SpiderAbilities.PATH, AbilityCost.free(4));
		}

		@Override
		protected boolean canUse(Player player) {
			return equipped(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Gadget next = Gadget.at(Gadget.of(player).ordinal() + (player.isShiftKeyDown() ? -1 : 1));
			player.setAttached(McuAttachments.SPIDER_GADGET, next.ordinal());
			player.sendOverlayMessage(Component.translatable("skill.mcu." + next.id.path()));
			return true;
		}
	}
}
