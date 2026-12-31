package com.mcumod.phases;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.KeyAssignment;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.AntTactics;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;

/**
 * There were eight keys for abilities, there are five: whoever had put something on the last three finds it on another, or is told once. And
 * the arms of Doctor Octopus once lifted their wearer with a key: where that was, they are now drawn in.
 */
public final class FiveKeys {

	private FiveKeys() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> joined(connection.player));
	}

	public static void joined(ServerPlayer player) {
		HeroProgress before = HeroPowers.progress(player);
		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		HeroProgress renamed = KeyAssignment.replace(McuCore.INPUT_ROUTER, caster, before, Octopus.LIFT, Octopus.STOW);
		KeyAssignment.Moved moved = KeyAssignment.moveFromReserve(McuCore.INPUT_ROUTER, caster, renamed, slot -> isUsedSometimes(player, slot));
		if (moved.progress().equals(before)) return;
		player.setAttached(McuAttachments.HERO_PROGRESS, moved.progress());
		List<Component> lost = moved.left().stream().filter(ability -> isTheirs(player, ability))
				.map(ability -> (Component) Component.translatable("skill.mcu." + ability.path())).toList();
		if (lost.isEmpty()) return;
		player.sendSystemMessage(Component.translatable("message.mcu.five_keys", ComponentUtils.formatList(lost, Component.literal(", ")), Component.keybind("key.mcu.skills")));
	}

	/** A power they lost keeps its place in the save, but there is nothing to say about it. */
	private static boolean isTheirs(ServerPlayer player, AbilityId ability) {
		SkillNode node = SkillTree.forAbility(ability);
		return node == null || HeroPowers.has(player, node.path());
	}

	/** Keys of a suit they may not have on, or of a body that is not theirs now. */
	private static boolean isUsedSometimes(ServerPlayer player, ActionSlot slot) {
		boolean fifth = slot == ActionSlot.SLOT_5, third = slot == ActionSlot.UTILITY;
		if (HeroPowers.has(player, HeroProfile.IRON_MAN) && !third) return true;
		if (HeroPowers.has(player, PantherAbilities.PATH) && !third && !fifth) return true;
		return uses(player, HulkAbilities.PATH, HulkAbilities.ROCK, fifth) || uses(player, SpiderAbilities.PATH, SpiderTactics.TRAP, fifth)
				|| uses(player, AntAbilities.PATH, AntTactics.PROJECTION, fifth);
	}

	/** Four keys at once, and the fifth with that skill. */
	private static boolean uses(ServerPlayer player, String path, AbilityId last, boolean fifth) {
		return HeroPowers.has(player, path) && (!fifth || HeroPowers.rank(player, last.path()) > 0);
	}
}
