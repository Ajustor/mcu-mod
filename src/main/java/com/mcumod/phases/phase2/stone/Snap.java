package com.mcumod.phases.phase2.stone;

import com.mcumod.McuMod;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.entity.Asgardian;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;

/**
 * Half of all living things, in every world, wherever something is loaded: one out of two, players, animals and monsters
 * alike. They are chosen at once, then turn to dust little by little.
 */
public final class Snap {

	/** Bosses, machines and bodies without anybody inside. */
	public static final TagKey<EntityType<?>> SPARED = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("snap_proof"));
	public static final ResourceKey<DamageType> DUST = ResourceKey.create(Registries.DAMAGE_TYPE, McuMod.id("snap"));
	private static final int LASTS = 80;

	private record Doomed(LivingEntity who, int when) {
	}

	private static final Map<MinecraftServer, List<Doomed>> DOOMED = new HashMap<>();

	private Snap() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Doomed> doomed = DOOMED.get(server);
			if (doomed == null) return;
			int now = server.getTickCount();
			doomed.removeIf(one -> {
				if (now < one.when()) return false;
				dust(one.who());
				return true;
			});
			if (doomed.isEmpty()) DOOMED.remove(server);
		});
		// Nobody escapes by closing the game: those left go at once, before the worlds are saved.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			List<Doomed> doomed = DOOMED.remove(server);
			if (doomed != null) for (Doomed one : doomed) if (!(one.who() instanceof ServerPlayer)) dust(one.who());
		});
	}

	/** Exactly half of them, drawn at random; the odd one is lucky. */
	static <T> List<T> half(List<T> living, RandomGenerator random) {
		List<T> drawn = new ArrayList<>(living);
		Collections.shuffle(drawn, java.util.Random.from(random));
		return drawn.subList(0, drawn.size() / 2);
	}

	private static boolean counts(Entity entity, ServerPlayer bearer) {
		if (entity == bearer || !(entity instanceof LivingEntity living) || !living.isAlive()) return false;
		if (entity instanceof ServerPlayer player) return !player.isCreative() && !player.isSpectator();
		return entity instanceof Mob && !entity.is(SPARED) && !(entity instanceof Asgardian one && one.role().gatekeeper());
	}

	/** @return how many are gone */
	static int of(ServerPlayer bearer) {
		MinecraftServer server = bearer.level().getServer();
		com.mcumod.phases.multiverse.Rifts.snapped(server);
		List<LivingEntity> living = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity entity : level.getAllEntities()) if (counts(entity, bearer)) living.add((LivingEntity) entity);
		}
		List<LivingEntity> half = half(living, new java.util.SplittableRandom());
		List<Doomed> doomed = DOOMED.computeIfAbsent(server, s -> new ArrayList<>());
		int now = server.getTickCount();
		for (LivingEntity one : half) doomed.add(new Doomed(one, now + 20 + bearer.getRandom().nextInt(LASTS)));
		Component news = Component.translatable("message.mcu.snapped", bearer.getDisplayName(), half.size());
		server.getPlayerList().getPlayers().forEach(player -> player.sendSystemMessage(news));

		if (SyntheticBody.is(bearer)) return half.size(); // nothing to burn in there
		// The gauntlet spares its bearer, barely; the Mark 85 a little better.
		bearer.setHealth(Math.min(bearer.getHealth(), NanoGauntlet.snapped(bearer, 2f)));
		bearer.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 2, false, false));
		bearer.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 400, 2, false, false));
		bearer.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false));
		return half.size();
	}

	private static void dust(LivingEntity one) {
		if (one.isRemoved() || !one.isAlive() || !(one.level() instanceof ServerLevel level)) return;
		BlockPos at = one.blockPosition();
		double w = one.getBbWidth() / 2, h = one.getBbHeight() / 2;
		level.sendParticles(ParticleTypes.ASH, one.getX(), one.getY() + h, one.getZ(), 90, w, h / 1.5, w, 0.02);
		level.sendParticles(ParticleTypes.SMOKE, one.getX(), one.getY() + h, one.getZ(), 14, w, h / 1.5, w, 0.01);
		level.playSound(null, at, net.minecraft.sounds.SoundEvents.SAND_BREAK, one.getSoundSource(), 0.8f, 0.6f);
		if (one instanceof ServerPlayer player) {
			player.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DUST)), Float.MAX_VALUE);
			return;
		}
		one.ejectPassengers();
		one.stopRiding();
		// A saddle, a chest on a donkey: what belonged to somebody is left behind.
		if (one instanceof OwnableEntity pet && pet.getOwnerReference() != null) one.kill(level);
		else one.discard();
	}
}
