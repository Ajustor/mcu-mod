package com.mcumod.phases.phase1.ability;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * "Whosoever holds this hammer, if he be worthy...": worthiness is a score. Each monster slain gives one point,
 * killing a villager or an iron golem wipes it. {@link #REQUIRED} points lift Mjolnir.
 */
public final class Worthiness {

	public static final int REQUIRED = 25;

	private Worthiness() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player) judge(player, victim);
		});
	}

	public static boolean isWorthy(Player player) {
		return player.isCreative() || SyntheticBody.of(player) == SyntheticBody.VISION || HeroPowers.profile(player).valor() >= REQUIRED;
	}

	private static void judge(ServerPlayer player, LivingEntity victim) {
		HeroProfile profile = HeroPowers.profile(player);
		int valor = profile.valor();
		int next = valor;
		if (victim instanceof Enemy) next = Math.min(REQUIRED * 4, valor + 1);
		else if (victim instanceof AbstractVillager || victim instanceof IronGolem) next = 0;
		if (next == valor) return;
		player.setAttached(McuAttachments.HERO_PROFILE, profile.withValor(next));
		if (valor < REQUIRED && next >= REQUIRED) {
			player.sendSystemMessage(Component.translatable("message.mcu.worthy").withStyle(ChatFormatting.AQUA));
		} else if (valor >= REQUIRED && next < REQUIRED) {
			player.sendSystemMessage(Component.translatable("message.mcu.unworthy").withStyle(ChatFormatting.RED));
		}
	}

	/** The powers of Thor, for whoever a weapon of his obeys. Vision lifts it, he is not its heir. */
	public static void inherit(ServerPlayer player) {
		if (!SyntheticBody.is(player)) HeroPowers.grantPath(player, ThorAbilities.PATH);
	}

	/** Thor's weapons do not stay with those they do not obey: they fall at their feet. The worthy become Thor's heirs. */
	public static void enforce(ServerPlayer player) {
		HammerCall.update(player);
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!(stack.getItem() instanceof ThorWeaponItem weapon)) continue;
			if (weapon.obeys(player)) {
				HammerCall.claim(stack, player);
				if (!player.getAttachedOrElse(McuAttachments.HAMMER_LAID_DOWN, false)) inherit(player);
				continue;
			}
			player.getInventory().setItem(i, ItemStack.EMPTY);
			player.spawnAtLocation(player.level(), stack); // stands there at once, see RestingMjolnir
			player.sendOverlayMessage(weapon.refusal(player));
		}
	}
}
