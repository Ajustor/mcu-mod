package com.mcumod.client.render.energy;

import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.gui.BaseDomeScreen;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.energy.DomeGroundPayload;
import com.mcumod.core.energy.EnergyModule;
import com.mcumod.core.energy.EnergyRipplePayload;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.phases.story.entity.StoryEntities;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** What one sees of shields, domes and shots of energy. */
public final class EnergyClient {

	private EnergyClient() {
	}

	public static void register() {
		DomeView.register();
		ShieldView.register();
		BaseDomeScreen.register();
		// All light, no body.
		EntityRendererRegistry.register(EnergyModule.SHOT, NoopRenderer::new);
		EntityRendererRegistry.register(StoryEntities.ENERGY_BOLT, NoopRenderer::new);
		EnergyShot.trail = (shot, from) -> {
			if (DomeVeil.hides(shot.getX(), shot.getY(), shot.getZ())) return;
			from = from.add(OwnWeapons.stray(shot, -1f));
			Vec3 to = shot.position().add(OwnWeapons.stray(shot, 0f)), tail = to.subtract(shot.getDeltaMovement().normalize().scale(Math.min(1.6, to.distanceTo(from) + 0.3)));
			float width = shot.blast() > 0 ? 0.2f : 0.09f;
			BeamRenderer.add(tail, to, shot.colour(), width, 2);
			if (shot.blast() > 0) BeamRenderer.glow(to, shot.colour(), 0.55f, 2);
			DynamicLights.flash(to, shot.blast() > 0 ? 11 : 7, 2);
		};
		ClientPlayNetworking.registerGlobalReceiver(DomeGroundPayload.TYPE, (payload, context) -> {
			if (context.client().level != null) ClearLand.told(context.client().level, payload.source(), payload.ground());
		});
		if (FarVeil.isThere()) ClientPlayNetworking.registerGlobalReceiver(DomeGroundPayload.Far.TYPE, (payload, context) -> {
			if (context.client().level != null) ClearLand.told(context.client().level, payload.told().source(), payload.told().ground());
		});
		ClientPlayNetworking.registerGlobalReceiver(EnergyRipplePayload.TYPE, (payload, context) -> {
			if (payload.carrier() < 0) {
				DomeView.ripple(payload.at(), payload.strength());
				return;
			}
			Entity carrier = context.client().level == null ? null : context.client().level.getEntity(payload.carrier());
			if (carrier != null) ShieldView.struck(carrier, payload.at());
		});
	}
}
