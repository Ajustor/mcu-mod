package com.mcumod.client.render.outriders;

import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.outriders.Dusk;
import com.mcumod.phases.outriders.OutriderModule;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/** The day goes out over a city that is attacked: sky, haze, clouds and the light on the ground, more and more as one comes near. */
public final class DuskSky {

	private static final Vector3fc SKY = new Vector3f(0.075f, 0.055f, 0.085f), HAZE = new Vector3f(0.175f, 0.105f, 0.095f), LIGHT = new Vector3f(0.80f, 0.68f, 0.78f);

	private DuskSky() {
	}

	/** From 0 to 1, where the eye is. */
	public static float strength() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || LivePortals.isDrawing()) return 0;
		Dusk dusk = mc.level.getAttached(OutriderModule.DUSK);
		if (dusk == null) return 0;
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		return dusk.strength(mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), eye.x, eye.z);
	}

	/** What the game is about to draw with, darkened. */
	public static Object darken(EnvironmentAttribute<?> what, Object value) {
		boolean sky = what == EnvironmentAttributes.SKY_COLOR, haze = what == EnvironmentAttributes.FOG_COLOR, light = what == EnvironmentAttributes.SKY_LIGHT_COLOR, cloud = what == EnvironmentAttributes.CLOUD_COLOR,
				rise = what == EnvironmentAttributes.SUNRISE_SUNSET_COLOR, factor = what == EnvironmentAttributes.SKY_LIGHT_FACTOR;
		if (!sky && !haze && !light && !cloud && !rise && !factor) return value;
		float in = strength();
		if (in <= 0.003f) return value;
		if (factor) return (Float) value * (1 - 0.52f * in);
		if (value instanceof Vector4fc four) {
			if (rise) return new Vector4f(four.x(), four.y(), four.z(), four.w() * (1 - in));
			return new Vector4f(Mth.lerp(in, four.x(), 0.13f), Mth.lerp(in, four.y(), 0.09f), Mth.lerp(in, four.z(), 0.11f), four.w());
		}
		// A night is darker than that: it stays so.
		Vector3fc was = (Vector3fc) value, to = sky ? SKY : haze ? HAZE : LIGHT;
		return light ? new Vector3f(was).lerp(new Vector3f(was).mul(to), in) : new Vector3f(was).lerp(new Vector3f(Math.min(was.x() * 0.8f + 0.02f, to.x()), Math.min(was.y() * 0.8f + 0.02f, to.y()), Math.min(was.z() * 0.8f + 0.02f, to.z())), in);
	}
}
