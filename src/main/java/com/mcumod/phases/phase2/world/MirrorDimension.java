package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.ReturnAnchor;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * The Mirror Dimension: an empty dimension where the caster's surroundings are copied block for block on entry.
 * Whatever is broken there, the real world is untouched.
 * <ul>
 *   <li>The way back is saved on each entity BEFORE it leaves (crash, relog: it still knows where to go).</li>
 *   <li>Nothing valuable can be duplicated: containers are copied empty, blocks and mobs give no loot nor experience.</li>
 *   <li>Dying, falling into the void or leaving the copied area throws the player back to the real world.</li>
 * </ul>
 */
public final class MirrorDimension {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("mirror"));
	/** Copied area, in chunks around the caster. */
	private static final int RADIUS = 4;
	private static final double MAX_DISTANCE = RADIUS * 16;
	private static final int DURATION = 20 * 180;
	private static final double DRAG_RADIUS = 8;
	private static final float HEALTH_AFTER_DEATH = 4f;

	private MirrorDimension() {
	}

	public static void register() {
		// Emergency exit, open to everyone: it only ever leads out of the mirror.
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("mcu").then(Commands.literal("return").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					if (!isMirror(player.level())) return 0;
					exit(player);
					return 1;
				}))));
		// No loot from copied blocks and mobs. Items the player drops themselves are left alone.
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (isMirror(context.getLevel())) drops.clear();
		});
		// Bypassing loot tables: a falling block that breaks, experience, liquids taken with a bucket.
		ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) ->
				!(isMirror(level) && (entity instanceof FallingBlockEntity || entity instanceof ExperienceOrb)));
		UseItemCallback.EVENT.register((player, level, hand) ->
				isMirror(level) && player.getItemInHand(hand).is(Items.BUCKET) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !isMirror(player.level())) return true;
			player.setHealth(HEALTH_AFTER_DEATH);
			player.clearFire();
			exit(player);
			return false;
		});
		// Left by another way (a copied nether portal, a command): the anchor means nothing any more.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (isMirror(from)) player.removeAttached(McuAttachments.MIRROR_ANCHOR);
		});
	}

	public static boolean isMirror(Level level) {
		return level.dimension().equals(KEY);
	}

	/** Starts loading the mirror while the caster is still drawing the runes. */
	public static void prepare(ServerPlayer player) {
		ServerLevel mirror = player.level().getServer().getLevel(KEY);
		if (mirror != null && !isMirror(player.level())) {
			mirror.getChunkSource().addTicketWithRadius(TicketType.PORTAL, player.chunkPosition(), RADIUS + 1);
		}
	}

	/** Takes the caster, nearby monsters, and crouching players next to them. */
	public static boolean enter(ServerPlayer caster) {
		ServerLevel real = caster.level();
		ServerLevel mirror = real.getServer().getLevel(KEY);
		if (mirror == null) {
			McuMod.LOGGER.error("Dimension {} is missing", KEY.identifier());
			return false;
		}
		if (isMirror(real)) return false;
		List<LivingEntity> followers = real.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(DRAG_RADIUS), e ->
				e != caster && e.isAlive() && !e.isPassenger() && (e instanceof Enemy
						|| e instanceof ServerPlayer p && p.isShiftKeyDown() && p.distanceTo(caster) < 4));
		copy(real, mirror, caster.chunkPosition());
		long expires = real.getServer().overworld().getGameTime() + DURATION;
		send(caster, mirror, expires);
		for (LivingEntity follower : followers) send(follower, mirror, expires);
		return true;
	}

	private static void send(Entity entity, ServerLevel mirror, long expires) {
		entity.setAttached(McuAttachments.MIRROR_ANCHOR, new ReturnAnchor(entity.level().dimension().identifier().toString(),
				entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot(), expires));
		travel(entity, mirror, entity.position(), entity.getYRot(), entity.getXRot());
	}

	/** Back to the anchor. Also the emergency exit. */
	public static void exit(Entity entity) {
		if (!(entity.level() instanceof ServerLevel mirror) || !isMirror(mirror)) return;
		ReturnAnchor anchor = entity.getAttached(McuAttachments.MIRROR_ANCHOR);
		ServerLevel home = anchor == null ? null : mirror.getServer().getLevel(
				ResourceKey.create(Registries.DIMENSION, Identifier.parse(anchor.dimension())));
		if (home == null) {
			if (entity instanceof ServerPlayer player) player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
			else entity.discard();
			return;
		}
		Vec3 at = new Vec3(anchor.x(), anchor.y(), anchor.z());
		home.getChunkAt(net.minecraft.core.BlockPos.containing(at));
		// Someone may have built there meanwhile: climb out rather than suffocate.
		for (int i = 0; i < 16 && !home.noCollision(entity.getBoundingBox().move(at.subtract(entity.position()))); i++) at = at.add(0, 1, 0);
		Entity arrived = travel(entity, home, at, anchor.yRot(), anchor.xRot());
		if (arrived != null) arrived.removeAttached(McuAttachments.MIRROR_ANCHOR);
		if (entity instanceof ServerPlayer) {
			for (Mob mob : mirror.getEntitiesOfClass(Mob.class, net.minecraft.world.phys.AABB.ofSize(at, 200, 800, 200),
					m -> m.hasAttached(McuAttachments.MIRROR_ANCHOR))) {
				if (noPlayerNear(mirror, mob.chunkPosition())) exit(mob);
			}
		}
	}

	private static Entity travel(Entity entity, ServerLevel to, Vec3 at, float yaw, float pitch) {
		if (entity.level() instanceof ServerLevel from) flash(from, entity.position());
		entity.resetFallDistance();
		Entity arrived = entity.teleport(new TeleportTransition(to, at, Vec3.ZERO, yaw, pitch, TeleportTransition.DO_NOTHING));
		flash(to, at);
		return arrived;
	}

	private static void flash(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
	}

	/** Called regularly for every player. */
	public static void update(ServerPlayer player) {
		if (!isMirror(player.level()) || player.isSpectator()) return;
		ReturnAnchor anchor = player.getAttached(McuAttachments.MIRROR_ANCHOR);
		boolean lost = anchor == null && !player.isCreative();
		boolean over = anchor != null && player.level().getServer().overworld().getGameTime() >= anchor.expiresAt();
		boolean strayed = anchor != null && Math.max(Math.abs(player.getX() - anchor.x()), Math.abs(player.getZ() - anchor.z())) > MAX_DISTANCE;
		boolean fallen = player.getY() < player.level().getMinY() - 8;
		if (!lost && !over && !strayed && !fallen) return;
		exit(player);
		player.sendOverlayMessage(Component.translatable("message.mcu.mirror_shattered"));
	}

	private static boolean noPlayerNear(ServerLevel mirror, ChunkPos center) {
		int reach = 2 * RADIUS + 2;
		return mirror.players().stream().map(ServerPlayer::chunkPosition)
				.noneMatch(p -> Math.max(Math.abs(p.x() - center.x()), Math.abs(p.z() - center.z())) <= reach);
	}

	/** Copies blocks and light. Skipped when someone is already there: they share the same reflection. */
	private static void copy(ServerLevel real, ServerLevel mirror, ChunkPos center) {
		if (!noPlayerNear(mirror, center)) return;
		Set<Heightmap.Types> heightmaps = EnumSet.allOf(Heightmap.Types.class);
		ThreadedLevelLightEngine light = mirror.getChunkSource().getLightEngine();
		for (int x = center.x() - RADIUS; x <= center.x() + RADIUS; x++) {
			for (int z = center.z() - RADIUS; z <= center.z() + RADIUS; z++) {
				LevelChunk from = real.getChunk(x, z);
				LevelChunk to = mirror.getChunk(x, z);
				to.clearAllBlockEntities();
				light.retainData(to.getPos(), true);
				for (int sectionY = mirror.getMinSectionY(); sectionY <= mirror.getMaxSectionY(); sectionY++) {
					int source = from.getSectionIndexFromSectionY(sectionY);
					boolean exists = source >= 0 && source < from.getSectionsCount();
					LevelChunkSection[] sections = to.getSections();
					int index = to.getSectionIndexFromSectionY(sectionY);
					sections[index] = exists ? from.getSection(source).copy() : new LevelChunkSection(mirror.palettedContainerFactory());
					SectionPos pos = SectionPos.of(to.getPos(), sectionY);
					for (LightLayer layer : LightLayer.values()) {
						DataLayer data = real.getLightEngine().getLayerListener(layer).getDataLayerData(pos);
						light.queueSectionData(layer, pos, data == null ? null : data.copy());
					}
				}
				// Chests and signs exist, but empty and blank.
				from.getBlockEntities().keySet().forEach(pos -> to.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE));
				Heightmap.primeHeightmaps(to, heightmaps);
				to.initializeLightSources();
				light.initializeLight(to, true);
				light.lightChunk(to, true);
				to.markUnsaved();
			}
		}
	}
}
