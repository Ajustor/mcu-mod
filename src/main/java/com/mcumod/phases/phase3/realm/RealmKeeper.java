package com.mcumod.phases.phase3.realm;

import com.mcumod.core.combat.FallGuard;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.bifrost.BifrostColumn;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Looks after one of the other worlds: whoever falls into the void is brought back to where one arrives, and those who live
 * there never leave their post empty for good.
 */
public final class RealmKeeper {

	private static final int ROUND = 100;
	/** Before somebody takes the place of a citizen or guard who is gone: five minutes. */
	private static final int MOURNING = 6000;

	/** A place somebody is to be found at. */
	public interface Seat {
		BlockPos pos();

		/** Somebody new, not yet in the world. */
		Mob settle(ServerLevel level);

		/** Whether that is whoever belongs there. @param exactly and has that very place for a home */
		boolean isOf(Mob one, boolean exactly);
	}

	/** @param radius how far one strays from it, 0 to stay put */
	public record Post(Asgardian.Role role, BlockPos pos, int radius, float yaw) implements Seat {
		@Override
		public boolean isOf(Mob one, boolean exactly) {
			return one instanceof Asgardian a && a.role() == role && (!exactly || a.getHomePosition().equals(pos));
		}

		@Override
		public Asgardian settle(ServerLevel level) {
			Asgardian one = new Asgardian(Phase3Entities.ASGARDIAN, level);
			one.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
			one.setYBodyRot(yaw);
			one.setYHeadRot(yaw);
			one.settle(role, pos, radius);
			return one;
		}
	}

	private final ResourceKey<Level> world;
	private final BlockPos arrival;
	private final float yaw;
	private final Supplier<BlockState> floor;
	private final String caught;
	private final List<? extends Seat> needed, replaced;
	private final BiConsumer<ServerLevel, Vec3> light;
	/** In which universe. */
	private record Missing(ResourceKey<Level> world, Seat post) {
	}

	/** Posts found empty, and since when. */
	private final Map<Missing, Long> empty = new HashMap<>();

	/**
	 * @param floor    what the ground is mended with where one is set down
	 * @param caught   message to whoever fell
	 * @param needed   never missing for long
	 * @param replaced somebody else comes, after a while
	 */
	public RealmKeeper(ResourceKey<Level> world, BlockPos arrival, float yaw, Supplier<BlockState> floor, String caught, List<Post> needed, List<Post> replaced) {
		this(world, arrival, yaw, floor, caught, needed, replaced, BifrostColumn::strike);
	}

	/** @param light what is seen where somebody is set down again */
	public RealmKeeper(ResourceKey<Level> world, BlockPos arrival, float yaw, Supplier<BlockState> floor, String caught, List<? extends Seat> needed, List<? extends Seat> replaced,
			BiConsumer<ServerLevel, Vec3> light) {
		this.light = light;
		this.world = world;
		this.arrival = arrival;
		this.yaw = yaw;
		this.floor = floor;
		this.caught = caught;
		this.needed = needed;
		this.replaced = replaced;
	}

	public void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerLevel level : Universes.all(server, world)) if (!level.players().isEmpty()) look(level);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> empty.clear());
	}

	private void look(ServerLevel level) {
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (!player.isSpectator() && player.isAlive() && player.getY() < level.getMinY() - 12) bringBack(player, level);
		}
		if (level.getServer().getTickCount() % ROUND != 0) return;
		needed.forEach(post -> keep(level, post));
		replaced.forEach(post -> replace(level, post));
	}

	private void bringBack(ServerPlayer player, ServerLevel level) {
		Vec3 at = Vec3.atBottomCenterOf(arrival);
		mendFloor(level);
		player.stopRiding();
		player.resetFallDistance();
		player.teleport(new TeleportTransition(level, at, Vec3.ZERO, yaw, 0f, TeleportTransition.DO_NOTHING));
		FallGuard.protect(player, 100);
		light.accept(level, at);
		player.sendOverlayMessage(Component.translatable(caught));
	}

	/** Somebody dug where they would be set down: they would fall forever. */
	private void mendFloor(ServerLevel level) {
		if (!level.getBlockState(arrival.below()).getCollisionShape(level, arrival.below()).isEmpty()) return;
		for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-1, -1, -1), arrival.offset(1, -1, 1))) {
			if (level.getBlockState(pos).canBeReplaced()) level.setBlockAndUpdate(pos, floor.get());
		}
	}

	/** Exactly one at their post, whatever happens to them. */
	private static void keep(ServerLevel level, Seat post) {
		if (!awake(level, post, 1)) return;
		List<Mob> there = level.getEntitiesOfClass(Mob.class, AABB.ofSize(Vec3.atBottomCenterOf(post.pos()), 48, 48, 48), a -> a.isAlive() && post.isOf(a, false));
		if (there.isEmpty()) level.addFreshEntity(post.settle(level));
		else there.stream().skip(1).forEach(Mob::discard);
	}

	/** Known by the home they were given, which is saved with them. */
	private void replace(ServerLevel level, Seat post) {
		if (!awake(level, post, 2)) return;
		Missing missing = new Missing(level.dimension(), post);
		AABB around = AABB.ofSize(Vec3.atBottomCenterOf(post.pos()), 96, 96, 96);
		if (!level.getEntitiesOfClass(Mob.class, around, a -> a.isAlive() && post.isOf(a, true)).isEmpty()) {
			empty.remove(missing);
			return;
		}
		long now = level.getGameTime();
		if (now - empty.computeIfAbsent(missing, p -> now) < MOURNING) return;
		empty.remove(missing);
		level.addFreshEntity(post.settle(level));
	}

	/** For the test scenes: as if those who are missed had been so for longer. Returns how many posts are empty. */
	public int hasten(int ticks) {
		empty.replaceAll((post, since) -> since - ticks);
		return empty.size();
	}

	/** Somebody is near, and whoever lives there is loaded. */
	private static boolean awake(ServerLevel level, Seat post, int chunks) {
		Vec3 at = Vec3.atBottomCenterOf(post.pos());
		if (level.players().stream().noneMatch(p -> p.distanceToSqr(at) < 64 * 64)) return false;
		ChunkPos chunk = ChunkPos.containing(post.pos());
		for (int x = -chunks; x <= chunks; x++) for (int z = -chunks; z <= chunks; z++) {
			if (!level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(chunk.x() + x, chunk.z() + z))) return false;
		}
		return true;
	}
}
