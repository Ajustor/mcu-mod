package com.mcumod.client.render.symbiote;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.symbiote.Strain;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The body a symbiote makes around somebody, or that is its own (tools/symbiote_bodies.py): a skin, the flesh that swells out of it, a jaw, a tongue, claws and blades. */
class SymbioteBody<S extends HumanoidRenderState> extends HumanoidModel<S> {

	private static final String[] BULK = {"bulk_body", "bulk_right_arm", "bulk_left_arm", "bulk_right_leg", "bulk_left_leg"};
	private static final float[] HANGS = {0.05f, 0.4f, 0.35f, 0.05f};

	final ModelPart rightBlade, leftBlade;
	private final ModelPart jaw;
	private final ModelPart[] bulk = new ModelPart[BULK.length], tongue = new ModelPart[4];

	SymbioteBody(ModelPart root) {
		super(root);
		Function<String, ModelPart> parts = root.createPartLookup();
		for (int i = 0; i < bulk.length; i++) bulk[i] = parts.apply(BULK[i]);
		for (int i = 0; i < tongue.length; i++) tongue[i] = parts.apply("tongue_" + i);
		jaw = parts.apply("jaw");
		rightBlade = parts.apply("right_blade");
		leftBlade = parts.apply("left_blade");
	}

	static ModelLayerLocation layer(Strain strain) {
		return new ModelLayerLocation(McuMod.id("symbiote_" + strain.id()), "main");
	}

	/** @param what "" its skin, "_wave" when each pixel of it is reached, "_flesh" a piece of it for what grows out of the body */
	static Identifier texture(Strain strain, String what) {
		return McuMod.id("textures/entity/symbiote/symbiote_" + strain.id() + what + ".png");
	}

	static void register(Strain strain) {
		ModelLayerRegistry.registerModelLayer(layer(strain), () -> SuitModelLoader.loadMoving("symbiote_" + strain.id()));
	}

	/**
	 * After the pose.
	 *
	 * @param swell 0 as slim as whoever is inside, 1 all of its flesh
	 * @param open  its jaw, 0 to 1
	 * @param right how far the blade of the right arm is out, and that of the left
	 */
	void live(float swell, float open, float right, float left, float time) {
		float breath = 1 + 0.012f * Mth.sin(time * 0.11f);
		for (ModelPart part : bulk) {
			part.visible = swell > 0;
			part.xScale = part.zScale = Mth.lerp(swell, 0.55f, 1f) * breath;
			part.yScale = Mth.lerp(swell, 0.7f, 1f);
		}
		jaw.xRot = 0.62f * open + 0.03f * Mth.sin(time * 0.11f);
		float out = Mth.clamp((open - 0.35f) / 0.4f, 0f, 1f);
		tongue[0].visible = out > 0;
		tongue[0].xScale = tongue[0].yScale = tongue[0].zScale = Math.max(0.01f, out);
		for (int i = 0; i < tongue.length; i++) {
			tongue[i].xRot = HANGS[i] + 0.16f * Mth.sin(time * 0.31f - i * 0.9f);
			tongue[i].yRot = 0.22f * Mth.sin(time * 0.23f - i * 0.8f);
		}
		blade(rightBlade, right);
		blade(leftBlade, left);
	}

	private static void blade(ModelPart blade, float out) {
		blade.visible = out > 0.02f;
		blade.yScale = Math.max(0.01f, out);
		blade.xScale = blade.zScale = 0.5f + 0.5f * out;
	}
}
