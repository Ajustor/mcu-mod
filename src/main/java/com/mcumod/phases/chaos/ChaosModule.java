package com.mcumod.phases.chaos;

import com.mcumod.core.Leaving;
import com.mcumod.phases.Renunciation;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

/** The path of Wanda Maximoff. */
public final class ChaosModule {

	private static final int PERIOD = 20;

	private ChaosModule() {
	}

	public static void register() {
		ChaosAttachments.bootstrap();
		ChaosFx.register();
		ChaosGlide.register();
		ChaosPath.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				ChaosGlide.tick(player);
				if ((server.getTickCount() + player.getId()) % PERIOD != 0) continue;
				ChaosPath.update(player);
				Awakening.look(player);
			}
			Grasp.tick();
			Dread.tick();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !Ward.stops(victim, source, amount));
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player) undo(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> undo(player));
		Renunciation.ends(ChaosPath.PATH, player -> {
			undo(player);
			ChaosPath.update(player);
		});
		Leaving.listen(gone -> Grasp.drop(gone.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Grasp.clear();
			Dread.clear();
		});
	}

	private static void undo(ServerPlayer player) {
		ChaosGlide.end(player);
		Grasp.drop(player.getUUID());
		player.removeAttached(ChaosAttachments.CALLED);
	}
}
