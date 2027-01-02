package com.mcumod.phases.phase2.synth;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.core.network.StonePickPayload;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The stones of Vision: that of the Mind on his forehead, without which he lives on, with less; and whichever of the others he takes in, on his
 * chest. In him or out of him, never both. While one is in use his keys are those of the Infinity Gauntlet, see {@link Infinite}.
 */
public final class VisionStone {

	/** Held, the wheel: his body, or one of the stones. A tap goes from one to the other. */
	public static final AbilityId WHEEL = AbilityId.mcu("vision_wheel");
	public static final AbilityId SOCKET = AbilityId.mcu("vision_stone");

	private VisionStone() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Turn());
		registry.register(new Socket());
	}

	static boolean isVision(LivingEntity one) {
		return SyntheticBody.of(one) == SyntheticBody.VISION;
	}

	/** That of the Mind is told apart, on his forehead: a body has it unless said otherwise. */
	static GauntletStones stones(LivingEntity one) {
		GauntletStones own = one.getAttachedOrElse(McuAttachments.INFINITE_STONES, GauntletStones.EMPTY);
		int mind = InfinityStone.MIND.ordinal();
		boolean has = !one.getAttachedOrElse(McuAttachments.STONELESS, false);
		if (has == own.has(mind)) return own;
		if (!has) return own.without(mind);
		return own.isEmpty() ? GauntletStones.of(1 << mind) : new GauntletStones(own.set() | 1 << mind, own.selected(), own.previous(), own.origins());
	}

	static void keep(ServerPlayer player, GauntletStones stones) {
		if (stones.isEmpty()) {
			player.removeAttached(McuAttachments.INFINITE_STONES);
			player.removeAttached(McuAttachments.MIND_IN_USE);
		} else {
			player.setAttached(McuAttachments.INFINITE_STONES, stones);
		}
		if (stones.has(InfinityStone.MIND.ordinal())) player.removeAttached(McuAttachments.STONELESS);
		else player.setAttached(McuAttachments.STONELESS, true);
	}

	/** Known by both sides, as all that follows. */
	public static boolean has(Player player) {
		return isVision(player) && !player.getAttachedOrElse(McuAttachments.STONELESS, false);
	}

	/** What he does comes from one of his stones for now, rather than from his body. */
	public static boolean isInUse(Player player) {
		return isVision(player) && player.getAttachedOrElse(McuAttachments.MIND_IN_USE, false) && !stones(player).isEmpty();
	}

	/** Nobody sees them: neither on his forehead nor on his chest. */
	public static boolean areHidden(LivingEntity one) {
		return isVision(one) && one.getAttachedOrElse(McuAttachments.STONES_HIDDEN, false);
	}

	/** Shows them, or hides them. @return false when this is not for them */
	public static boolean toggleShown(ServerPlayer player) {
		if (!isVision(player)) return false;
		boolean hidden = !areHidden(player);
		if (hidden) player.setAttached(McuAttachments.STONES_HIDDEN, true);
		else player.removeAttached(McuAttachments.STONES_HIDDEN);
		player.sendOverlayMessage(Component.translatable(hidden ? "message.mcu.vision_stones_hidden" : "message.mcu.vision_stones_shown"));
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, hidden ? 0.7f : 1.3f);
		return true;
	}

	/** The key is his: with a gauntlet on it is that of its stones. */
	public static boolean turns(Player player) {
		return isVision(player) && (InfinityGauntletItem.selected(player) == null || Infinite.uses(player));
	}

	/** Chosen on the wheel: his body, or a stone, which goes into him first if he only carries it. @return false when he can do neither */
	public static boolean pick(ServerPlayer player, int wish) {
		if (wish == StonePickPayload.HEXARCH) return Infinite.become(player);
		if (wish == StonePickPayload.BODY) {
			player.removeAttached(McuAttachments.MIND_IN_USE);
			player.sendOverlayMessage(Component.translatable("screen.mcu.vision_wheel.body"));
			return true;
		}
		if (wish < 0 || wish >= GauntletStones.STONES) return false;
		InfinityStone stone = InfinityStone.values()[wish];
		GauntletStones stones = stones(player);
		if (stones.has(wish)) keep(player, stones.select(wish));
		else if (!set(player, stone)) {
			player.sendOverlayMessage(Component.translatable("screen.mcu.stone_wheel.missing", stone.title()));
			return false;
		}
		player.setAttached(McuAttachments.MIND_IN_USE, true);
		player.sendOverlayMessage(stone.title());
		return true;
	}

	private static boolean set(ServerPlayer player, InfinityStone stone) {
		ItemStack carried = NanoGauntlet.carried(player, stone);
		if (carried.isEmpty()) return false;
		int universe = StoneOrigin.of(carried);
		carried.shrink(1);
		keep(player, stones(player).with(stone.ordinal(), universe));
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.7f);
		return true;
	}

	/** They are in that body from now on, with the stones that are in it. */
	static void enter(ServerPlayer player, int stones) {
		enter(player, GauntletStones.of(stones));
	}

	static void enter(ServerPlayer player, GauntletStones stones) {
		player.removeAttached(McuAttachments.MIND_IN_USE);
		keep(player, stones);
	}

	/** Nothing of that body is left on them. */
	static void leave(ServerPlayer player) {
		player.removeAttached(McuAttachments.MIND_IN_USE);
		player.removeAttached(McuAttachments.STONELESS);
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
			if (isInUse(player)) return pick(player, StonePickPayload.BODY);
			GauntletStones stones = stones(player);
			if (!stones.isEmpty()) return pick(player, stones.selected());
			player.sendOverlayMessage(Component.translatable("message.mcu.infinite_empty"));
			return false;
		}
	}

	/** The one in his hand goes in. Else, with a stone in use, that one comes out. Otherwise the first one he carries goes in; with none to set, one comes out. */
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
			if (setHeld(player)) return true;
			GauntletStones stones = stones(player);
			if (!isInUse(player)) {
				if (setFirst(player)) return true;
				if (stones.has(InfinityStone.MIND.ordinal())) stones = stones.select(InfinityStone.MIND.ordinal());
			}
			if (stones.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.infinite_empty"));
				return false;
			}
			InfinityStone out = InfinityStone.values()[stones.selected()];
			keep(player, stones.without(out.ordinal()));
			ItemStack stone = out.bare(stones.universe(out.ordinal()));
			if (!player.getInventory().add(stone)) player.spawnAtLocation(level, stone);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.4f, 0.7f);
			player.sendOverlayMessage(out == InfinityStone.MIND ? Component.translatable("message.mcu.vision_stone_out") : Component.translatable("message.mcu.infinite_out", out.title()));
			return true;
		}

		private static boolean setHeld(ServerPlayer player) {
			for (InfinityStone stone : InfinityStone.values()) {
				if (player.getMainHandItem().is(stone.bare()) && !stones(player).has(stone.ordinal())) return in(player, stone);
			}
			return false;
		}

		private static boolean in(ServerPlayer player, InfinityStone stone) {
			if (!VisionStone.set(player, stone)) return false;
			player.sendOverlayMessage(stone == InfinityStone.MIND ? Component.translatable("message.mcu.vision_stone_in") : stone.title());
			return true;
		}

		private static boolean setFirst(ServerPlayer player) {
			GauntletStones stones = stones(player);
			if (!stones.has(InfinityStone.MIND.ordinal()) && in(player, InfinityStone.MIND)) return true;
			for (InfinityStone stone : InfinityStone.values()) {
				if (!stones.has(stone.ordinal()) && in(player, stone)) return true;
			}
			return false;
		}
	}
}
