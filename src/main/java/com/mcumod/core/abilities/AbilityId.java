package com.mcumod.core.abilities;

/**
 * Stable ability identifier, e.g. {@code mcu:repulsor_shot}. Kept free of Minecraft classes so the core can be
 * unit-tested without bootstrapping the game; convert with {@code McuMod.id(path())} when needed.
 */
public record AbilityId(String namespace, String path) {

	public AbilityId {
		if (!namespace.matches("[a-z0-9_.-]+") || !path.matches("[a-z0-9_./-]+")) {
			throw new IllegalArgumentException("Invalid ability id " + namespace + ":" + path);
		}
	}

	public static AbilityId mcu(String path) {
		return new AbilityId("mcu", path);
	}

	public static AbilityId parse(String s) {
		int i = s.indexOf(':');
		return i < 0 ? mcu(s) : new AbilityId(s.substring(0, i), s.substring(i + 1));
	}

	@Override
	public String toString() {
		return namespace + ":" + path;
	}
}
