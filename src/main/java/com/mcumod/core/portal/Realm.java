package com.mcumod.core.portal;

import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * A world the Bifrost knows by name, without having been there: Midgard, then each new planet.
 *
 * @param arrival where one lands; the way out is looked for around it
 */
public record Realm(Identifier id, ResourceKey<Level> level, Function<ServerLevel, PortalMark> arrival) {

	/** Translation key of its name. */
	public String name() {
		return id.toLanguageKey("realm");
	}
}
