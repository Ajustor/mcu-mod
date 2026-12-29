package com.mcumod.compat.voicechat;

import com.mcumod.McuMod;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Voices out of a closed helmet, for whoever hears them. Only ever loaded by Simple Voice Chat, which looks for it on servers
 * too: nothing else may mention this class.
 */
public final class HelmetVoicePlugin implements VoicechatPlugin {

	@Override
	public String getPluginId() {
		return McuMod.MOD_ID;
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) listen(registration);
	}

	static void listen(EventRegistration registration) {
		registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, event -> heard(event, event.getEntityId()));
		// How the members of a group hear each other. It comes through a channel that has the identity of who speaks, though nothing
		// promises it: should that change, nobody known has that identity, and the voice is left alone.
		registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, event -> heard(event, event.getId()));
	}

	private static void heard(ClientReceiveSoundEvent event, UUID speaker) {
		short[] samples = event.getRawAudio();
		if (HelmetVoices.HERE.heard(event.getId(), speaker, samples)) event.setRawAudio(samples);
	}
}
