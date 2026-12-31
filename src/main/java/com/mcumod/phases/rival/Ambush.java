package com.mcumod.phases.rival;

import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Hosts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Where somebody may come out of nowhere without being seen to. */
public final class Ambush {

	private static final int TRIES = 24;

	private Ambush() {
	}

	/** Somewhere under the sky where they are not looking, or null. @param sight whether one has to see them from there */
	public static Vec3 place(ServerPlayer player, double min, double max, boolean sight) {
		ServerLevel level = player.level();
		for (int i = 0; i < TRIES; i++) {
			Vec3 at = Garrison.spot(level, player.position(), min, max, 2);
			if (at == null || !level.canSeeSky(BlockPos.containing(at))) continue;
			boolean inView = at.add(0, 1, 0).subtract(player.getEyePosition()).normalize().dot(player.getLookAngle()) > 0.35;
			if (inView && Hosts.isSeen(List.of(player), at)) continue;
			if (sight && !clear(level, player, at)) continue;
			return at;
		}
		return null;
	}

	private static boolean clear(ServerLevel level, ServerPlayer player, Vec3 at) {
		return level.clip(new ClipContext(at.add(0, 1.6, 0), player.getEyePosition(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	/** There, turned towards somebody. */
	public static void facing(Entity one, Vec3 at, Vec3 whom) {
		Vec3 to = whom.subtract(at);
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		one.snapTo(at.x, at.y, at.z, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
	}
}
