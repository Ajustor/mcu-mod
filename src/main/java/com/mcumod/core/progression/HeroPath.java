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

	/** What the path of the super-soldiers looks like to those of the flawed serum. Not a path: never registered. */
	public static final HeroPath RED_SKULL = new HeroPath("red_skull", 0xFFB9363C);
	/** The same, for those of the winter serum. */
	public static final HeroPath WINTER_SOLDIER = new HeroPath("winter_soldier", 0xFF93A4B5);

	private static final Map<String, HeroPath> ALL = new LinkedHashMap<>();

	public HeroPath(String id, int color) {
		this(id, color, HeroProgress.MAX_LEVEL);
	}

	/** Its name, its colour and its plan for whoever has that serum. */
	public HeroPath as(Serum serum) {
		if (!id.equals(Serum.PATH)) return this;
		return serum == Serum.FLAWED ? RED_SKULL : serum == Serum.WINTER ? WINTER_SOLDIER : this;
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
