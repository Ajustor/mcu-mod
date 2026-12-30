package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** The test clients make no noise, title screen music included. What the mod would have played is written down. Only loaded by the test runs. */
public final class Silence implements ClientModInitializer {

	private static final Map<Identifier, List<SoundInstance>> HEARD = new ConcurrentHashMap<>();

	static List<SoundInstance> heard(SoundEvent sound) {
		return new ArrayList<>(HEARD.getOrDefault(sound.location(), List.of()));
	}

	static int count(SoundEvent sound) {
		return heard(sound).size();
	}

	/** Nothing was heard yet, says the next scene. */
	static void forget() {
		HEARD.clear();
	}

	@Override
	public void onInitializeClient() {
		// Scenes begin as ordinary humans, without being asked.
		if (!"start".equals(System.getenv("MCU_SHOWCASE"))) McuConfig.setStartingPower(McuConfig.NONE);
		ClientLifecycleEvents.CLIENT_STARTED.register(Silence::mute);
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> mc.getSoundManager().addListener((sound, known, range) -> {
			if (!sound.getIdentifier().getNamespace().equals(McuMod.MOD_ID)) return;
			if (HEARD.computeIfAbsent(sound.getIdentifier(), id -> new CopyOnWriteArrayList<>()).isEmpty()) McuMod.LOGGER.info("[check] heard {}", sound.getIdentifier());
			HEARD.get(sound.getIdentifier()).add(sound);
		}));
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
