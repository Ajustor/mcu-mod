package com.mcumod.client.hud;

import com.mcumod.phases.phase2.synth.SynthLife;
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
		HeroHud.gauge(new HeroHud.Gauge(SynthLife.ENERGY, 0xFFFFD23F, 0xFFFF4A3D, 0.2f, (player, pool) -> SyntheticBody.is(player)));
	}

	private static void hide(Identifier bar) {
		HudElementRegistry.replaceElement(bar, shown -> (g, delta) -> {
			var player = Minecraft.getInstance().player;
			if (player == null || !SyntheticBody.is(player)) shown.extractRenderState(g, delta);
		});
	}
}
