package com.mcumod.core.progression;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A hero path: its own level, experience, skill points and skill tree. A player may own several.
 *
 * @param id    stable save id (also the lang key {@code hero_path.mcu.<id>})
 * @param color ARGB accent used by the skill screen and the HUD
 * @param maxLevel where it stops: enough points for the trunk of its tree and one branch, never two
 */
public record HeroPath(String id, int color, int maxLevel) {

	private static final Map<String, HeroPath> ALL = new LinkedHashMap<>();

	public HeroPath(String id, int color) {
		this(id, color, HeroProgress.MAX_LEVEL);
	}

	public static synchronized HeroPath register(HeroPath path) {
		if (ALL.putIfAbsent(path.id(), path) != null) throw new IllegalStateException("Duplicate hero path " + path.id());
		return path;
	}

	public static HeroPath byId(String id) {
		return ALL.get(id);
	}

	/** Registration order = tab order. */
	public static Collection<HeroPath> all() {
		return Collections.unmodifiableCollection(ALL.values());
	}
}
