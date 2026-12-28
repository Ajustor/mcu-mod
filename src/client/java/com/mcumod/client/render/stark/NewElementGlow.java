package com.mcumod.client.render.stark;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.SpecialModelRenderersAccessor;
import com.mcumod.client.render.GeometryUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The light of the new element, over its model wherever it is shown: the game shades a plain item by the way it is turned, and
 * white light would look like grey metal. The numbers are those of tools/gen_accelerator.py, in sixteenths.
 */
public final class NewElementGlow implements NoDataSpecialModelRenderer {

	private static final RenderType CORE = RenderTypes.eyes(McuMod.id("textures/block/new_element_core.png")), HALO = RenderTypes.eyes(McuMod.id("textures/block/new_element_halo.png"));
	private static final float HALF = 9, SIDE = 3.6f, BAR = 1.3f, UP = 1.8f, CUT = BAR * 0.6f;
	/** Over the model, never in it. */
	private static final float OVER = 0.02f;

	public static void register() {
		SpecialModelRenderersAccessor.mcu$types().put(McuMod.id("new_element_glow"), Unbaked.CODEC);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, int overlay, boolean foil, int outline) {
		pose.pushPose();
		pose.translate(0.5f, 0.5f, 0.5f);
		pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
		out.submitCustomGeometry(pose, HALO, (p, vc) -> {
			for (int side = -1; side <= 1; side += 2) GeometryUtil.quadXY(p, vc, -HALF, HALF, HALF, -HALF, side * (BAR / 2 + 0.1f), -1, LightCoordsUtil.FULL_BRIGHT);
		});
		pose.translate(0, UP, 0);
		float half = SIDE * (float) Math.sqrt(3) - CUT + OVER, deep = BAR / 2 + OVER;
		for (int i = 0; i < 3; i++) {
			out.submitCustomGeometry(pose, CORE, (p, vc) -> {
				GeometryUtil.box(p, vc, -half, SIDE - BAR - OVER, -deep, half, SIDE + OVER, deep, -1, LightCoordsUtil.FULL_BRIGHT);
				GeometryUtil.box(p, vc, -CUT / 2, -2 * SIDE + CUT * 0.866f - OVER, -deep, CUT / 2, -2 * SIDE + 2 * BAR, deep, -1, LightCoordsUtil.FULL_BRIGHT);
			});
			pose.rotateDegrees(Axis.ZP, 120);
		}
		pose.popPose();
	}

	@Override
	public void getExtents(Consumer<Vector3fc> out) {
		for (int x = 0; x <= 1; x++) for (int y = 0; y <= 1; y++) out.accept(new Vector3f(x, y, 0.5f));
	}

	public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {

		public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

		@Override
		public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
			return new NewElementGlow();
		}

		@Override
		public MapCodec<Unbaked> type() {
			return CODEC;
		}
	}
}
