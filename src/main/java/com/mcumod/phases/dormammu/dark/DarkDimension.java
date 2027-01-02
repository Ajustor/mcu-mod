package com.mcumod.phases.dormammu.dark;

import com.mcumod.McuMod;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.phases.dormammu.DarkGuest;
import com.mcumod.phases.dormammu.DormammuModule;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.dormammu.TimeLoop;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.Stories;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * The Dark Dimension: the way in, the way out, and the one law of the place. Nobody dies there, whatever kills them and whether or not
 * he is caught in his loop: they are back on the islet, with all they carry. So there is nothing to lose there, nor any way to be stuck:
 * the rift at the end of the spur is always open, and so is {@code /mcu return}.
 */
public final class DarkDimension {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("dark_dimension"));
	/** What is left of one's weight. */
	private static final double WEIGHT = 0.55;
	private static final Identifier LIGHT = McuMod.id("dark_weight"), FIRST = McuMod.id("before_all");
	/** Ticks one has to stand in the rift: nobody is thrown out by a step back. */
	private static final int LEAVES = 14;
	private static final float NORTH = 180f;

	private static final Map<UUID, Integer> LEAVING = new HashMap<>();

	private DarkDimension() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("dark_dimension"), DarkGenerator.CODEC);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!(entity instanceof LivingEntity one)) return;
			boolean here = isDark(level);
			weigh(one, Attributes.GRAVITY, here ? WEIGHT : 1);
			weigh(one, Attributes.SAFE_FALL_DISTANCE, here ? 1 / WEIGHT : 1);
			weigh(one, Attributes.FALL_DAMAGE_MULTIPLIER, here ? WEIGHT : 1);
			// Whatever way they left by, a command or a mind called back: nothing of the place follows them.
			if (!here && one instanceof ServerPlayer player) {
				player.removeAttached(DormammuModule.SHARD);
				player.removeAttached(DormammuModule.GUEST);
			}
		});
		// Before a synthetic body, a spirit or a mirror has its say: none of them is lost here either.
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(FIRST, (entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !isDark(player.level())) return true;
			player.setHealth(Math.max(1f, player.getMaxHealth() * 0.05f));
			TimeLoop.fell(player);
			return false;
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (isDark(level) && !level.players().isEmpty()) watch(level);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (isDark(handler.player.level())) handler.player.sendSystemMessage(Component.translatable("message.mcu.dark_still"));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEAVING.clear());
	}

	public static boolean isDark(Level level) {
		return Universes.is(level, KEY);
	}

	private static void weigh(LivingEntity one, Holder<Attribute> what, double times) {
		AttributeInstance value = one.getAttribute(what);
		if (value == null) return;
		if (times == 1) value.removeModifier(LIGHT);
		else value.addOrUpdateTransientModifier(new AttributeModifier(LIGHT, times - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	// ------------------------------------------------------------------------------------------------ in and out

	/** Loads the islet ahead of somebody who is about to come. */
	public static void prepare(ServerLevel from) {
		ServerLevel dark = Universes.get(from, KEY);
		if (dark != null) dark.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(0, 0), 3);
	}

	/** Takes them there, and remembers where they come from. */
	public static boolean enter(ServerPlayer player) {
		ServerLevel dark = Universes.get(player.level(), KEY);
		if (dark == null) {
			McuMod.LOGGER.error("Dimension {} is missing", KEY.identifier());
			return false;
		}
		if (isDark(player.level())) return false;
		// The mirror is the reflection of the world above: that is where one goes back to, at the same place.
		ResourceKey<Level> from = MirrorDimension.isMirror(player.level()) ? Universes.in(Level.OVERWORLD, Universes.of(player.level())) : player.level().dimension();
		player.setAttached(DormammuModule.GUEST, new DarkGuest(GlobalPos.of(from, player.blockPosition()), player.getYRot()));
		player.stopRiding();
		place(player, dark, start(dark, player));
		sound(dark, player.position());
		return true;
	}

	/** Side by side on the south of the islet, looking north. */
	public static Vec3 start(ServerLevel dark, ServerPlayer player) {
		int number = Math.max(0, dark.players().indexOf(player) >= 0 ? dark.players().indexOf(player) : dark.players().size());
		double aside = (number % 7 + 1) / 2 * (number % 2 == 0 ? 1.6 : -1.6);
		return new Vec3(0.5 + aside, DarkPlan.FLOOR, DarkPlan.ARRIVAL_Z + 0.5 + number / 7 * 1.6);
	}

	/** Set down there, unhurt by the way: nothing that burns, pulls or falls goes along. */
	public static void place(ServerPlayer player, ServerLevel dark, Vec3 at) {
		player.stopRiding();
		if (player.isFallFlying()) player.stopFallFlying();
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		player.teleport(new TeleportTransition(dark, at, Vec3.ZERO, NORTH, 4f, TeleportTransition.DO_NOTHING));
		FallGuard.protect(player, 60);
	}

	/** What would go on hurting them goes, what helps them stays. */
	public static void heal(ServerPlayer player) {
		player.clearFire();
		player.setTicksFrozen(0);
		player.setAirSupply(player.getMaxAirSupply());
		for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
			if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
		}
		player.setHealth(player.getMaxHealth());
	}

	/** Back to where they came from; to where the world begins when nobody knows. @return false when they are not there */
	public static boolean leave(ServerPlayer player) {
		if (!isDark(player.level())) return false;
		MinecraftServer server = player.level().getServer();
		DarkGuest guest = player.getAttached(DormammuModule.GUEST);
		ServerLevel to = guest == null ? null : server.getLevel(guest.from().dimension());
		BlockPos at = guest == null ? null : guest.from().pos();
		if (to == null || isDark(to)) {
			to = Universes.get(player.level(), Level.OVERWORLD);
			BlockPos spawn = to.getRespawnData().pos();
			at = new BlockPos(spawn.getX(), Math.max(spawn.getY(), surface(to, spawn)), spawn.getZ());
		}
		Vec3 free = free(player, to, Vec3.atBottomCenterOf(at));
		player.stopRiding();
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		player.teleport(new TeleportTransition(to, free, Vec3.ZERO, guest == null ? player.getYRot() : guest.yaw(), 0f, TeleportTransition.DO_NOTHING));
		player.removeAttached(DormammuModule.GUEST);
		player.resetFallDistance();
		DarkRift.arrived(player); // the one they went through may still be open
		FallGuard.protect(player, 100);
		sound(to, free);
		return true;
	}

	private static int surface(ServerLevel level, BlockPos column) {
		level.getChunk(column);
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
	}

	/** Something may have been built there meanwhile: up to the first place where one fits. */
	private static Vec3 free(ServerPlayer player, ServerLevel to, Vec3 at) {
		int surface = surface(to, BlockPos.containing(at));
		if (at.y < to.getMinY()) at = new Vec3(at.x, Math.max(surface, to.getMinY() + 1), at.z);
		while (at.y < surface && !to.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(at))) at = at.add(0, 1, 0);
		return at;
	}

	private static void sound(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.25f, 0.6f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1f, 0.4f);
	}

	public static boolean isInExit(Vec3 at) {
		return Math.abs(at.x - 0.5) < 1.6 && Math.abs(at.z - DarkPlan.EXIT_Z - 0.5) < 1 && at.y > DarkPlan.FLOOR - 1 && at.y < DarkPlan.FLOOR + 4;
	}

	private static void watch(ServerLevel level) {
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!Stories.takesPart(player)) continue;
			// The fall is the death of the place: it does not wait for the bottom of the world.
			if (player.getY() < DarkPlan.LOST) {
				TimeLoop.fell(player);
				continue;
			}
			if (!isInExit(player.position())) {
				LEAVING.remove(player.getUUID());
				Vec3 way = player.position().subtract(0.5, DarkPlan.FLOOR, DarkPlan.EXIT_Z + 0.5);
				if (way.length() < 6 && level.getGameTime() % 20 == 0) player.sendOverlayMessage(Component.translatable("message.mcu.dark_exit"));
				continue;
			}
			int stood = LEAVING.merge(player.getUUID(), 1, Integer::sum);
			if (stood < LEAVES) continue;
			LEAVING.remove(player.getUUID());
			leave(player);
		}
	}
}
