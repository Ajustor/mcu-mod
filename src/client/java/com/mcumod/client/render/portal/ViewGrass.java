package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.lang.reflect.Constructor;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Immersive VFX keeps one map of the grass around the camera. Drawing the far side of a portal in the same frame moved it there and back:
 * what grows on one side then showed through the walls of the other. Each view has a map of its own here, and the player's is left alone.
 */
public final class ViewGrass {

	/** By the picture of each view. */
	private static final Map<RenderTarget, Object> MAPS = new ConcurrentHashMap<>();
	private static boolean failed;

	private ViewGrass() {
	}

	/** The one to use for what is being drawn, or null for the player's own. @param kind the class of that mod's map */
	public static Object current(Class<?> kind) {
		RenderTarget picture = LivePortals.target();
		if (picture == null || failed) return null;
		Object map = MAPS.get(picture);
		if (map == null) {
			try {
				Constructor<?> made = kind.getDeclaredConstructor();
				made.setAccessible(true);
				MAPS.put(picture, map = made.newInstance());
			} catch (ReflectiveOperationException | RuntimeException e) {
				failed = true;
				McuMod.LOGGER.warn("Grass seen through portals is that of Immersive VFX as it comes", e);
			}
		}
		return map;
	}

	/** Something grew or was cut somewhere: that mod only tells its own map. */
	public static void changed(Object map) {
		if (MAPS.isEmpty() || MAPS.containsValue(map)) return;
		for (Object other : MAPS.values()) call(other, "invalidate");
	}

	/** That view is no more. */
	static void release(RenderTarget picture) {
		Object map = MAPS.remove(picture);
		if (map != null) call(map, "close");
	}

	private static void call(Object map, String what) {
		try {
			map.getClass().getMethod(what).invoke(map);
		} catch (ReflectiveOperationException e) {
			if (!failed) McuMod.LOGGER.warn("Immersive VFX has no {} for its grass any more", what, e);
			failed = true;
		}
	}
}
