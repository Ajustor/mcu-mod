package com.mcumod.client.render.loki;

import com.mcumod.client.OldWorld;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.LokiPathRules;
import com.mcumod.phases.loki.Vanish;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** What the path of Loki shows, besides his own figure, which belongs to the story. */
public final class LokiPathClient {

	private LokiPathClient() {
	}

	public static void register() {
		LokiLight.register();
		OldWorld.forget(FaceView::forget);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || client.isPaused()) return;
			FaceView.tick();
			shimmer(client);
		});
	}

	/** From close by one makes out that somebody is there. Only the others: whoever has vanished sees themselves. */
	private static void shimmer(Minecraft client) {
		if (client.player == null || client.level.getGameTime() % 2 != 0) return;
		for (Player player : client.level.players()) {
			if (player == client.player || !Vanish.is(player) || player.distanceTo(client.player) > LokiPathRules.SHIMMER) continue;
			RandomSource random = client.level.getRandom();
			client.level.addParticle(new DustParticleOptions(random.nextInt(5) == 0 ? LokiPath.GOLD : LokiPath.EMERALD, 0.35f), player.getRandomX(0.6), player.getRandomY(), player.getRandomZ(0.6), 0, 0.01, 0);
		}
	}
}
