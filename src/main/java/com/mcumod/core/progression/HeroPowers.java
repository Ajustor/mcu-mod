package com.mcumod.core.progression;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Reads and changes a player's hero progression (attachments {@code hero_profile} and {@code hero_progress}). */
public final class HeroPowers {

	/** By path: what the way a player has chosen does to all their damage. */
	private static final Map<String, ToDoubleFunction<Player>> TEMPERS = new HashMap<>();

	private HeroPowers() {
	}

	/** Said twice of a path, both count. */
	public static void temper(String path, ToDoubleFunction<Player> share) {
		TEMPERS.merge(path, share, (one, other) -> player -> one.applyAsDouble(player) * other.applyAsDouble(player));
	}

	/** Theirs for good, and saved. For what they can do now, see {@link #has} and {@link #paths}. */
	public static HeroProfile profile(Player player) {
		return player.getAttachedOrElse(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
	}

	/** Whether that path is open now. Both sides agree on it. */
	public static boolean has(Player player, String path) {
		return profile(player).has(path) || HeroProfile.IRON_MAN.equals(path) && isReopened(player);
	}

	/** Those that are open now. */
	public static Set<String> paths(Player player) {
		HeroProfile profile = profile(player);
		return !profile.ironMan() && isReopened(player) ? profile.with(HeroProfile.IRON_MAN).paths() : profile.paths();
	}

	/** The only place that says so: the reactor of their own suit stands for the one in the chest as long as they wear it, there or not. */
	public static boolean isReopened(Player player) {
		return !PlayerCaster.lent.is(player) && (opens(player, ArcReactor.inSuit(player)) || isGiven(player));
	}

	/** Whether the suit they wear was given to them. The suits say. */
	public static Predicate<Player> given = player -> false;

	/** They only have that path through a suit they were given: it does what it can, and teaches nothing. */
	public static boolean isGiven(Player player) {
		return !profile(player).ironMan() && !PlayerCaster.lent.is(player) && !SyntheticBody.is(player) && given.test(player) && !opens(player, ArcReactor.inSuit(player));
	}

	/** Whether a suit of theirs with that reactor, or null, is enough for the path of Iron Man once they are in it. */
	public static boolean opens(Player player, ArcReactor suit) {
		HeroProfile profile = profile(player);
		return ArcReactor.reopens(profile.ironMan() || player.getAttachedOrElse(McuAttachments.HAD_REACTOR, false), suit, SyntheticBody.is(player), profile.paths());
	}

	/** They had a reactor once: remembered when it leaves them. Those of before there was anything to remember have it or its experience. */
	public static void remember(ServerPlayer player) {
		if (!player.getAttachedOrElse(McuAttachments.HAD_REACTOR, false) && (profile(player).ironMan() || progress(player).xp(HeroProfile.IRON_MAN) > 0)) player.setAttached(McuAttachments.HAD_REACTOR, true);
	}

	public static HeroProgress progress(Player player) {
		return player.getAttachedOrElse(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
	}

	/** Which serum runs in this player. Says nothing of whether they are a super-soldier. Known of others by the server alone. */
	public static Serum serum(Player player) {
		return progress(player).serum();
	}

	/**
	 * A super-soldier made by that very serum. On the game of a player, only of themselves: what others see of it is in
	 * {@link com.mcumod.phases.skull.RedFace}.
	 */
	public static boolean has(Player player, Serum serum) {
		return has(player, Serum.PATH) && serum(player) == serum;
	}

	/**
	 * Drunk, or given: opens the path, or changes what made this super-soldier. They keep their level and are given their points
	 * back. Ask {@link #refuses} first. Does nothing to whoever has that one already.
	 */
	public static void inject(ServerPlayer player, Serum serum) {
		if (has(player, serum) || refuses(player, Serum.PATH)) return;
		boolean changes = has(player, Serum.PATH);
		HeroProgress before = progress(player);
		player.setAttached(McuAttachments.HERO_PROGRESS, before.inject(serum));
		grantPath(player, Serum.PATH);
		if (changes) player.sendSystemMessage(Component.translatable("message.mcu.serum." + serum.id()).withStyle(ChatFormatting.GOLD));
	}

	/** Rank of a skill; bought ranks of a path the player no longer has do not count. */
	public static int rank(Player player, String skillId) {
		SkillNode node = SkillTree.get(skillId);
		if (node == null) return 0;
		// Anybody may throw a shield; the Tesseract only answers to those of the flawed serum.
		if (!has(player, node.path())) return node.isInnate() && (node.serum() == null || node.serum() == Serum.ERSKINE) ? node.maxRank() : 0;
		return progress(player).rank(skillId);
	}

	/** Whether the player has learnt that (a book read...). Their own client is told too. */
	public static boolean knows(Player player, String knowledge) {
		return progress(player).knows(knowledge);
	}

	/** Points won otherwise than by a level, once for each thing they are won for. */
	public static void addPoints(ServerPlayer player, String path, int points, String what) {
		if (teach(player, HeroProgress.won(path, points, what))) player.sendSystemMessage(points == 1 ? Component.translatable("message.mcu.point_won", pathName(player, path)) : Component.translatable("message.mcu.points_won", points, pathName(player, path)));
	}

	/**
	 * Learnt for good, through death and points given back: the skills that depend on it (see {@link SkillNode#taught}) come at
	 * their level, whether the player has their path yet or not. Says nothing to the player. False if they knew already.
	 */
	public static boolean teach(ServerPlayer player, String knowledge) {
		HeroProgress before = progress(player);
		if (before.knows(knowledge)) return false;
		player.setAttached(McuAttachments.HERO_PROGRESS, before.learn(knowledge));
		return true;
	}

	public static float bonus(Player player, String path, SkillNode.Passive kind) {
		return path == null || !has(player, path) ? 0f : progress(player).bonus(path, kind);
	}

	/** {@code base} damage raised by the path's DAMAGE passives, and by the reactor. */
	public static float damage(Player player, String path, float base) {
		float power = HeroProfile.IRON_MAN.equals(path) ? ArcReactor.of(player).power : 0f;
		ToDoubleFunction<Player> temper = TEMPERS.get(path);
		return base * (1f + bonus(player, path, SkillNode.Passive.DAMAGE) + power) * (temper == null ? 1f : (float) temper.applyAsDouble(player));
	}

	/** The power this player has that keeps another out, or null. Read by both sides. */
	public static String against(Player player, String path) {
		return has(player, path) ? null : PathConflicts.between(profile(player).paths(), path).stream().findFirst().orElse(null);
	}

	/** Says why when a power cannot be had: ask before anything is used up. */
	public static boolean refuses(Player player, String path) {
		if (SyntheticBody.is(player) && !SyntheticBody.LEARNT.contains(path) && !has(player, path)) {
			if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("message.mcu.synth_refuses").withStyle(ChatFormatting.RED));
			return true;
		}
		String other = against(player, path);
		if (other == null) return false;
		if (player instanceof ServerPlayer server) server.sendOverlayMessage(conflict(path, other));
		return true;
	}

	public static Component conflict(String path, String other) {
		return Component.translatable("message.mcu.conflict", pathName(path), pathName(other)).withStyle(ChatFormatting.RED);
	}

	/** Opens a path (reactor installed, serum drunk, hammer lifted...), unless another power keeps it out. */
	public static void grantPath(ServerPlayer player, String path) {
		HeroProfile profile = profile(player);
		if (profile.has(path) || refuses(player, path)) return;
		player.setAttached(McuAttachments.HERO_PROFILE, profile.with(path));
		if (path.equals(ThorAbilities.PATH)) player.removeAttached(McuAttachments.HAMMER_LAID_DOWN);
		remember(player);
		player.sendSystemMessage(Component.translatable("message.mcu.path_unlocked", pathName(player, path))
				.withStyle(ChatFormatting.GOLD));
	}

	public static void addXp(ServerPlayer player, String path, int amount) {
		if (path == null || amount <= 0 || !has(player, path) || HeroProfile.IRON_MAN.equals(path) && (PlayerCaster.lent.is(player) || isGiven(player))) return;
		HeroProgress before = progress(player);
		HeroProgress after = before.addXp(path, amount);
		if (after.xp(path) == before.xp(path)) return;
		player.setAttached(McuAttachments.HERO_PROGRESS, after);
		int level = after.level(path);
		if (level > before.level(path)) {
			player.sendSystemMessage(Component.translatable("message.mcu.level_up", pathName(player, path), level)
					.withStyle(ChatFormatting.AQUA));
			player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
		}
	}

	public static Component pathName(String path) {
		return Component.translatable("hero_path.mcu." + path);
	}

	/** As it is called for this player: a super-soldier of the flawed serum is no Captain America. */
	public static Component pathName(Player player, String path) {
		HeroPath known = HeroPath.byId(path);
		return pathName(known == null ? path : known.as(serum(player)).id());
	}
}
