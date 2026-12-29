package com.mcumod.client.render;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

/** Who is disguised as whom on this server, near or far. */
public final class DisguisedFaces {

	private static Map<UUID, ResolvableProfile> worn = Map.of();

	private DisguisedFaces() {
	}

	public static void set(Map<UUID, ResolvableProfile> all) {
		worn = all;
	}

	/** The skin they borrowed, or null. */
	public static PlayerSkin of(UUID player) {
		ResolvableProfile looks = worn.get(player);
		return looks == null ? null : skin(looks);
	}

	public static PlayerSkin skin(ResolvableProfile looks) {
		return Minecraft.getInstance().playerSkinRenderCache().getOrDefault(looks).playerSkin();
	}
}
