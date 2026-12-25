package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.core.hud.HudSpace;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Asks the Diorama minimap, when it is there, which parts of the screen it covers. */
final class MinimapBridge {

	private static Method covered = find();

	private MinimapBridge() {
	}

	private static Method find() {
		if (!FabricLoader.getInstance().isModLoaded("diorama")) return null;
		try {
			return Class.forName("dev.diorama.MinimapHud").getMethod("covered");
		} catch (ReflectiveOperationException | LinkageError e) {
			McuMod.LOGGER.warn("This version of Diorama is not known: its map may cover the abilities", e);
			return null;
		}
	}

	/** The map, then the lines under it: left, top, right, bottom of each. */
	static List<HudSpace.Area> covered() {
		if (covered == null) return List.of();
		try {
			if (!(covered.invoke(null) instanceof int[] at)) return List.of();
			List<HudSpace.Area> areas = new ArrayList<>();
			for (int i = 0; i + 3 < at.length; i += 4) {
				if (at[i + 2] > at[i] && at[i + 3] > at[i + 1]) areas.add(new HudSpace.Area(at[i], at[i + 1], at[i + 2], at[i + 3]));
			}
			return areas;
		} catch (ReflectiveOperationException e) {
			covered = null;
			McuMod.LOGGER.warn("Diorama no longer says where its map is", e);
			return List.of();
		}
	}
}
