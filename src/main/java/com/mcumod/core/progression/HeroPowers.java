package com.mcumod.core.progression;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Reads and changes a player's hero progression (attachments {@code hero_profile} and {@code hero_progress}). */
public final class HeroPowers {

	private HeroPowers() {
	}

	public static HeroProfile profile(Player player) {
		return player.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
	}

	public static boolean has(Player player, String path) {
		return profile(player).has(path);
	}

	public static HeroProgress progress(Player player) {
		return player.getAttachedOrElse(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
	}

	/** Rank of a skill; bought ranks of a path the player no longer has do not count. */
	public static int rank(Player player, String skillId) {
		SkillNode node = SkillTree.get(skillId);
		if (node == null || (!node.isInnate() && !has(player, node.path()))) return 0;
		return progress(player).rank(skillId);
	}

	public static float bonus(Player player, String path, SkillNode.Passive kind) {
		return path == null || !has(player, path) ? 0f : progress(player).bonus(path, kind);
	}

	/** {@code base} damage raised by the path's DAMAGE passives, and by the reactor. */
	public static float damage(Player player, String path, float base) {
		float power = HeroProfile.IRON_MAN.equals(path) ? ArcReactor.of(player).power : 0f;
		return base * (1f + bonus(player, path, SkillNode.Passive.DAMAGE) + power);
	}

	/** Opens a path (reactor installed, serum drunk, hammer lifted...). */
	public static void grantPath(ServerPlayer player, String path) {
		HeroProfile profile = profile(player);
		if (profile.has(path)) return;
		player.setAttached(McuAttachments.HERO_PROFILE, profile.with(path));
		player.sendSystemMessage(Component.translatable("message.mcu.path_unlocked", pathName(path))
				.withStyle(ChatFormatting.GOLD));
	}

	public static void addXp(ServerPlayer player, String path, int amount) {
		if (path == null || amount <= 0 || !has(player, path)) return;
		HeroProgress before = progress(player);
		HeroProgress after = before.addXp(path, amount);
		if (after.xp(path) == before.xp(path)) return;
		player.setAttached(McuAttachments.HERO_PROGRESS, after);
		int level = after.level(path);
		if (level > before.level(path)) {
			player.sendSystemMessage(Component.translatable("message.mcu.level_up", pathName(path), level)
					.withStyle(ChatFormatting.AQUA));
			player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
		}
	}

	public static Component pathName(String path) {
		return Component.translatable("hero_path.mcu." + path);
	}
}
