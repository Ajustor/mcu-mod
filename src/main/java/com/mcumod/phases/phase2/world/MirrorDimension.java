package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.energy.Besieger;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.dormammu.entity.Zealot;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.outriders.entity.Lieutenant;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.story.entity.Loki;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Mirror Dimension: a world parallel to the real one, at the same coordinates. It starts as its reflection
 * ({@link MirrorGenerator}) and lasts: one can travel, build and hide there.
 * <ul>
 *   <li>One leaves where one stands. {@code /mcu return} is the emergency exit, open to everyone.</li>
 *   <li>Nothing can be duplicated: what is still a reflection gives nothing ({@link Reflections}).</li>
 *   <li>Nobody lives there but whom people bring or make ({@link MirrorLife}).</li>
 *   <li>Real players are seen from there, and do not see back ({@link MirrorSight}).</li>
 *   <li>A bed there is a place to come back to; there is no night to sleep through.</li>
 *   <li>Dying there is dying, and players may kill each other. Only Kaecilius and his own, and the void, throw the player back to the
 *       real world instead, weakened: the story is open to those who have no other way back to what they would have dropped.</li>
 * </ul>
 */
public final class MirrorDimension {

	/** Not "mirror": worlds of the first versions still have leftovers of the old copies under that name. */
	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("mirror_world"));
	private static final int PREPARED = 3;
	private static final double DRAG_RADIUS = 16;
	private static final double GUEST_RADIUS = 100;
	private static final float HEALTH_AFTER_DEATH = 4f;

	private MirrorDimension() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("reflection"), MirrorGenerator.CODEC);
		Reflections.register();
		MirrorSight.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("mcu").then(Commands.literal("return").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					if (!isMirror(player.level())) return DarkDimension.leave(player) ? 1 : 0;
					exit(player);
					return 1;
				}))));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !isMirror(player.level()) || !isThrownOut(player, source)) return true;
			player.setHealth(HEALTH_AFTER_DEATH);
			player.clearFire();
			shatter(player);
			return false;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player && player.level() instanceof ServerLevel level && isMirror(level)) release(level, player.position());
		});
	}

	private static boolean isThrownOut(ServerPlayer player, DamageSource source) {
		return source.getEntity() != null && Zealot.isOne(source.getEntity()) || source.is(DamageTypes.FELL_OUT_OF_WORLD) && player.getY() < player.level().getMinY();
	}

	/** Whether a portal may join them: each world keeps to itself, or anybody could walk into the mirror. */
	public static boolean joins(Level one, Level other) {
		return isMirror(one) == isMirror(other) && Universes.of(one) == Universes.of(other);
	}

	public static boolean isMirror(Level level) {
		return Universes.is(level, KEY);
	}

	/** Starts loading the mirror while the caster is still drawing the runes. */
	public static void prepare(ServerPlayer player) {
		ServerLevel mirror = Universes.get(player.level(), KEY);
		if (mirror != null && !isMirror(player.level())) {
			mirror.getChunkSource().addTicketWithRadius(TicketType.PORTAL, player.chunkPosition(), PREPARED);
		}
	}

	/** Takes the caster and the crouching players next to them; whoever holds the prison, the enemies around too. Only the overworld has a reflection. */
	public static boolean enter(ServerPlayer caster) {
		ServerLevel real = caster.level();
		ServerLevel mirror = Universes.get(real, KEY);
		if (mirror == null) {
			McuMod.LOGGER.error("Dimension {} is missing", KEY.identifier());
			return false;
		}
		if (!Universes.is(real, Level.OVERWORLD)) return false;
		List<LivingEntity> followers = real.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(DRAG_RADIUS), e ->
				e != caster && e.isAlive() && !e.isPassenger() && (follows(caster, e)
						|| e instanceof ServerPlayer p && p.isShiftKeyDown() && p.distanceTo(caster) < 4));
		cross(caster, mirror);
		for (LivingEntity follower : followers) {
			Entity arrived = cross(follower, mirror);
			if (arrived instanceof Mob) arrived.setAttached(McuAttachments.MIRROR_GUEST, true);
			if (arrived instanceof ServerPlayer guest && !HeroPowers.has(guest, MysticAbilities.PATH)) {
				guest.sendSystemMessage(Component.translatable("message.mcu.mirror_guest"));
			}
		}
		return true;
	}

	/**
	 * Enemies only come with whoever knows how to hold them. A fight that belongs to a place stays there all the same:
	 * bosses of a base, armies on their way to what they attack, whoever is there for a contract.
	 */
	private static boolean follows(ServerPlayer caster, LivingEntity one) {
		if (!holds(caster) || !(one instanceof Enemy) || one instanceof Besieger besieger && besieger.isCounted() || Contracts.isNeeded(caster.level(), one)) return false;
		return !(one instanceof StoryBoss boss) || boss.base() == null && (boss instanceof Lieutenant || boss instanceof Loki);
	}

	private static boolean holds(ServerPlayer caster) {
		return HeroPowers.rank(caster, MysticTactics.PRISON) > 0;
	}

	/** One player alone, through a tear that anybody can use. Only the overworld has a reflection. */
	public static boolean carry(ServerPlayer player) {
		ServerLevel mirror = Universes.get(player.level(), KEY);
		if (mirror == null || !Universes.is(player.level(), Level.OVERWORLD)) return false;
		cross(player, mirror);
		return true;
	}

	/** Back to the real world, at the same place. */
	public static void exit(Entity entity) {
		if (!(entity.level() instanceof ServerLevel mirror) || !isMirror(mirror)) return;
		Vec3 left = entity.position();
		cross(entity, Universes.get(mirror, Level.OVERWORLD));
		if (entity instanceof ServerPlayer) release(mirror, left);
	}

	/** The enemies somebody brought there go home once nobody is left around them. */
	private static void release(ServerLevel mirror, Vec3 left) {
		for (Mob mob : mirror.getEntitiesOfClass(Mob.class, AABB.ofSize(left, 2 * GUEST_RADIUS, 800, 2 * GUEST_RADIUS),
				m -> m.hasAttached(McuAttachments.MIRROR_GUEST))) {
			if (mirror.players().stream().anyMatch(p -> p.isAlive() && p.distanceTo(mob) < GUEST_RADIUS)) continue;
			Entity back = cross(mob, Universes.get(mirror, Level.OVERWORLD));
			if (back != null) back.removeAttached(McuAttachments.MIRROR_GUEST);
		}
	}

	private static void shatter(ServerPlayer player) {
		exit(player);
		player.sendOverlayMessage(Component.translatable("message.mcu.mirror_shattered"));
	}

	private static Entity cross(Entity entity, ServerLevel to) {
		if (entity.level() instanceof ServerLevel from) flash(from, entity.position());
		Vec3 at = freeSpot(entity, to);
		entity.resetFallDistance();
		Entity arrived = entity.teleport(new TeleportTransition(to, at, Vec3.ZERO, entity.getYRot(), entity.getXRot(), TeleportTransition.DO_NOTHING));
		if (arrived instanceof ServerPlayer player) {
			FallGuard.protect(player, 100); // no tower on the other side
			DarkRift.arrived(player);
		}
		flash(to, at);
		return arrived;
	}

	/** The two worlds drift apart: up to the first place where one fits, the surface at worst. */
	private static Vec3 freeSpot(Entity entity, ServerLevel to) {
		Vec3 at = entity.position();
		BlockPos column = entity.blockPosition();
		to.getChunkAt(column);
		int surface = to.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
		if (at.y < to.getMinY()) return new Vec3(at.x, Math.max(surface, to.getMinY() + 1), at.z);
		while (at.y < surface && !(to.noCollision(entity.getBoundingBox().move(at.subtract(entity.position())))
				&& to.getFluidState(BlockPos.containing(at)).isEmpty())) at = new Vec3(at.x, Math.floor(at.y) + 1, at.z);
		return at;
	}

	private static void flash(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
	}

	/** Called regularly for every player. */
	public static void update(ServerPlayer player) {
		if (isMirror(player.level()) && !player.isSpectator() && player.getY() < player.level().getMinY() - 8) shatter(player);
	}
}
