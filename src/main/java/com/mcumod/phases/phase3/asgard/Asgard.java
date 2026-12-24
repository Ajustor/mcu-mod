package com.mcumod.phases.phase3.asgard;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.phases.phase3.bifrost.BifrostColumn;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.core.combat.FallGuard;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Asgard, first of the other worlds. One comes in at the observatory, where Heimdall opens the way out to anyone who asks.
 * Whoever falls off the edge is caught by the Bifrost and brought back there.
 */
public final class Asgard {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("asgard"));
	private static final int G = AsgardPlan.GROUND, O = AsgardPlan.OBSERVATORY_Z;
	/** Facing the bridge and the city. */
	private static final float NORTH = 180f;
	private static final BlockPos ARRIVAL = new BlockPos(0, G, O - 8);
	private static final int ROUND = 100;

	/** @param radius how far one strays from it, 0 to stay put */
	public record Post(Asgardian.Role role, BlockPos pos, int radius, float yaw) {
		public Asgardian settle(ServerLevel level) {
			Asgardian one = new Asgardian(Phase3Entities.ASGARDIAN, level);
			one.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
			one.setYBodyRot(yaw);
			one.setYHeadRot(yaw);
			one.settle(role, pos, radius);
			return one;
		}
	}

	private static final Post HEIMDALL = new Post(Asgardian.Role.HEIMDALL, new BlockPos(0, G + 1, O), 0, NORTH);
	private static final Post SMITH = new Post(Asgardian.Role.SMITH, new BlockPos(AsgardPlan.FORGE_X - 4, G, AsgardPlan.FORGE_Z), 4, -90f);

	/** Settled once, when the city is built. */
	static final List<Post> TOWNSFOLK = Stream.of(Stream.of(HEIMDALL, SMITH),
			Stream.of(new BlockPos(4, G, O - 18), new BlockPos(4, G, 50), new BlockPos(5, G, AsgardPlan.HALL_FRONT + 6), new BlockPos(6, G, AsgardPlan.HALL_FRONT - 20))
					.flatMap(pos -> Stream.of(pos, new BlockPos(-pos.getX(), pos.getY(), pos.getZ())))
					.map(pos -> new Post(Asgardian.Role.GUARD, pos, 2, pos.getZ() > 100 ? NORTH : 0f)),
			Stream.of(new int[]{2, 42}, new int[]{-3, 34}, new int[]{3, 24}, new int[]{-2, 15}, new int[]{2, 6}, new int[]{-3, -4}, new int[]{3, -14},
							new int[]{-2, -26}, new int[]{4, -36}, new int[]{-4, -44}, new int[]{9, -70}, new int[]{-9, -66})
					.map(at -> new Post(Asgardian.Role.CITIZEN, new BlockPos(at[0], G, at[1]), 18, at[1] * 37f))).flatMap(posts -> posts).toList();

	private Asgard() {
	}

	public static void register() {
		AsgardBlocks.bootstrap();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("asgard"), AsgardGenerator.CODEC);
		Realms.register(new Realm(McuMod.id("asgard"), KEY, level -> new PortalMark(GlobalPos.of(KEY, ARRIVAL), NORTH)));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.getLevel(KEY);
			if (level == null || level.players().isEmpty()) return;
			for (ServerPlayer player : List.copyOf(level.players())) {
				if (!player.isSpectator() && player.isAlive() && player.getY() < level.getMinY() - 12) caught(player, level);
			}
			if (server.getTickCount() % ROUND != 0) return;
			keep(level, HEIMDALL);
			keep(level, SMITH);
		});
	}

	public static boolean isAsgard(Level level) {
		return level.dimension().equals(KEY);
	}

	private static void caught(ServerPlayer player, ServerLevel level) {
		Vec3 at = Vec3.atBottomCenterOf(ARRIVAL);
		mendFloor(level);
		player.stopRiding();
		player.resetFallDistance();
		player.teleport(new TeleportTransition(level, at, Vec3.ZERO, NORTH, 0f, TeleportTransition.DO_NOTHING));
		FallGuard.protect(player, 100);
		BifrostColumn.strike(level, at);
		player.sendOverlayMessage(Component.translatable("message.mcu.asgard_caught"));
	}

	/** Somebody dug where they would be set down: they would fall forever. */
	private static void mendFloor(ServerLevel level) {
		if (!level.getBlockState(ARRIVAL.below()).getCollisionShape(level, ARRIVAL.below()).isEmpty()) return;
		for (BlockPos pos : BlockPos.betweenClosed(ARRIVAL.offset(-1, -1, -1), ARRIVAL.offset(1, -1, 1))) {
			if (level.getBlockState(pos).canBeReplaced()) level.setBlockAndUpdate(pos, AsgardBlocks.GOLD.defaultBlockState());
		}
	}

	/** Exactly one at their post: those two are never missing for long, whatever happens to them. */
	private static void keep(ServerLevel level, Post post) {
		Vec3 at = Vec3.atBottomCenterOf(post.pos());
		if (level.players().stream().noneMatch(p -> p.distanceToSqr(at) < 64 * 64)) return;
		ChunkPos chunk = ChunkPos.containing(post.pos());
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (!level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(chunk.x() + x, chunk.z() + z))) return;
		}
		List<Asgardian> there = level.getEntitiesOfClass(Asgardian.class, AABB.ofSize(at, 48, 48, 48), a -> a.isAlive() && a.role() == post.role());
		if (there.isEmpty()) level.addFreshEntity(post.settle(level));
		else there.stream().skip(1).forEach(Asgardian::discard);
	}
}
