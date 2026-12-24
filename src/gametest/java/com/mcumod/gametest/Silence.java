package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/** The test clients make no noise, title screen music included. Only loaded by the test runs. */
public final class Silence implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		// Scenes begin as ordinary humans, without being asked.
		if (!"start".equals(System.getenv("MCU_SHOWCASE"))) McuConfig.setStartingPower(McuConfig.NONE);
		ClientLifecycleEvents.CLIENT_STARTED.register(Silence::mute);
		// The test framework puts the default options back once the game has started, and between tests.
		ClientTickEvents.START_CLIENT_TICK.register(Silence::mute);
	}

	private static void mute(Minecraft mc) {
		if (mc.options.getFinalSoundSourceVolume(SoundSource.MASTER) == 0) return;
		mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
		McuMod.LOGGER.info("[check] {} muted, volume {}", mc.options.getFinalSoundSourceVolume(SoundSource.MASTER) == 0 ? "ok" : "FAIL",
				mc.options.getFinalSoundSourceVolume(SoundSource.MASTER));
	}
}
