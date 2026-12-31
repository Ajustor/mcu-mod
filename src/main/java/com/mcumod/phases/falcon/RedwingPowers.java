package com.mcumod.phases.falcon;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.story.entity.Trooper;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What the drone is asked to do: to go, to come back, and to jam every gun around it. */
public final class RedwingPowers {

	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id("redwing"));
	public static final EntityType<Redwing> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<Redwing>of(Redwing::new, MobCategory.MISC).sized(0.8f, 0.3f).clientTrackingRange(10).updateInterval(2).noSave().fireImmune().build(KEY));

	private static final double FAR = 36, NEAR = 160, JAMS = 10;
	private static final int JAMMED = 120;
	/** Whose guns do not answer, and until when. */
	private static final Map<LivingEntity, Long> SILENT = new WeakHashMap<>();

	private RedwingPowers() {
	}

	static void register() {
		EnergyShot.silenced = one -> {
			Long until = SILENT.get(one);
			return until != null && one.level().getGameTime() < until;
		};
		HeroPowers.temper(Falcon.PATH, player -> HeroPowers.rank(player, Falcon.PILOT) > 0 ? 0.9 : 1);
	}

	static void forget() {
		SILENT.clear();
	}

	/** Those of that player that are out. Both sides. */
	public static List<Redwing> of(Player player) {
		return player.level().getEntitiesOfClass(Redwing.class, player.getBoundingBox().inflate(NEAR), one -> !one.isRemoved() && one.owner() == player);
	}

	static final class Send extends Falcon.Power {
		Send() {
			super(Falcon.REDWING, 20);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<Redwing> out = of(player);
			if (!out.isEmpty()) {
				out.forEach(Redwing::recall);
				return true;
			}
			Vec3 eye = player.getEyePosition(), post = Combat.lookEnd(player, FAR);
			post = post.subtract(post.subtract(eye).normalize().scale(1.5)).add(0, 2.5, 0);
			for (int i = 0; i <= Math.min(1, HeroPowers.rank(player, Falcon.SECOND)); i++) Redwing.send(level, player, post, i);
			FalconFlight.sound(player, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.7f, 1.6f);
			return true;
		}
	}

	static final class Jam extends Falcon.Power {
		Jam() {
			super(Falcon.JAM, 400);
		}

		@Override
		protected boolean canUse(Player player) {
			return Falcon.isReady(player) && !of(player).isEmpty();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			double reach = JAMS + 2 * HeroPowers.rank(player, Falcon.RANGE);
			long until = level.getGameTime() + JAMMED;
			for (Redwing drone : of(player)) {
				for (LivingEntity one : Combat.inRadius(player, drone.position(), reach)) {
					if (one instanceof Player || Combat.isFriend(player, one)) continue;
					SILENT.put(one, until);
					boolean machine = BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).getPath().startsWith("ultron");
					if (machine || one instanceof Trooper) one.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, JAMMED, Combat.isMassive(one) ? 0 : machine ? 3 : 1, false, false), player);
				}
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, drone.getX(), drone.getY(), drone.getZ(), 60, reach / 3, 0.6, reach / 3, 0.2);
				level.playSound(null, drone.blockPosition(), SoundEvents.BEACON_DEACTIVATE, player.getSoundSource(), 1.2f, 1.8f);
			}
			return true;
		}
	}
}
