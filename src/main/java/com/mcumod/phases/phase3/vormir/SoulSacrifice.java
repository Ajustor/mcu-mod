package com.mcumod.phases.phase3.vormir;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A soul for a soul: a tamed animal goes over the edge, its master wakes up in the water below with the stone. */
public final class SoulSacrifice {

	private static final double NEAR = 8;
	/** How long one may still accept after hearing the price. */
	private static final int THINKS = 200;
	private static final int CARRIED = 40, FALLS = 45, SLEEPS = 30;

	/** @param from where the animal was taken */
	private record Rite(ServerLevel level, UUID animal, Vec3 from, Vec3 edge, int began) {
	}

	private record Offer(UUID animal, int until) {
	}

	private static final Map<UUID, Offer> OFFERS = new HashMap<>();
	private static final Map<UUID, Rite> RITES = new HashMap<>();
	/** Those the stone was given to, and when they wake up. */
	private static final Map<UUID, Sleeper> ASLEEP = new HashMap<>();

	/** @param vormir where it was given */
	private record Sleeper(int until, ServerLevel vormir) {
	}

	private SoulSacrifice() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!RITES.isEmpty()) {
				for (Iterator<Map.Entry<UUID, Rite>> it = RITES.entrySet().iterator(); it.hasNext(); ) {
					Map.Entry<UUID, Rite> entry = it.next();
					if (step(server, entry.getKey(), entry.getValue())) it.remove();
				}
			}
			if (!ASLEEP.isEmpty()) ASLEEP.entrySet().removeIf(entry -> server.getTickCount() >= entry.getValue().until() && wake(server, entry.getKey(), entry.getValue().vormir()));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			OFFERS.clear();
			RITES.clear();
			ASLEEP.clear();
		});
	}

	static void ask(ServerPlayer player, ServerLevel level, BlockPos altar) {
		if (RITES.containsKey(player.getUUID()) || ASLEEP.containsKey(player.getUUID())) return;
		// Before anybody dies for it.
		if (!player.isCreative() && (UniqueStones.isFound(level, InfinityStone.SOUL) || !RITES.isEmpty() || !ASLEEP.isEmpty())) {
			player.sendOverlayMessage(Component.translatable("message.mcu.altar_empty"));
			return;
		}
		int now = level.getServer().getTickCount();
		Offer offer = OFFERS.remove(player.getUUID());
		Animal animal = player.isShiftKeyDown() && offer != null && now < offer.until() && level.getEntity(offer.animal()) instanceof Animal named
				&& named.isAlive() && isTheirs(named, player) && named.distanceToSqr(Vec3.atCenterOf(altar)) < 4 * NEAR * NEAR ? named : null;
		if (animal != null) {
			begin(player, level, altar, animal, now);
			return;
		}
		animal = level.getEntitiesOfClass(Animal.class, AABB.ofSize(Vec3.atCenterOf(altar), NEAR * 2, NEAR * 2, NEAR * 2), a -> a.isAlive() && isTheirs(a, player))
				.stream().min(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(player))).orElse(null);
		if (animal == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.altar_nobody"));
			return;
		}
		OFFERS.put(player.getUUID(), new Offer(animal.getUUID(), now + THINKS));
		animal.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
		player.sendOverlayMessage(Component.translatable("message.mcu.altar_price", animal.getDisplayName()));
	}

	private static boolean isTheirs(LivingEntity animal, ServerPlayer player) {
		return animal instanceof OwnableEntity pet && pet.getOwnerReference() != null && pet.getOwnerReference().getUUID().equals(player.getUUID());
	}

	private static void begin(ServerPlayer player, ServerLevel level, BlockPos altar, Animal animal, int now) {
		animal.ejectPassengers();
		animal.stopRiding();
		if (animal.isLeashed()) animal.dropLeash();
		RITES.put(player.getUUID(), new Rite(level, animal.getUUID(), animal.position(), Vec3.atBottomCenterOf(altar).add(0, 1.2, -5.5), now));
		player.sendOverlayMessage(Component.translatable("message.mcu.altar_taken"));
		level.playSound(null, altar, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2f, 0.5f);
	}

	/** @return whether it is over */
	private static boolean step(MinecraftServer server, UUID master, Rite rite) {
		if (!(rite.level().getEntity(rite.animal()) instanceof Animal animal) || !animal.isAlive()) return true;
		int t = server.getTickCount() - rite.began();
		animal.setDeltaMovement(Vec3.ZERO);
		animal.resetFallDistance();
		if (t <= CARRIED) {
			double k = t / (double) CARRIED;
			Vec3 at = rite.from().lerp(rite.edge(), k * k * (3 - 2 * k)).add(0, Math.sin(k * Math.PI) * 1.2, 0);
			animal.teleportTo(at.x, at.y, at.z);
			rite.level().sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.4, at.z, 2, 0.3, 0.3, 0.3, 0.01);
			return false;
		}
		double fallen = 0.04 * (t - CARRIED) * (t - CARRIED);
		double bottom = VormirPlan.WATER + 1;
		if (rite.edge().y - fallen > bottom && t < CARRIED + FALLS) {
			animal.teleportTo(rite.edge().x, rite.edge().y - fallen, rite.edge().z);
			return false;
		}
		Vec3 end = new Vec3(rite.edge().x, bottom, rite.edge().z);
		animal.teleportTo(end.x, end.y, end.z);
		animal.kill(rite.level());
		rite.level().sendParticles(ParticleTypes.SOUL, end.x, end.y, end.z, 80, 0.5, 6, 0.5, 0.06);
		rite.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, end.x, end.y + 25, end.z, 200, 1.5, 22, 1.5, 0.02);
		give(server, master, rite);
		return true;
	}

	private static void give(MinecraftServer server, UUID master, Rite rite) {
		ServerPlayer player = server.getPlayerList().getPlayer(master);
		if (player == null || !player.isAlive() || player.level() != rite.level()) {
			leave(rite.level());
			return;
		}
		rite.level().playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 1.5f, 0.6f);
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SLEEPS + 40, 0, false, false));
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLEEPS, 6, false, false));
		ASLEEP.put(master, new Sleeper(server.getTickCount() + SLEEPS, rite.level()));
	}

	/** Gone meanwhile: the price is paid, the stone waits on the altar. */
	private static void leave(ServerLevel level) {
		ItemEntity waiting = new ItemEntity(level, Vormir.ALTAR.getX() + 0.5, Vormir.ALTAR.getY() + 1, Vormir.ALTAR.getZ() + 0.5, InfinityStone.SOUL.bare(Universes.of(level)), 0, 0, 0);
		waiting.setUnlimitedLifetime();
		UniqueStones.saw(level, InfinityStone.SOUL, "", Vormir.ALTAR);
		level.addFreshEntity(waiting);
	}

	private static boolean wake(MinecraftServer server, UUID master, ServerLevel vormir) {
		ServerPlayer player = server.getPlayerList().getPlayer(master);
		if (player == null || !player.isAlive()) {
			leave(vormir);
			return true;
		}
		ItemStack stone = InfinityStone.SOUL.bare(Universes.of(vormir));
		if (Vormir.isVormir(player.level())) {
			player.stopRiding();
			player.teleport(new TeleportTransition(player.level(), new Vec3(VormirPlan.POOL_X + 0.5, VormirPlan.WATER - 1, VormirPlan.POOL_Z + 0.5), Vec3.ZERO, 180f, -10f, TeleportTransition.DO_NOTHING));
		}
		if (player.getMainHandItem().isEmpty()) player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stone);
		else player.getInventory().placeItemBackInInventory(stone, Prediction.SERVER_ONLY);
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}
}
