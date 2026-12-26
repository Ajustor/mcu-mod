package com.mcumod.client.compat.modmenu;

import com.mcumod.client.gui.AssistantScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Only ever loaded by Mod Menu: opens our settings from its list. */
public final class ModMenuEntry implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return AssistantScreen::new;
	}
}
