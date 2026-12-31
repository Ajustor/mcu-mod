package com.mcumod.phases.winter;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.contract.Sites;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.WinterSoldier;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Hosts;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** When the Winter Soldier shows himself, and to whom: at night, in the open, out of sight, and only to those whose mission he is. */
public final class WinterNights {

	/** What the missions call what happens with him. */
	public static final String SEEN = "mcu:winter_soldier_seen", BEATEN = "mcu:winter_soldier_beaten", SAVED = "mcu:winter_soldier_saved", KEPT = "mcu:winter_soldier_kept";
	private static final int PERIOD = 40;
	private static final double CROWD = 64;

	/** Not before then, by the clock of the world; and those who have just been warned, with the time he comes at. */
	private static final Map<UUID, Long> NEXT = new HashMap<>(), WARNED = new HashMap<>();

	private WinterNights() {
	}

	private static boolean seeks(ServerPlayer player, String deed) {
		return Stories.seeks(player, Goal.deed(Goal.Kind.USE, deed));
	}

	/** Whether he is the very next thing they have to do: come and fight. */
	private static boolean isDue(ServerPlayer player) {
		return seeks(player, BEATEN) || seeks(player, SAVED) || seeks(player, KEPT);
	}

	static void clear() {
		NEXT.clear();
		WARNED.clear();
	}

	static void tick(MinecraftServer server) {
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			Long comes = WARNED.get(player.getUUID());
			if (comes != null && player.level().getGameTime() >= comes) {
				WARNED.remove(player.getUUID());
				if (mayCome(player) && come(player) == null) NEXT.put(player.getUUID(), player.level().getGameTime() + WinterRules.UNSEEN);
				continue;
			}
			if (comes != null || (server.getTickCount() + player.getId()) % PERIOD != 0) continue;
			long now = player.level().getGameTime();
			if (!Stories.takesPart(player) || player.isCreative()) continue;
			boolean shows = seeks(player, SEEN), due = !shows && isDue(player);
			if (!shows && !due || now < NEXT.computeIfAbsent(player.getUUID(), id -> now + PERIOD * 3) || !isOut(player)) continue;
			if (shows) {
				appear(player);
				NEXT.put(player.getUUID(), now + WinterRules.UNSEEN);
			} else if (mayCome(player)) {
				warn(player);
			}
		}
	}

	/** He has nothing better to do than come to that one. For the tests. */
	public static void soon(ServerPlayer player) {
		NEXT.put(player.getUUID(), 0L);
	}

	/** Under the sky of the overworld, at night, with nobody of his kind around yet. */
	private static boolean isOut(ServerPlayer player) {
		ServerLevel level = player.level();
		return level.dimension() == Level.OVERWORLD && level.isDarkOutside() && level.getDifficulty() != Difficulty.PEACEFUL && level.canSeeSky(player.blockPosition().above())
				&& level.getEntitiesOfClass(WinterSoldier.class, player.getBoundingBox().inflate(CROWD)).isEmpty();
	}

	/** He brings no fight to a home, a dome, or something else that goes on. */
	private static boolean mayCome(ServerPlayer player) {
		return isOut(player) && Stories.takesPart(player) && Sites.isClear(player.level(), player.getX(), player.getZ());
	}

	private static void warn(ServerPlayer player) {
		WARNED.put(player.getUUID(), player.level().getGameTime() + WinterRules.WARNS);
		Alerts.around(player.level(), player.position(), 30, new Alert(Component.translatable("alert.mcu.winter_soldier"), Component.translatable("alert.mcu.winter_soldier.text"), Alert.HOSTILE, SoundEvents.BELL_RESONATE, 100));
	}

	/** Far away, behind them for now. Null when there is nowhere to stand. */
	public static WinterSoldier appear(ServerPlayer player) {
		Vec3 at = place(player, WinterRules.NEAR, WinterRules.FAR, true);
		if (at == null) return null;
		WinterSoldier one = put(player, at);
		if (one != null) one.watch(player);
		return one;
	}

	/** For good this time. */
	public static WinterSoldier come(ServerPlayer player) {
		Vec3 at = place(player, 11, 18, false);
		if (at == null) return null;
		WinterSoldier one = put(player, at);
		if (one == null) return null;
		one.setHomeTo(player.blockPosition(), 30);
		one.awaken();
		NEXT.put(player.getUUID(), player.level().getGameTime() + WinterRules.AGAIN);
		return one;
	}

	private static WinterSoldier put(ServerPlayer player, Vec3 at) {
		ServerLevel level = player.level();
		WinterSoldier one = StoryEntities.WINTER_SOLDIER.create(level, EntitySpawnReason.EVENT);
		if (one == null) return null;
		Vec3 to = player.position().subtract(at);
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		one.snapTo(at.x, at.y, at.z, yaw, 0);
		one.setYHeadRot(yaw);
		one.setYBodyRot(yaw);
		return level.addFreshEntity(one) ? one : null;
	}

	/** Somewhere under the sky where they are not looking. @param sight whether he has to see them from there */
	private static Vec3 place(ServerPlayer player, double min, double max, boolean sight) {
		ServerLevel level = player.level();
		for (int i = 0; i < 24; i++) {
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
		return level.clip(new net.minecraft.world.level.ClipContext(at.add(0, 1.6, 0), player.getEyePosition(), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	// ------------------------------------------------------------------------------------------------ what he says of it

	public static void seen(ServerPlayer player) {
		NEXT.put(player.getUUID(), player.level().getGameTime() + WinterRules.BETWEEN);
		player.sendOverlayMessage(Component.translatable("message.mcu.winter_soldier.seen"));
		Stories.used(player, SEEN);
	}

	public static void beaten(ServerPlayer player) {
		Stories.used(player, BEATEN);
	}

	/** Somebody spoke to him: the same comes to all those of their side who fought him with them. */
	public static void decided(ServerPlayer first, List<ServerPlayer> all, WinterSoldier soldier) {
		boolean kept = Sides.side(first) == Side.HYDRA;
		for (ServerPlayer player : all) {
			if (Sides.side(player) == Side.HYDRA != kept) continue;
			Stories.hear(player, soldier.getDisplayName(), "story.mcu.winter_soldier." + (kept ? "kept" : "saved"));
			Stories.used(player, kept ? KEPT : SAVED);
			WinterSerum.give(player);
		}
		McuMod.LOGGER.info("The Winter Soldier was {} by {} player(s)", kept ? "kept" : "saved", all.size());
	}
}
