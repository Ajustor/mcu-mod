package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalSight;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * EntityCulling leaves out whoever the player's own eye cannot see, such as those behind a hill: a portal shows them all the same. Nobody is left out of the
 * view through one, and those at its far end go on moving their legs. Without EntityCulling nothing here does anything.
 */
final class CullingBridge {

	private static final double AROUND = PortalSight.RADIUS * 16;

	/** The far ends that are being looked through, in the player's own world. Asked from another thread: never changed, only replaced. */
	private static volatile List<Vec3> ends = List.of();
	private static Hooks hooks = find();

	private CullingBridge() {
	}

	/** Its switch, which only the thread that draws ever asks about. */
	private record Hooks(Method isShowingAll, Method showAll) {
	}

	/** Until closed, everybody is drawn. */
	interface Pause extends AutoCloseable {

		@Override
		void close();
	}

	private static Hooks find() {
		if (!FabricLoader.getInstance().isModLoaded("entityculling")) return null;
		Hooks found;
		try {
			Class<?> api = Class.forName("dev.tr7zw.entityculling.versionless.api.EntityCullingAPIVersionless");
			found = new Hooks(api.getMethod("isRenderBypass"), api.getMethod("setRenderBypass", boolean.class));
		} catch (ReflectiveOperationException | LinkageError e) {
			McuMod.LOGGER.warn("This version of EntityCulling is not known: creatures may be missing from portals", e);
			return null;
		}
		try {
			Class<?> mod = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
			Function<Entity, Boolean> looked = CullingBridge::isLookedAt;
			mod.getMethod("addDynamicEntityWhitelist", Function.class).invoke(mod.getField("instance").get(null), looked);
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			McuMod.LOGGER.warn("This version of EntityCulling is not known: creatures seen through portals may not move their legs", e);
		}
		return found;
	}

	private static boolean isLookedAt(Entity one) {
		for (Vec3 end : ends) if (end.closerThan(one.position(), AROUND)) return true;
		return false;
	}

	static void lookAt(List<Vec3> places) {
		if (!ends.equals(places)) ends = List.copyOf(places);
	}

	static Pause pause() {
		Hooks culling = hooks;
		if (culling == null) return () -> { };
		try {
			Object before = culling.isShowingAll.invoke(null);
			culling.showAll.invoke(null, true);
			return () -> set(culling, before);
		} catch (IllegalAccessException | InvocationTargetException e) {
			return fails(e);
		}
	}

	private static void set(Hooks culling, Object before) {
		try {
			culling.showAll.invoke(null, before);
		} catch (IllegalAccessException | InvocationTargetException e) {
			fails(e);
		}
	}

	private static Pause fails(Exception e) {
		hooks = null;
		McuMod.LOGGER.warn("EntityCulling can no longer be told about portals", e);
		return () -> { };
	}
}
