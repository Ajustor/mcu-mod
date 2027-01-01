package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import com.mcumod.core.Leaving;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Symbiotes: no path, but a companion over whatever hero one is. */
public final class SymbioteModule {

	private SymbioteModule() {
	}

	public static void register() {
		SymbioteAttachments.bootstrap();
		SymbioteEntities.register();
		SymbioteFx.register();
		SymbiotePowers.register();
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id("black_meteorite"), BlackMeteoriteFeature.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Lash.tick();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) Symbiote.tick(player, (server.getTickCount() + player.getId()) % 20 == 0);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && player != victim) Symbiote.killed(player, victim);
		});
		Leaving.listen(Symbiote::left);
		McuCore.INPUT_ROUTER.takeOver(caster -> caster.handle(Player.class).filter(Symbiote::isOut).isPresent(), (caster, slot) -> caster.handle(Player.class).map(player -> Symbiote.strain(player).powers().get(slot))
				.map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Symbiote.clear();
			Lash.clear();
		});
	}
}
