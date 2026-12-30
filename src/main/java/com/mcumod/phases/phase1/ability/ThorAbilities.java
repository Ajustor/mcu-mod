package com.mcumod.phases.phase1.ability;

import com.mcumod.core.McuSounds;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Thor's powers: all but calling it need Mjolnir or Stormbreaker in hand, and that it obeys (see {@link Worthiness}). */
public final class ThorAbilities {

	public static final String PATH = "thor";

	/** Sneak + left click, on no key: see {@link ThrowableWeapon}. */
	public static final AbilityId THROW = AbilityId.mcu("mjolnir_throw");
	public static final AbilityId STRIKE = AbilityId.mcu("lightning_strike");
	public static final AbilityId FLIGHT = AbilityId.mcu("hammer_flight");
	public static final AbilityId STORM = AbilityId.mcu("thunderstorm");
	/** What is on the keys of whoever is without the weapon: calls it back ({@link HammerCall}). */
	public static final AbilityId CALL = AbilityId.mcu("mjolnir_call");
	/** What {@link #FLIGHT} ends with when Stormbreaker is flown at the ground ({@link ThunderDive}). Names the gesture. */
	public static final AbilityId DIVE = AbilityId.mcu("thunder_dive");
	/** Passive: lightning jumps to more enemies. */
	public static final String CHAIN = "chain_lightning";

	static final double STRIKE_RANGE = 40;

	private ThorAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Throw());
		registry.register(new Call());
		registry.register(new Strike());
		registry.register(new Flight());
		registry.register(new Storm());
		ThorTactics.register(registry);
		ThorFlight.register();
	}

	public static boolean wields(Player player) {
		return hand(player) != null;
	}

	/** The hand holding a weapon of Thor that obeys, or null. */
	public static InteractionHand hand(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).getItem() instanceof ThorWeaponItem weapon && weapon.obeys(player)) return hand;
		}
		return null;
	}

	/** Of the weapon in hand: only while {@link #wields}. */
	static ThorWeaponItem.Might might(Player player) {
		return ((ThorWeaponItem) player.getItemInHand(hand(player)).getItem()).might();
	}

	static void shock(ServerPlayer player, ServerLevel level, ThorWeaponItem.Might might, LivingEntity target, float damage) {
		shock(player, level, might, target, damage, Float.MAX_VALUE);
	}

	/** @param most what a player feels of it at most */
	static void shock(ServerPlayer player, ServerLevel level, ThorWeaponItem.Might might, LivingEntity target, float damage, float most) {
		if (Mark85Weapons.absorbs(target)) return;
		float all = HeroPowers.damage(player, PATH, damage) * ThorTactics.lightning(player);
		float felt = target instanceof Player ? Math.min(all * might.players(), most) : all;
		ThorTactics.lightning(() -> Combat.burn(target, level, player.damageSources().playerAttack(player), felt));
	}

	static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** A bolt from the sky: only visual, so it neither burns the scenery nor turns villagers into witches. */
	static void bolt(ServerPlayer player, ServerLevel level, ThorWeaponItem.Might might, Vec3 at, double radius, float damage, Predicate<LivingEntity> spare) {
		light(player, level, at);
		Mark85Weapons.struck(level, at, radius);
		Predicate<LivingEntity> spared = spare.or(TeamCombos.lightning(player, at));
		List<LivingEntity> hit = Combat.inRadius(player, at, radius).stream().filter(spared.negate()).toList();
		for (LivingEntity e : hit) shock(player, level, might, e, damage);
		if (!hit.isEmpty()) chain(player, level, might, hit.getFirst(), damage * 0.5f, spared);
	}

	static void light(ServerPlayer player, ServerLevel level, Vec3 at) {
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) return;
		bolt.snapTo(at);
		bolt.setCause(player);
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);
		level.playSound(null, at.x, at.y, at.z, McuSounds.LIGHTNING, SoundSource.PLAYERS, 2f, 1f);
	}

	/** Lightning jumping from {@code from} to the nearest enemies: one per rank of Chain Lightning, more with Stormbreaker. */
	public static void chain(ServerPlayer player, ServerLevel level, ThorWeaponItem.Might might, LivingEntity from, float damage, Predicate<LivingEntity> spare) {
		int jumps = HeroPowers.rank(player, CHAIN) + might.jumps();
		sparks(level, from.getBoundingBox().getCenter());
		for (LivingEntity next : Combat.inRadius(player, from.position(), ThorTactics.jump(player, might.reach()))) {
			if (jumps <= 0) return;
			if (next == from || spare.test(next)) continue;
			jumps--;
			Vec3 a = from.getBoundingBox().getCenter();
			Vec3 b = next.getBoundingBox().getCenter();
			for (double t = 0; t <= 1; t += 0.08) sparks(level, a.lerp(b, t));
			shock(player, level, might, next, damage);
		}
	}

	private static void sparks(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.08, 0.08, 0.08, 0.02);
	}

	/** Throws the weapon that click is for, if it obeys. */
	private static final class Throw extends PlayerAbility {
		Throw() {
			super(THROW, PATH, stamina(20f, 20));
		}

		@Override
		protected boolean canUse(Player player) {
			InteractionHand hand = ThrowableWeapon.hand(player);
			return hand != null && player.getItemInHand(hand).getItem() instanceof ThorWeaponItem weapon && weapon.obeys(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			InteractionHand hand = ThrowableWeapon.hand(player);
			ThorWeaponItem.Might might = ((ThorWeaponItem) player.getItemInHand(hand).getItem()).might();
			float spun = HammerSpin.ticks(player, hand);
			ThrownMjolnir thrown = new ThrownMjolnir(level, player, player.getItemInHand(hand).copy());
			thrown.configure(HeroPowers.damage(player, PATH, might.thrown()), might.bounces());
			thrown.charge(spun);
			thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, SpunThrow.PLAIN_SPEED * SpunThrow.after(spun).speed(), 0.1f);
			HammerSpin.stop(player);
			player.setItemInHand(hand, ItemStack.EMPTY);
			level.addFreshEntity(thrown);
			HammerCall.update(player);
			return true;
		}
	}

	/** Calls the weapon back: free, without a cooldown, and no practice either. */
	private static final class Call extends PlayerAbility {
		Call() {
			super(CALL, PATH, AbilityCost.FREE);
		}

		@Override
		protected boolean canUse(Player player) {
			return HammerCall.canCall(player);
		}

		@Override
		public boolean endPrevious(AbilityContext ctx) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(HammerCall::call);
			return true;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return false;
		}
	}

	/** Calls lightning on the block or enemy looked at. */
	private static final class Strike extends PlayerAbility {
		Strike() {
			super(STRIKE, PATH, stamina(30f, 50));
		}

		@Override
		protected boolean canUse(Player player) {
			return wields(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, ThorTactics.range(player, STRIKE_RANGE));
			List<LivingEntity> aimed = Combat.alongBeam(player, end, 0.6);
			ThorWeaponItem.Might might = might(player);
			LivingEntity target = aimed.isEmpty() ? null : aimed.getFirst(), friend = Mark85Weapons.conductor(player, end);
			if (friend != null && (target == null || friend.distanceToSqr(player) < target.distanceToSqr(player))) target = friend;
			bolt(player, level, might, target == null ? end : target.position(), 2.5, might.bolt(), e -> false);
			return true;
		}
	}

	/** Spin the hammer, let go, hold on. */
	private static final class Flight extends PlayerAbility {
		Flight() {
			super(FLIGHT, PATH, stamina(25f, 25));
		}

		@Override
		protected boolean canUse(Player player) {
			return wields(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (ThunderDive.start(player)) return true;
			player.setDeltaMovement(player.getLookAngle().scale(1.9).add(0, 0.35, 0));
			player.syncVelocity = true; // also tells the player himself, who owns his own movement
			FallGuard.protect(player, 100);
			return true;
		}
	}

	/** Hold to gather the storm (1 s), then a bolt on a nearby enemy every quarter second. */
	private static final class Storm extends PlayerAbility.Channeled {
		private static final double RADIUS = 18;

		Storm() {
			super(STORM, PATH, stamina(30f, 400), stamina(0.9f, 0), 20);
		}

		@Override
		protected boolean canUse(Player player) {
			return wields(player);
		}

		@Override
		protected float skips(Player player) {
			return HeroPowers.rank(player, ThorTactics.INSTANT) > 0 ? 1f : 0f;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % 5 != 1) return true;
			double radius = ThorTactics.range(player, RADIUS);
			List<LivingEntity> near = Combat.inRadius(player, player.position(), radius).stream()
					.filter(e -> e instanceof net.minecraft.world.entity.monster.Enemy).toList();
			Vec3 at;
			if (near.isEmpty()) {
				double angle = level.getRandom().nextDouble() * Math.PI * 2;
				double distance = 5 + level.getRandom().nextDouble() * (radius - 6);
				int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
				int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
				at = new Vec3(x + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5);
			} else {
				at = near.get(level.getRandom().nextInt(near.size())).position();
			}
			// Nobody aims a storm: villagers, golems and pets are spared.
			bolt(player, level, might(player), at, 2.5, might(player).storm(), e -> !(e instanceof net.minecraft.world.entity.monster.Enemy));
			return true;
		}
	}
}
