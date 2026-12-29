package com.mcumod.client.hud;

import com.mcumod.core.progression.SyntheticBody;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** In the body of Vision or Ultron one neither eats nor breathes: the bars that say so would only worry. */
public final class MachineHud {

	private MachineHud() {
	}

	public static void register() {
		hide(VanillaHudElements.FOOD_BAR);
		hide(VanillaHudElements.AIR_BAR);
	}

	private static void hide(Identifier bar) {
		HudElementRegistry.replaceElement(bar, shown -> (g, delta) -> {
			var player = Minecraft.getInstance().player;
			if (player == null || !SyntheticBody.is(player)) shown.extractRenderState(g, delta);
		});
	}
}
