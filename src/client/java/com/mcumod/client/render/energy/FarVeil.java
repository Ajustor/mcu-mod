package com.mcumod.client.render.energy;

import com.mcumod.McuMod;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.energy.EnergyDome;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * What a dome hides is hidden as well by a mod that draws the land beyond the render distance (Voxy). What such a mod remembers is left as it is,
 * on the disk too: only what it draws from it is another land, {@link FarLand}, for as long as {@link DomeVeil} hides the place. Without
 * such a mod nothing here does anything.
 */
public final class FarVeil {

	/** @param what the shape of a dome, or its ground: the same as long as nothing else is to be seen */
	record Told(Object what, Supplier<FarLand> land) {

		@Override
		public boolean equals(Object other) {
			return other instanceof Told told && told.what.equals(what);
		}

		@Override
		public int hashCode() {
			return what.hashCode();
		}
	}

	private static volatile boolean there = FabricLoader.getInstance().isModLoaded("voxy");

	private FarVeil() {
	}

	/** Once for each frame. @param hidden among {@code domes}, those that hide something from where one is */
	static void follow(ClientLevel level, List<EnergyDome> domes, List<EnergyDome> hidden) {
		if (!there || LivePortals.isDrawing()) return;
		try {
			VoxyVeil.follow(told(level, domes), told(level, hidden), level.getMaxY());
		} catch (RuntimeException | LinkageError problem) {
			giveUp(problem);
		}
	}

	/** Said once: what is drawn from then on is what that mod knows. */
	static void giveUp(Throwable problem) {
		if (!there) return;
		there = false;
		McuMod.LOGGER.warn("This version of Voxy is not known: from far away it shows what domes hide ({})", problem.toString());
	}

	static boolean isThere() {
		return there;
	}

	private static List<Told> told(ClientLevel level, List<EnergyDome> domes) {
		if (domes.isEmpty()) return List.of();
		List<Told> told = new ArrayList<>(domes.size());
		for (EnergyDome dome : domes) {
			if (dome.core() <= 0) continue;
			if (!dome.whole()) {
				Meadow meadow = Meadow.of(dome);
				told.add(new Told(meadow, () -> FarLand.of(meadow)));
				continue;
			}
			ClearLand.Land land = ClearLand.of(level, dome.source());
			boolean sky = level.dimensionType().hasSkyLight();
			if (land != null) told.add(new Told(land.ground(), () -> FarLand.of(land.ground(), sky)));
		}
		return told;
	}
}
