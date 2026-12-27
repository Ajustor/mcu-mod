package com.mcumod.client.render.portal;

import java.lang.reflect.Field;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkStatus;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.caffeinemc.mods.sodium.client.util.GameRendererStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.core.SectionPos;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** The part of {@link SodiumBridge} that names Sodium's classes: only loaded when it is installed. */
final class SodiumTerrain {

	private static final Field TERRAIN = field(LevelRenderer.class, SodiumWorldRenderer.class);
	private static final Field FOG = field(FogRenderer.class, FogParameters.class);
	private static final Field MAIN_FOG = field(GameRenderer.class, FogRenderer.class);

	private SodiumTerrain() {
	}

	/** Sodium adds these fields itself: found by type, their names are its own business. */
	private static Field field(Class<?> owner, Class<?> type) {
		for (Field field : owner.getDeclaredFields()) {
			if (field.getType() != type) continue;
			field.setAccessible(true);
			return field;
		}
		throw new IllegalStateException("This version of Sodium is not known: no " + type.getSimpleName() + " in " + owner.getSimpleName());
	}

	@SuppressWarnings("unchecked")
	private static <T> T get(Field field, Object owner) {
		try {
			return (T) field.get(owner);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void set(Field field, Object owner, Object value) {
		try {
			field.set(owner, value);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static SodiumWorldRenderer of(LevelRenderer renderer) {
		return get(TERRAIN, renderer);
	}

	static SodiumBridge.Loan lend(LevelRenderer view, FogRenderer fog) {
		Minecraft minecraft = Minecraft.getInstance();
		LevelRenderer main = minecraft.levelRenderer;
		SodiumWorldRenderer terrain = of(main);
		FogRenderer mainFog = get(MAIN_FOG, minecraft.gameRenderer);
		FogParameters mist = get(FOG, mainFog);
		Matrix4f projection = (Matrix4f) ((GameRendererStorage) minecraft.gameRenderer).sodium$getProjectionMatrix();
		Matrix4f lens = new Matrix4f(projection);
		set(TERRAIN, main, of(view));
		set(FOG, mainFog, get(FOG, fog));
		return new SodiumBridge.Loan() {
			@Override
			public void lens(Matrix4fc other) {
				projection.set(other);
			}

			@Override
			public void close() {
				projection.set(lens);
				set(FOG, mainFog, mist);
				set(TERRAIN, main, terrain);
			}
		};
	}

	static void lookAgain(LevelRenderer view) {
		SodiumWorldRenderer terrain = of(view);
		if (terrain != null) terrain.scheduleTerrainUpdate();
	}

	static void trade(LevelRenderer view) {
		LevelRenderer main = Minecraft.getInstance().levelRenderer;
		SodiumWorldRenderer terrain = of(main);
		set(TERRAIN, main, of(view));
		set(TERRAIN, view, terrain);
	}

	static void release(LevelRenderer view) {
		of(view).setLevel(null);
	}

	static boolean isBuilt(LevelRenderer view, SectionPos section) {
		return of(view).isSectionReady(section.x(), section.y(), section.z());
	}

	static void changed(LevelRenderer view, int x, int y, int z) {
		of(view).scheduleRebuildForChunk(x, y, z, false);
	}

	static void farChunkLoaded(ClientLevel level, int x, int z) {
		ChunkTrackerHolder.get(level).onChunkStatusAdded(x, z, ChunkStatus.FLAG_HAS_BLOCK_DATA);
	}
}
