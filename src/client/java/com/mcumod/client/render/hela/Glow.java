package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** The green in them, whatever the light around: as strong as they say. */
public final class Glow<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {

	private final RenderType type;
	private final Function<S, Float> strength;

	Glow(RenderLayerParent<S, M> parent, String name, Function<S, Float> strength) {
		this(parent, "hela", name, strength);
	}

	/** @param folder where the picture is, among those of the creatures */
	public Glow(RenderLayerParent<S, M> parent, String folder, String name, Function<S, Float> strength) {
		super(parent);
		type = RenderTypes.eyes(McuMod.id("textures/entity/" + folder + "/" + name + "_glow.png"));
		this.strength = strength;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yaw, float pitch) {
		int v = (int) (255 * Mth.clamp(strength.apply(state), 0f, 1f));
		if (v > 4 && !state.isInvisible) out.submitModel(getParentModel(), state, pose, type, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v, null, 0);
	}
}
