package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.combat.FastMoves;
import com.mcumod.phases.dormammu.entity.Footing;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Out of the sky, axe first: the higher the dive began, the harder the ground is struck. */
public final class ThunderDive {

	/** Looking down at least this much, in degrees. */
	private static final float STEEP = 35f;
	private static final int LONGEST = 200;
	/** Blocks a tick: nobody falls faster than that. */
	private static final double FASTEST = 3.92;
	/** How far over the ground it strikes from: a dive goes that far in one tick, so whoever stands right under it is never at the very centre. */
	static final double OVER = 2.7;
	/** What a player feels of it at most. */
	static final float PLAYERS = 11f;

	private record Dive(double from, int deadline) {
	}

	private static final Map<UUID, Dive> DIVES = new HashMap<>();

	private ThunderDive() {
	}

	public static void register() {
		FastMoves.register(player -> DIVES.containsKey(player.getUUID()) ? FASTEST : 0);
		ServerTickEvents.END_SERVER_TICK.register(ThunderDive::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> DIVES.clear());
	}

	/** In the air, looking at the ground, with a weapon made for it. */
	static boolean start(ServerPlayer player) {
		if (player.onGround() || player.isInWater() || player.getXRot() < STEEP || !ThorAbilities.might(player).dives()) return false;
		HoverFlight.stop(player); // the air would hold back whoever still flies
		player.setDeltaMovement(player.getLookAngle().scale(2.6));
		player.syncVelocity = true;
		FallGuard.protect(player, LONGEST);
		DIVES.put(player.getUUID(), new Dive(player.getY(), player.level().getServer().getTickCount() + LONGEST));
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Dive>> it = DIVES.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Dive> entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.isInWater() || player.getAbilities().flying || server.getTickCount() > entry.getValue().deadline()
					|| !ThorAbilities.wields(player)) {
				it.remove();
			} else if (player.onGround()) {
				it.remove();
				land(player, player.level(), entry.getValue().from());
			}
		}
	}

	/** From the ground, not from where he is: the server mostly learns that he has landed when it has him one tick away from it. */
	private static void land(ServerPlayer player, ServerLevel level, double from) {
		ThorWeaponItem.Might might = ThorAbilities.might(player);
		double below = Footing.at(level, player.getX(), player.getY(), player.getZ());
		Vec3 ground = Double.isNaN(below) ? player.position() : new Vec3(player.getX(), below, player.getZ()), center = ground.add(0, OVER, 0);
		double height = from - center.y, radius = radius(height);
		List<LivingEntity> hit = Combat.inRadius(player, center, radius);
		for (LivingEntity e : hit) {
			double fade = 1 - 0.6 * Math.min(1, Math.sqrt(e.distanceToSqr(center)) / radius);
			ThorAbilities.shock(player, level, might, e, (float) (damage(height) * fade), PLAYERS);
			Combat.knock(e, e.position().subtract(center), 1.3 * fade, 0.45 * fade + 0.15);
		}
		if (!hit.isEmpty()) ThorAbilities.chain(player, level, might, hit.getFirst(), might.arc(), hit::contains);
		ThorAbilities.light(player, level, ground);
		new ServerPlayerCaster(player).emitCastEvent(ThorAbilities.DIVE, ActionSlot.UTILITY);
	}

	static double radius(double height) {
		return 3.5 + Math.clamp(height / 8, 0, 4);
	}

	static double damage(double height) {
		return 8 + Math.clamp(height * 0.4, 0, 10);
	}
}
