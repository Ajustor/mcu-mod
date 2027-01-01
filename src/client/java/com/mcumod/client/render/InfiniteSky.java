package com.mcumod.client.render;

import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.synth.Infinite;
import net.minecraft.client.Minecraft;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Violet, for a few seconds, over every world: the six stones are in one chest. */
public final class InfiniteSky {

	private static final Vector3fc SKY = new Vector3f(0.30f, 0.10f, 0.55f), HAZE = new Vector3f(0.52f, 0.26f, 0.72f), LIGHT = new Vector3f(0.85f, 0.72f, 1f);

	private InfiniteSky() {
	}

	/** From 0 to 1. */
	public static float strength() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || LivePortals.isDrawing()) return 0;
		Long since = mc.level.getAttached(McuAttachments.INFINITE_SKY);
		if (since == null) return 0;
		float age = mc.level.getGameTime() - since + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		return age < 0 || age >= Infinite.SKY ? 0 : Math.min(1, Math.min(age / 15, (Infinite.SKY - age) / 60));
	}

	public static Object tint(EnvironmentAttribute<?> what, Object value) {
		Vector3fc to = what == EnvironmentAttributes.SKY_COLOR ? SKY : what == EnvironmentAttributes.FOG_COLOR ? HAZE : what == EnvironmentAttributes.SKY_LIGHT_COLOR ? LIGHT : null;
		if (to == null || !(value instanceof Vector3fc was)) return value;
		float in = strength();
		return in <= 0.003f ? value : new Vector3f(was).lerp(to, in);
	}
}
