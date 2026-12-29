package com.mcumod.client.render;

import com.mojang.authlib.GameProfile;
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

	/** Whom they look like, or null. */
	public static GameProfile looks(UUID player) {
		ResolvableProfile looks = worn.get(player);
		return looks == null ? null : looks.partialProfile();
	}

	/** The skin of somebody whose looks were borrowed, whether they play here or not; null if nobody did. */
	public static PlayerSkin borrowed(UUID from) {
		for (ResolvableProfile looks : worn.values()) if (looks.partialProfile().id().equals(from)) return skin(looks);
		return null;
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
