package com.mcumod.phases.phase2.synth;

import com.mcumod.core.Leaving;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StonePanels;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The Mind Stone on the forehead of Vision: in him or out of him, never both. Without it he lives on, with less. */
public final class VisionStone {

	/** Held, the wheel: his body, or the stone. A tap goes from one to the other. */
	public static final AbilityId WHEEL = AbilityId.mcu("vision_wheel");
	public static final AbilityId SOCKET = AbilityId.mcu("vision_stone");

	/** Who let go of the way back at once: that was a wave. */
	private static final Set<ServerPlayer> WAVES = new HashSet<>();

	private VisionStone() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Turn());
		registry.register(new Socket());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (WAVES.isEmpty()) return;
			for (ServerPlayer player : List.copyOf(WAVES)) {
				if (player.isAlive() && isInUse(player)) McuCore.PIPELINE.cast(StonePanels.WAVE, new AbilityContext(new ServerPlayerCaster(player), ActionSlot.SLOT_8, AbilitySource.INNATE, 1));
			}
			WAVES.clear();
		});
		Leaving.listen(WAVES::remove);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAVES.clear());
	}

	private static boolean isVision(Player player) {
		return SyntheticBody.of(player) == SyntheticBody.VISION;
	}

	/** Known by both sides, as all that follows. */
	public static boolean has(Player player) {
		return isVision(player) && !player.getAttachedOrElse(McuAttachments.STONELESS, false);
	}

	public static boolean isInUse(Player player) {
		return has(player) && player.getAttachedOrElse(McuAttachments.MIND_IN_USE, false);
	}

	/** The key is his: with a gauntlet on it is that of its stones. */
	public static boolean turns(Player player) {
		return isVision(player) && InfinityGauntletItem.selected(player) == null;
	}

	/** Chosen on the wheel. */
	public static void use(ServerPlayer player, boolean mind) {
		if (!isVision(player) || !player.isAlive() || player.isSpectator()) return;
		if (mind && !has(player)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.vision_stoneless"));
			return;
		}
		if (mind) player.setAttached(McuAttachments.MIND_IN_USE, true);
		else player.removeAttached(McuAttachments.MIND_IN_USE);
		player.sendOverlayMessage(mind ? InfinityStone.MIND.title() : Component.translatable("screen.mcu.vision_wheel.body"));
	}

	static void wave(ServerPlayer player) {
		WAVES.add(player);
	}

	/** They are in that body from now on, with its stone or without. */
	static void enter(ServerPlayer player, boolean stoneless) {
		player.removeAttached(McuAttachments.MIND_IN_USE);
		if (stoneless) player.setAttached(McuAttachments.STONELESS, true);
		else player.removeAttached(McuAttachments.STONELESS);
	}

	private static final class Turn extends PlayerAbility {
		Turn() {
			super(WHEEL, null, AbilityCost.free(3));
		}

		@Override
		protected boolean canUse(Player player) {
			return isVision(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			use(player, !isInUse(player));
			return true;
		}
	}

	/** Out of his forehead, or back on it. */
	private static final class Socket extends PlayerAbility {
		Socket() {
			super(SOCKET, null, AbilityCost.free(10));
		}

		@Override
		protected boolean canUse(Player player) {
			return isVision(player) || Infinite.uses(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (Infinite.is(player)) return Infinite.socket(player, level);
			boolean out = has(player);
			ItemStack carried = out ? ItemStack.EMPTY : NanoGauntlet.carried(player, InfinityStone.MIND);
			if (!out && carried.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.vision_no_stone"));
				return false;
			}
			if (!out) carried.shrink(1);
			enter(player, out);
			if (out) {
				ItemStack stone = new ItemStack(Phase2Items.MIND_STONE);
				if (!player.getInventory().add(stone)) player.spawnAtLocation(level, stone);
			}
			level.playSound(null, player.blockPosition(), out ? SoundEvents.AMETHYST_BLOCK_BREAK : SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.7f);
			player.sendOverlayMessage(Component.translatable(out ? "message.mcu.vision_stone_out" : "message.mcu.vision_stone_in"));
			return true;
		}
	}
}
