package com.mcumod.client.compat.map;

import com.mcumod.McuMod;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.assistant.travel.Spots;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.waypoint.Waypoint;

/** Only ever loaded by JourneyMap itself. */
@JourneyMapPlugin(apiVersion = "2.0.0", require = false)
public final class JourneyMapPlaces implements IClientPlugin {

	@Override
	public String getModId() {
		return McuMod.MOD_ID;
	}

	@Override
	public void initialize(IClientAPI api) {
		Spots.add("JourneyMap", () -> api.getAllWaypoints().stream().filter(Waypoint::isEnabled).map(point -> new Spot(point.getName(), point.getPrimaryDimension(), point.getX(), point.getY(), point.getZ(), true)).toList());
	}
}
