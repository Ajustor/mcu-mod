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
	/** The synthetic body their mind is in, 0 for their own. */
	public static final RenderStateDataKey<Integer> SYNTHETIC = RenderStateDataKey.create(() -> "mcu:synthetic");
	/** How much of the Hulk they are, 0 to 1, while transforming too. */
	public static final RenderStateDataKey<Float> BULK = RenderStateDataKey.create(() -> "mcu:bulk");
	/** Seen from the Mirror Dimension, while they are in the real world. */
	public static final RenderStateDataKey<Boolean> GHOST = RenderStateDataKey.create(() -> "mcu:ghost");
	/** The Cloak of Levitation on the back. */
	public static final RenderStateDataKey<Boolean> MASK = RenderStateDataKey.create(() -> "mcu:mask");
	public static final RenderStateDataKey<Boolean> CLOAK = RenderStateDataKey.create(() -> "mcu:cloak");
	/** 1 closed, 0 open. */
	public static final RenderStateDataKey<Float> HELMET = RenderStateDataKey.create(() -> "mcu:helmet");
	/** Energy kept by the vibranium suit, 0 to 1: its veins glow that much. */
	public static final RenderStateDataKey<Float> KINETIC = RenderStateDataKey.create(() -> "mcu:kinetic");
	/** Gestures, leaning, and how far each piece of a suit has closed. */
	public static final RenderStateDataKey<com.mcumod.client.anim.BodyAnim.Frame> BODY = RenderStateDataKey.create(() -> "mcu:body");
	public static final Identifier HULK_SKIN = McuMod.id("textures/entity/hulk.png");
	/** How far a standing suit is open, 0 to 1. */
	public static final RenderStateDataKey<Float> OPENING = RenderStateDataKey.create(() -> "mcu:opening");
	/** How much of the body the Mark 50 covers, 0 to 1. */
	public static final RenderStateDataKey<Float> NANO = RenderStateDataKey.create(() -> "mcu:nano");
	/** What it is flowing over, by piece; absent once it covers everything. */
	public static final RenderStateDataKey<net.minecraft.world.item.ItemStack[]> NANO_UNDER = RenderStateDataKey.create(() -> "mcu:nano_under");
	/** What its right arm has become, and how far. */
	public static final RenderStateDataKey<com.mcumod.client.anim.BodyAnim.Tool> NANO_TOOL = RenderStateDataKey.create(() -> "mcu:nano_tool");
	/** Held in webs. */
	public static final RenderStateDataKey<Boolean> WEBBED = RenderStateDataKey.create(() -> "mcu:webbed");
	/** Which arc reactor, from 0. */
	public static final RenderStateDataKey<Integer> REACTOR = RenderStateDataKey.create(() -> "mcu:reactor");
	/** What the colours of a ghost are multiplied by: pale blue, see-through. */
	public static final int GLASS = 0x68BFE4FF;

	public static boolean isGhost(net.minecraft.client.renderer.entity.state.EntityRenderState state) {
		return Boolean.TRUE.equals(state.getData(GHOST));
	}

	/** ARC_ENERGY ratio 0..1, drives the reactor pulse. */
	public static final RenderStateDataKey<Float> ARC_RATIO = RenderStateDataKey.create(() -> "mcu:arc_ratio");
	/** OVERHEAT ratio 0..1 (surge flicker). */
	public static final RenderStateDataKey<Float> HEAT_RATIO = RenderStateDataKey.create(() -> "mcu:heat_ratio");
}
