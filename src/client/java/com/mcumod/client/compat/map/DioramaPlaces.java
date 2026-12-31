package com.mcumod.client.compat.map;

import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.assistant.travel.Spots;
import dev.diorama.api.DioramaAddon;
import dev.diorama.api.DioramaApi;
import dev.diorama.api.Waypoint;

/** Only ever loaded by Diorama itself: its points are places one may be flown to. */
public final class DioramaPlaces implements DioramaAddon {

	@Override
	public void onReady(DioramaApi api) {
		Spots.add("Diorama", () -> api.waypoints().all().stream().filter(Waypoint::visible).map(point -> new Spot(point.name(), point.dimension().toString(), point.pos().x(), point.pos().y(), point.pos().z(), true)).toList());
	}
}
