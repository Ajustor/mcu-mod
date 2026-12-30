package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase1.entity.MicroMissile;
import com.mcumod.phases.phase1.item.Phase1Items;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Equipment that belongs to one suit or another, after the films. It comes with the suit: none of it is in the skill
 * tree. Against players, each is weakened so that one full use takes about half their hearts at most.
 */
public final class SuitWeapons {

	public static final AbilityId SCRAP_ROCKET = AbilityId.mcu("scrap_rocket");
	public static final AbilityId SHOULDER_GUNS = AbilityId.mcu("shoulder_guns");
	public static final AbilityId WRIST_MISSILE = AbilityId.mcu("wrist_missile");
	public static final AbilityId FLARES = AbilityId.mcu("flares");
	public static final AbilityId OPEN_HELMET = AbilityId.mcu("open_helmet");
	public static final AbilityId WRIST_LASERS = AbilityId.mcu("wrist_lasers");
	public static final AbilityId HAND_LASERS = AbilityId.mcu("hand_lasers");
	public static final AbilityId GRENADES = AbilityId.mcu("grenades");
	public static final AbilityId SIDE_THRUSTERS = AbilityId.mcu("side_thrusters");
	public static final AbilityId FLANK_REPULSORS = AbilityId.mcu("flank_repulsors");

	public static final double GUN_RANGE = 28, GUN_ANGLE = 28;
	public static final int GUN_TARGETS = 3;
	public static final double LASER_RANGE = 20, LASER_ANGLE = 35;
	public static final double FLANK_RANGE = 9;
	private static final double FLARE_RANGE = 32;
	private static final int FLARE_TICKS = 80;

	/** Players mobs cannot aim at, until that game time. Server only. */
	private static final Map<UUID, Long> COVERED = new HashMap<>();

	private SuitWeapons() {
	}

	public static void register(AbilityRegistry registry) {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> COVERED.clear());
		registry.register(new Shot(SCRAP_ROCKET, HeavyMissile.Kind.ROCKET, 1.0, arc(80f, 15f, 200)));
		registry.register(new Shot(WRIST_MISSILE, HeavyMissile.Kind.WRIST, 1.6, arc(160f, 20f, 240)));
		registry.register(new ShoulderGuns());
		registry.register(new Flares());
		registry.register(new Helmet());
		registry.register(new Lasers(WRIST_LASERS, 30f, 0.25f, arc(150f, 25f, 40), true));
		registry.register(new Lasers(HAND_LASERS, 16f, 0.4f, arc(150f, 25f, 300), false));
		registry.register(new Grenades());
		registry.register(new SideThrusters());
		registry.register(new FlankRepulsors());
	}

	public static AbilityCost arc(float energy, float heat, int cooldown) {
		return new AbilityCost(ResourceType.ARC_ENERGY, energy, heat, cooldown);
	}

	/** Skill bonuses included; {@code players} is the share left against another player. */
	public static float damage(ServerPlayer attacker, LivingEntity target, float base, float players) {
		float full = HeroPowers.damage(attacker, IronManAbilities.PATH, base);
		return target instanceof Player ? full * players : full;
	}

	public static boolean isCovered(Entity entity) {
		Long until = entity.level().isClientSide() ? null : COVERED.get(entity.getUUID());
		return until != null && entity.level().getGameTime() < until;
	}

	/** One shot of a {@link HeavyMissile}, straight ahead from the forearm. */
	public static final class Shot extends PlayerAbility {
		private final HeavyMissile.Kind kind;
		private final double speed;

		public Shot(AbilityId id, HeavyMissile.Kind kind, double speed, AbilityCost cost) {
			super(id, IronManAbilities.PATH, cost);
			this.kind = kind;
			this.speed = speed;
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, id());
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			shoot(player, level, kind, player.getLookAngle().scale(speed));
			IronManAbilities.recoil(player, 0.2);
			return true;
		}
	}

	private static void shoot(ServerPlayer player, ServerLevel level, HeavyMissile.Kind kind, Vec3 velocity) {
		HeavyMissile missile = new HeavyMissile(level, player, kind, HeroPowers.damage(player, IronManAbilities.PATH, kind.damage));
		missile.setPos(player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.25, 0));
		missile.setDeltaMovement(velocity);
		level.addFreshEntity(missile);
	}

	/** Mark III: the guns that pop out of the shoulders, each burst on up to three targets at once. */
	private static final class ShoulderGuns extends PlayerAbility.Channeled {
		ShoulderGuns() {
			super(SHOULDER_GUNS, IronManAbilities.PATH, arc(30f, 4f, 60), arc(3.5f, 0.6f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, SHOULDER_GUNS);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % 2 != 1) return true;
			List<LivingEntity> targets = Combat.inCone(player, GUN_RANGE, GUN_ANGLE);
			for (LivingEntity e : targets.subList(0, Math.min(GUN_TARGETS, targets.size()))) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), damage(player, e, 1.2f, 0.2f));
			}
			return true;
		}
	}

	/** Mark III and IV: homing missiles lose their target, and mobs lose sight of the wearer for a while. */
	private static final class Flares extends PlayerAbility {
		Flares() {
			super(FLARES, IronManAbilities.PATH, arc(50f, 0f, 240));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, FLARES);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			long now = level.getGameTime();
			COVERED.values().removeIf(until -> until < now);
			COVERED.put(player.getUUID(), now + FLARE_TICKS);
			var around = player.getBoundingBox().inflate(FLARE_RANGE);
			level.getEntitiesOfClass(MicroMissile.class, around).forEach(m -> m.loseTarget(player));
			level.getEntitiesOfClass(Mob.class, around, m -> m.getTarget() == player).forEach(m -> m.setTarget(null));
			return true;
		}
	}

	/** Mark IV: the helmet comes off by hand. */
	private static final class Helmet extends PlayerAbility {
		Helmet() {
			super(OPEN_HELMET, IronManAbilities.PATH, arc(0f, 0f, 10));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, OPEN_HELMET);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return SuitTraits.toggleHelmet(player);
		}
	}

	/** One sweep that cuts everything in front. The Mark VI burns its cartridges doing so: the gantry fits new ones. */
	private static final class Lasers extends PlayerAbility {
		private final float power, players;
		private final boolean once;

		Lasers(AbilityId id, float power, float players, AbilityCost cost, boolean once) {
			super(id, IronManAbilities.PATH, cost);
			this.power = power;
			this.players = players;
			this.once = once;
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, id());
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
			if (once && chest.has(Phase1Items.SPENT_LASERS)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.lasers_spent"));
				return false;
			}
			for (LivingEntity e : Combat.inCone(player, LASER_RANGE, LASER_ANGLE)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), damage(player, e, power, players));
			}
			if (once) chest.set(Phase1Items.SPENT_LASERS, true);
			return true;
		}
	}

	/** Mark VI: three grenades lobbed in a fan. */
	private static final class Grenades extends PlayerAbility {
		Grenades() {
			super(GRENADES, IronManAbilities.PATH, arc(110f, 12f, 120));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, GRENADES);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (int i = -1; i <= 1; i++) {
				shoot(player, level, HeavyMissile.Kind.GRENADE, player.getLookAngle().yRot(i * 0.16f).scale(0.9).add(0, 0.22, 0));
			}
			return true;
		}
	}

	/** Mark IX: a burst sideways, the way the player is moving; straight back when standing still. */
	private static final class SideThrusters extends PlayerAbility {
		SideThrusters() {
			super(SIDE_THRUSTERS, IronManAbilities.PATH, arc(25f, 3f, 25));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, SIDE_THRUSTERS);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Input in = player.getLastClientInput();
			Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
			Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
			Vec3 way = ahead.scale((in.forward() ? 1 : 0) - (in.backward() ? 1 : 0)).add(left.scale((in.left() ? 1 : 0) - (in.right() ? 1 : 0)));
			if (way.lengthSqr() < 0.1) way = ahead.scale(-1);
			IronManAbilities.launch(player, way.normalize().scale(0.9).add(0, player.onGround() ? 0.2 : 0, 0));
			return true;
		}
	}

	/** Mark X: the repulsors along its sides clear everything around it. */
	private static final class FlankRepulsors extends PlayerAbility {
		FlankRepulsors() {
			super(FLANK_REPULSORS, IronManAbilities.PATH, arc(120f, 16f, 80));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, FLANK_REPULSORS);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inRadius(player, player.position().add(0, 1, 0), FLANK_RANGE)) {
				if (!player.hasLineOfSight(e)) continue;
				e.hurtServer(level, player.damageSources().playerAttack(player), damage(player, e, 8f, 0.6f));
				Combat.knock(e, e.position().subtract(player.position()), 0.9, 0.3);
			}
			return true;
		}
	}
}
