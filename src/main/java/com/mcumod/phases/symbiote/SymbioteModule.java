package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

/** Symbiotes: no path, but a companion over whatever hero one is. */
public final class SymbioteModule {

	private SymbioteModule() {
	}

	public static void register() {
		SymbioteAttachments.bootstrap();
		SymbioteEntities.register();
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id("black_meteorite"), BlackMeteoriteFeature.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) Symbiote.tick(player, (server.getTickCount() + player.getId()) % 20 == 0);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && player != victim) Symbiote.killed(player, victim);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Symbiote.clear());
	}
}
