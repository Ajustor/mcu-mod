package com.mcumod.client.render;

import com.mcumod.McuMod;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/**
 * Extra data copied from synced attachments into entity render states during extraction
 * ({@code AvatarRendererMixin}). Layers only read render states, never entities (26.x render-state split).
 */
public final class McuRenderData {

	private McuRenderData() {
	}

	/** Player has the Iron Man path (arc reactor installed). */
	public static final RenderStateDataKey<Boolean> IRON_MAN = RenderStateDataKey.create(() -> "mcu:iron_man");
	/** Player is currently the Hulk. */
	public static final RenderStateDataKey<Boolean> HULK = RenderStateDataKey.create(() -> "mcu:hulk");
	public static final Identifier HULK_SKIN = McuMod.id("textures/entity/hulk.png");
	/** ARC_ENERGY ratio 0..1, drives the reactor pulse. */
	public static final RenderStateDataKey<Float> ARC_RATIO = RenderStateDataKey.create(() -> "mcu:arc_ratio");
	/** OVERHEAT ratio 0..1 (surge flicker). */
	public static final RenderStateDataKey<Float> HEAT_RATIO = RenderStateDataKey.create(() -> "mcu:heat_ratio");
}
