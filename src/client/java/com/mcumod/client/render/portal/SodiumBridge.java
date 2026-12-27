package com.mcumod.client.render.portal;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.core.SectionPos;
import org.joml.Matrix4fc;

/**
 * Sodium replaces the terrain of the game with its own, and finds it through the one main renderer. While a portal's
 * view is drawn, that place is lent to the view's. Without Sodium nothing here does anything.
 */
public final class SodiumBridge {

	private static final boolean PRESENT = FabricLoader.getInstance().isModLoaded("sodium");
	private static boolean keepingLevel;

	private SodiumBridge() {
	}

	static boolean isPresent() {
		return PRESENT;
	}

	/** The main renderer's place, taken by a view until closed. */
	interface Loan extends AutoCloseable {

		/** What the terrain is drawn through. */
		void lens(Matrix4fc projection);

		@Override
		void close();
	}

	private static final Loan NOTHING = new Loan() {
		@Override
		public void lens(Matrix4fc projection) {
		}

		@Override
		public void close() {
		}
	};

	static Loan lend(LevelRenderer view, FogRenderer fog) {
		return PRESENT ? SodiumTerrain.lend(view, fog) : NOTHING;
	}

	/** What is behind what must be looked for again. */
	public static void lookAgain(LevelRenderer view) {
		if (PRESENT) SodiumTerrain.lookAgain(view);
	}

	static void trade(LevelRenderer view) {
		if (PRESENT) SodiumTerrain.trade(view);
	}

	static void release(LevelRenderer view) {
		if (PRESENT) SodiumTerrain.release(view);
	}

	static boolean isBuilt(LevelRenderer view, SectionPos section) {
		return SodiumTerrain.isBuilt(view, section);
	}

	static void changed(LevelRenderer view, int x, int y, int z) {
		SodiumTerrain.changed(view, x, y, z);
	}

	/** A chunk kept outside the ring around the player: Sodium only watches the ring. */
	public static void farChunkLoaded(ClientLevel level, int x, int z) {
		if (PRESENT) SodiumTerrain.farChunkLoaded(level, x, z);
	}

	/** Does something that names another level without the main terrain leaving its own. */
	static void keepingLevel(Runnable action) {
		keepingLevel = true;
		try (VoxyBridge.Pause quiet = VoxyBridge.pause()) {
			action.run();
		} finally {
			keepingLevel = false;
		}
	}

	public static boolean isKeepingLevel() {
		return keepingLevel;
	}
}
