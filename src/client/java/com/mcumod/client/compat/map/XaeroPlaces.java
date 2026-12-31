package com.mcumod.client.compat.map;

import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.assistant.travel.Spots;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.set.WaypointSet;
import xaero.hud.minimap.world.MinimapWorld;

/** The points of Xaero's Minimap, in the world one is in. */
public final class XaeroPlaces {

	private XaeroPlaces() {
	}

	public static void register() {
		if (FabricLoader.getInstance().isModLoaded("xaerominimap")) Spots.add("Xaero's Minimap", Points::all);
	}

	/** Apart: only touched when it is there. */
	private static final class Points {
		static List<Spot> all() {
			List<Spot> all = new ArrayList<>();
			MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
			MinimapWorld world = session == null ? null : session.getWorldManager().getAutoWorld();
			if (world == null || world.getDimId() == null) return all;
			for (WaypointSet set : world.getIterableWaypointSets()) for (Waypoint point : set.getWaypoints()) {
				if (!point.isDisabled()) all.add(new Spot(point.getLocalizedName(), world.getDimId().identifier().toString(), point.getX(), point.isYIncluded() ? point.getY() : 0, point.getZ(), point.isYIncluded()));
			}
			return all;
		}
	}
}
