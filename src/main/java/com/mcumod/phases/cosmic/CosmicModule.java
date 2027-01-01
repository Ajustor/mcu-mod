package com.mcumod.phases.cosmic;

import com.mcumod.phases.Renunciation;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

/** A star in the body: won late, from an engine that goes as fast as light. */
public final class CosmicModule {

	private static final int PERIOD = 20;

	private CosmicModule() {
	}

	public static void register() {
		LightEngineBlock.bootstrap();
		CosmicAttachments.bootstrap();
		CosmicFx.register();
		CosmicPath.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				CosmicPath.tick(player);
				LightJump.tick(player);
				if ((server.getTickCount() + player.getId()) % PERIOD == 0) CosmicPath.update(player);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !CosmicPath.takes(victim, source, amount));
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player) CosmicPath.undo(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> LightJump.forget(player));
		Renunciation.ends(CosmicPath.PATH, player -> {
			CosmicPath.undo(player);
			CosmicPath.update(player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CosmicPath.clear();
			LightJump.clear();
		});
	}
}
