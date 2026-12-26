package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Voxy draws the land beyond the render distance, for one world and one camera. It is set aside while a portal's view
 * is prepared or drawn: otherwise it starts a second engine for the view, which it then waits for forever when the
 * world is left, and follows the wrong camera. Without Voxy nothing here does anything.
 */
public final class VoxyBridge {

	private static Hooks hooks = find();
	/** The engine of the world left for space, while the player is up there: building it again would stop the game for a second. */
	private static Object parked, parkedWorld;
	private static ResourceKey<Level> parkedLevel;
	/** The planet one has landed on, where Voxy does without. */
	private static ResourceKey<Level> without;

	private VoxyBridge() {
	}

	private record Hooks(Field engine, Field world, Object config, Field enabled, Method setWorld, Method running, Method start) {
	}

	/** Until closed, Voxy knows of no engine and starts none. */
	interface Pause extends AutoCloseable {

		@Override
		void close();
	}

	private static Hooks find() {
		if (!FabricLoader.getInstance().isModLoaded("voxy")) return null;
		try {
			Class<?> holder = Class.forName("me.cortex.voxy.client.core.IVoxyRenderSystemHolder");
			Class<?> config = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
			return new Hooks(field("VoxyRenderSystem"), field("WorldIdentifier"), config.getField("CONFIG").get(null), config.getField("enabled"),
					holder.getMethod("voxy$setWorld", Level.class), holder.getMethod("voxy$getRenderSystem"), holder.getMethod("voxy$createRenderer"));
		} catch (ReflectiveOperationException | LinkageError e) {
			McuMod.LOGGER.warn("This version of Voxy is not known: it is left alone when portals are drawn", e);
			return null;
		}
	}

	/** Voxy adds these fields to the game's class: found by type, their names are its own business. */
	private static Field field(String type) throws NoSuchFieldException {
		for (Field field : LevelRenderer.class.getDeclaredFields()) {
			if (!field.getType().getSimpleName().equals(type)) continue;
			field.setAccessible(true);
			return field;
		}
		throw new NoSuchFieldException(type);
	}

	static Pause pause() {
		Hooks voxy = hooks;
		if (voxy == null) return () -> { };
		LevelRenderer main = Minecraft.getInstance().levelRenderer;
		try {
			Object engine = voxy.engine.get(main), world = voxy.world.get(main);
			boolean enabled = voxy.enabled.getBoolean(voxy.config);
			voxy.engine.set(main, null);
			voxy.world.set(main, null);
			voxy.enabled.setBoolean(voxy.config, false);
			return () -> {
				try {
					voxy.engine.set(main, engine);
					voxy.world.set(main, world);
					voxy.enabled.setBoolean(voxy.config, enabled);
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			};
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Aboard a ship, to space or from there. Voxy has nothing to draw up there, and the engine of the world one left waits for the
	 * return. On another planet it does without: closing one engine and starting another would show.
	 */
	static void crossing(ClientLevel from, ClientLevel to, Runnable change) {
		boolean up = Space.isSpace(to), earth = Space.planet(to) == Planet.EARTH;
		without = up || earth ? null : to.dimension();
		if (hooks == null || earth && !to.dimension().equals(parkedLevel)) {
			unpark(); // somebody who joined the game in space: the engine it made there is closed as it should
			change.run();
			return;
		}
		LevelRenderer main = Minecraft.getInstance().levelRenderer;
		try {
			if (parked == null && hooks.engine.get(main) != null) {
				parked = hooks.engine.get(main);
				parkedWorld = hooks.world.get(main);
				parkedLevel = from.dimension();
			}
			boolean enabled = hooks.enabled.getBoolean(hooks.config);
			hooks.engine.set(main, null);
			hooks.enabled.setBoolean(hooks.config, false);
			try {
				change.run();
			} finally {
				hooks.enabled.setBoolean(hooks.config, enabled);
			}
			hooks.world.set(main, null); // without a world it starts no engine
			if (to.dimension().equals(parkedLevel)) unpark();
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Voxy is to know nothing of that world: it opens a store on the disk for each it keeps, which stops the game for a second. */
	public static boolean ignores(Level level) {
		return Space.isSpace(level) || level.dimension().equals(without);
	}

	/** Gives Voxy back the engine set aside: to go on with it, or to close it as it should when the player leaves by another way. */
	public static void unpark() {
		without = null;
		if (parked == null) return;
		LevelRenderer main = Minecraft.getInstance().levelRenderer;
		try {
			hooks.engine.set(main, parked);
			hooks.world.set(main, parkedWorld);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		} finally {
			parked = parkedWorld = null;
			parkedLevel = null;
		}
	}

	/** The player walked into another level without the game starting it from nothing. */
	static void arrived(ClientLevel level) {
		if (hooks == null) return;
		LevelRenderer main = Minecraft.getInstance().levelRenderer;
		try {
			hooks.setWorld.invoke(main, level);
			if (hooks.running.invoke(main) == null) hooks.start.invoke(main);
		} catch (ReflectiveOperationException e) {
			McuMod.LOGGER.warn("Voxy could not follow through the portal", e);
			hooks = null;
		}
	}
}
