package com.mcumod.client.render.ultron;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RubbleRenderer;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronEntities;
import com.mcumod.phases.ultron.entity.UltronRules;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** What one sees of Ultron: his bodies, their light, what he throws, and the town he lifts. */
public final class UltronView {

	private UltronView() {
	}

	public static void register() {
		for (UltronRenderer.Shape shape : UltronRenderer.Shape.values()) ModelLayerRegistry.registerModelLayer(shape.layer, () -> UltronRenderer.Model.layer(shape));
		ModelLayerRegistry.registerModelLayer(CarrierRenderer.LAYER, CarrierRenderer::layer);
		EntityRendererRegistry.register(UltronEntities.ULTRON_SENTINEL, context -> new UltronRenderer<>(context, UltronRenderer.Shape.SENTINEL, "ultron_sentinel", 1.03f));
		EntityRendererRegistry.register(UltronEntities.ULTRON_STRIKER, context -> new UltronRenderer<>(context, UltronRenderer.Shape.STRIKER, "ultron_striker", 0.98f));
		EntityRendererRegistry.register(UltronEntities.ULTRON, context -> new UltronRenderer<>(context, UltronRenderer.Shape.MASTER, "ultron", 1.22f));
		EntityRendererRegistry.register(UltronEntities.ULTRON_CARRIER, CarrierRenderer::new);
		EntityRendererRegistry.register(UltronEntities.ULTRON_DEBRIS, context -> new RubbleRenderer<>(context, 1f));
		RisingView.register();
		UltronDrone.ray = (drone, burning) -> ray(drone, UltronDrone.PALM_REACH, burning, 0.13f);
		Ultron.beam = (ultron, burning) -> ray(ultron, Ultron.REACH, burning, 0.26f);
		UltronDrone.thrust = UltronView::thrust;
	}

	/** A thread of light while it is only a threat. */
	private static void ray(com.mcumod.phases.story.entity.Trooper from, double reach, boolean burning, float width) {
		Vec3 end = Combat.lookEnd(from, reach), palm = palm(from);
		if (!burning) {
			BeamRenderer.add(palm, end, UltronDrone.RED, 0.014f, 2);
			BeamRenderer.glow(palm, UltronDrone.RED, 0.12f + Math.min(from.actionTime(), UltronRules.SWEEP_SIGN) * 0.012f, 2);
			return;
		}
		BeamRenderer.add(palm, end, UltronDrone.RED, width, 2);
		BeamRenderer.glow(end, UltronDrone.RED, width * 3.4f, 2);
		DynamicLights.flash(end, 12, 2);
		from.level().addParticle(ParticleTypes.LAVA, end.x, end.y, end.z, 0, 0, 0);
	}

	/** At the end of the arm it holds out. */
	private static Vec3 palm(com.mcumod.phases.story.entity.Trooper one) {
		Vec3 ahead = one.getViewVector(1f), aside = new Vec3(-ahead.z, 0, ahead.x).normalize();
		return one.getEyePosition().add(ahead.scale(0.85)).add(aside.scale(0.3)).add(0, -0.25, 0);
	}

	private static void thrust(UltronDrone one, boolean host) {
		boolean flies = one.kind() == UltronDrone.Kind.CARRIER || one.isArriving();
		if (flies && one.action() != com.mcumod.phases.story.entity.Trooper.DAZED) {
			Vec3 ahead = Vec3.directionFromRotation(0, one.getYRot()), aside = new Vec3(-ahead.z, 0, ahead.x);
			double wide = one.kind() == UltronDrone.Kind.CARRIER ? 1.45 : 0.16, up = one.kind() == UltronDrone.Kind.CARRIER ? 0.5 : 0.05;
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = one.position().add(aside.scale(side * wide)).add(0, up, 0);
				BeamRenderer.add(at, at.add(0, -0.55, 0).subtract(one.getDeltaMovement().scale(0.5)), 0xFF7A3C, wide > 1 ? 0.12f : 0.06f, 2);
				if (one.tickCount % 3 == 0) one.level().addParticle(ParticleTypes.SMOKE, at.x, at.y - 0.4, at.z, 0, -0.05, 0);
			}
		}
		// His mind: nobody should have to look for the one he is in.
		if (host) {
			Vec3 heart = one.position().add(0, 1.4, 0);
			BeamRenderer.glow(heart, UltronDrone.RED, 1.25f + 0.25f * (float) Math.sin(one.tickCount * 0.5), 2);
			BeamRenderer.add(one.position().add(0, 2.2, 0), one.position().add(0, 9, 0), UltronDrone.RED, 0.07f, 2);
			DynamicLights.flash(heart, 13, 2);
		}
	}
}
