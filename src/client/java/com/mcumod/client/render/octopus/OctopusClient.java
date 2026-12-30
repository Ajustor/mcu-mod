package com.mcumod.client.render.octopus;

import com.mcumod.McuMod;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.mixin.SpecialModelRenderersAccessor;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.octopus.OctopusArms;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** Everything one sees of the mechanical arms. */
public final class OctopusClient {

	private OctopusClient() {
	}

	public static void register() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new ArmsLayer(avatar));
		});
		SpecialModelRenderersAccessor.mcu$types().put(McuMod.id("octopus_arms"), ArmsItem.Unbaked.CODEC);
		ArmsView.register();
		ArmsWalk.register();
		HeroHud.gauge(new HeroHud.Gauge(Octopus.CHARGE, 0xFFC7D26A, 0xFFFF6A3D, 0.15f, (player, pool) -> OctopusArms.wears(player) && pool.isEnabled(Octopus.CHARGE)));
	}
}
