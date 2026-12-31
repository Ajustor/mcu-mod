package com.mcumod.phases.falcon;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Flying by a friend who falls is enough to catch them. They come down with whoever caught them, or let go with a crouch of their own. */
public final class WingCatch {

	private static final double REACH = 3.5, FALLS = -0.5;
	/** Ticks before the same one is caught again. */
	private static final int AGAIN = 60;

	private static final Map<ServerPlayer, ServerPlayer> CARRIED = new WeakHashMap<>();
	private static final Map<ServerPlayer, Integer> DROPPED = new WeakHashMap<>();
	private static ServerPlayer boards;

	private WingCatch() {
	}

	static void forget() {
		CARRIED.clear();
		DROPPED.clear();
	}

	/** For {@code ShoulderMixin}: that player may ride another one now. */
	public static boolean boards(Object one) {
		return one == boards;
	}

	static void tick(MinecraftServer server) {
		for (ServerPlayer rider : List.copyOf(CARRIED.keySet())) {
			ServerPlayer carrier = CARRIED.get(rider);
			boolean over = !carrier.isAlive() || carrier.isRemoved() || !FalconFlight.wears(carrier) || !rider.isAlive() || carrier.onGround() || carrier.isInWater() || !carrier.isFallFlying();
			if (rider.getVehicle() == carrier && !over) continue;
			if (rider.getVehicle() == carrier) rider.stopRiding();
			CARRIED.remove(rider);
			DROPPED.put(rider, rider.tickCount);
			FallGuard.untilLanding(rider);
			FallGuard.protect(rider, 40);
			tell(carrier);
			rider.setDeltaMovement(carrier.getKnownMovement().scale(0.3));
			rider.syncVelocity = true;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (FalconFlight.glides(player) && !player.isVehicle() && HeroPowers.rank(player, Falcon.CATCH) > 0) look(player);
		}
	}

	private static void look(ServerPlayer player) {
		for (ServerPlayer one : player.level().getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(REACH), one -> falls(one) && Combat.isFriend(player, one) && one != player)) {
			Integer last = DROPPED.get(one);
			if (last != null && one.tickCount >= last && one.tickCount < last + AGAIN) continue;
			boards = one;
			try {
				if (!one.startRiding(player)) continue;
			} finally {
				boards = null;
			}
			CARRIED.put(one, player);
			tell(player);
			FalconFlight.sound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.9f);
			Falcon.say(player, "caught");
			return;
		}
	}

	private static boolean falls(ServerPlayer one) {
		Vec3 pace = one.getKnownMovement();
		return !one.onGround() && pace.y < FALLS && !one.isFallFlying() && !one.getAbilities().flying && !one.isPassenger() && !one.isVehicle() && !one.isSpectator() && !one.isShiftKeyDown();
	}

	/** The game never tells the one who is ridden. */
	private static void tell(ServerPlayer carrier) {
		if (!carrier.hasDisconnected()) carrier.connection.send(new ClientboundSetPassengersPacket(carrier));
	}
}
