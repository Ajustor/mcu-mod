package com.mcumod.gametest;

import com.mcumod.McuMod;
import dev.diorama.api.BlockCoord;
import dev.diorama.api.DimensionId;
import dev.diorama.api.DioramaAddon;
import dev.diorama.api.DioramaApi;
import dev.diorama.api.NewWaypoint;
import dev.diorama.api.WaypointBatch;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;

/** Puts a point on the maps of others, as their player would. Each part is only loaded along with its map. */
final class MapSide {

	private MapSide() {
	}

	public static final class Diorama implements DioramaAddon {
		private static DioramaApi api;

		@Override
		public void onReady(DioramaApi ready) {
			api = ready;
		}

		static boolean add(String name, int x, int y, int z) {
			if (api == null || api.world().isEmpty()) return false;
			return api.waypoints().edit(api.world().get(), api.waypoints().revision(), WaypointBatch.builder().add(NewWaypoint.builder(name, DimensionId.OVERWORLD, BlockCoord.of(x, y, z)).build()).build()).applied();
		}
	}

	@JourneyMapPlugin(apiVersion = "2.0.0", require = false)
	public static final class Journey implements IClientPlugin {
		private static IClientAPI api;

		@Override
		public String getModId() {
			return "mcu-gametest";
		}

		@Override
		public void initialize(IClientAPI ready) {
			api = ready;
		}

		static boolean add(String name, int x, int y, int z) {
			if (api == null) return false;
			api.addWaypoint(McuMod.MOD_ID, WaypointFactory.createWaypoint(McuMod.MOD_ID, new BlockPos(x, y, z), name, Level.OVERWORLD, false));
			return true;
		}
	}

	static final class Xaero {
		static boolean add(String name, int x, int y, int z) {
			var session = BuiltInHudModules.MINIMAP.getCurrentSession();
			var world = session == null ? null : session.getWorldManager().getAutoWorld();
			if (world == null || world.getCurrentWaypointSet() == null) return false;
			world.getCurrentWaypointSet().add(new Waypoint(x, y, z, name, name.substring(0, 1), 3));
			return true;
		}
	}
}
