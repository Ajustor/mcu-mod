package com.mcumod.phases.phase2.synth;

import com.mcumod.core.Leaving;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The Hexarch: Ultron, in the body that was made for Vision. He holds the stones himself, all over that body, and uses them as the
 * Infinity Gauntlet does. They are as unique as ever: whoever takes them from him ends it, and so does, for a minute, an arrow in the eye.
 */
public final class Infinite {

	/** How long an arrow in the eye keeps him from his stones; and how long the world rests before it is told again. In ticks. */
	public static final int CUT = 1200, AGAIN = 12000, SKY = 200;
	private static final float STRONGER = 1.5f, MASK = 8;
	private static final double FARTHER = 1.25;

	/** Who let go of the way back at once: that was for the stone. */
	private static final Set<ServerPlayer> TAPS = new HashSet<>();

	private Infinite() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (TAPS.isEmpty()) return;
			for (ServerPlayer player : List.copyOf(TAPS)) {
				InfinityStone stone = player.isAlive() && uses(player) ? InfinityGauntletItem.selected(player) : null;
				if (stone != null) McuCore.PIPELINE.cast(GauntletAbilities.ultimate(stone), new AbilityContext(new ServerPlayerCaster(player), ActionSlot.SLOT_8, AbilitySource.INNATE, 1));
			}
			TAPS.clear();
		});
		Leaving.listen(TAPS::remove);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TAPS.clear());
	}

	// ------------------------------------------------------------------------------------------------ known by both sides

	public static boolean is(LivingEntity one) {
		return SyntheticBody.of(one) == SyntheticBody.INFINITE;
	}

	/** Those in him, or in Vision, whether they can be used now or not. */
	public static GauntletStones stones(LivingEntity one) {
		if (is(one)) return one.getAttachedOrElse(McuAttachments.INFINITE_STONES, GauntletStones.EMPTY);
		return VisionStone.isVision(one) ? VisionStone.stones(one) : GauntletStones.EMPTY;
	}

	public static boolean isCut(LivingEntity one) {
		return one.getAttachedOrElse(McuAttachments.STONES_CUT, 0L) > one.level().getGameTime();
	}

	/** The stones his keys speak of are his own: he holds no gauntlet. */
	public static boolean uses(Player player) {
		return (is(player) || VisionStone.isInUse(player)) && !player.getMainHandItem().is(Phase2Items.INFINITY_GAUNTLET) && !player.getOffhandItem().is(Phase2Items.INFINITY_GAUNTLET);
	}

	/** Him, or Vision while he uses his stones, as something that holds them: to be read, never changed, see {@link #keep}. Nothing for everybody else, and while he is cut off. */
	public static ItemStack worn(Player player) {
		if (!is(player) && !VisionStone.isInUse(player) || isCut(player)) return ItemStack.EMPTY;
		ItemStack held = new ItemStack(Phase2Items.INFINITY_GAUNTLET);
		held.set(Phase2Items.GAUNTLET_STONES, stones(player));
		return held;
	}

	/** How much harder the stones strike in him, and how much farther they reach. */
	public static float strength(LivingEntity one) {
		return is(one) ? STRONGER : 1;
	}

	public static double reach(LivingEntity one) {
		return is(one) ? FARTHER : 1;
	}

	/** Crouching, what was his before the stones; null leaves the key to whatever else it does. */
	public static AbilityId crouched(Player player, ActionSlot slot) {
		if (!uses(player)) return null;
		if (slot == ActionSlot.UTILITY) return VisionStone.SOCKET;
		if (InfinityGauntletItem.selected(player) == null) return null;
		if (!is(player)) return slot == ActionSlot.SLOT_6 ? NeuralLink.TRANSFER : null;
		return switch (slot) {
			case PRIMARY -> SynthAbilities.ULTRON_BEAM;
			case SECONDARY -> SynthAbilities.MAGNETISM;
			case SLOT_5 -> SynthAbilities.LEGION;
			case SLOT_6 -> NeuralLink.TRANSFER;
			case ULTIMATE -> SynthPaths.learnt(player, SynthPaths.DETONATE);
			default -> null;
		};
	}

	/** How far his mask is raised, from 0 to 1. */
	public static float unmasked(LivingEntity one) {
		long since = one.getAttachedOrElse(McuAttachments.UNMASKED, 0L);
		float done = Math.clamp((one.level().getGameTime() - Math.abs(since)) / MASK, 0f, 1f);
		return since > 0 ? done : since == 0 ? 0 : 1 - done;
	}

	/** By the key of any helmet. @return whether he has one */
	public static boolean toggleMask(ServerPlayer player) {
		if (!is(player)) return false;
		long now = Math.max(1, player.level().getGameTime());
		boolean up = player.getAttachedOrElse(McuAttachments.UNMASKED, 0L) <= 0;
		player.setAttached(McuAttachments.UNMASKED, up ? now : -now);
		player.level().playSound(null, player.blockPosition(), up ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.4f, 1.9f);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ his stones

	static void tap(ServerPlayer player) {
		TAPS.add(player);
	}

	/** In the body of Vision, a mind that was in Ultron: the other one is on his wheel. Known by both sides. */
	public static boolean canBe(Player player) {
		return VisionStone.isVision(player) && player.getAttachedOrElse(McuAttachments.ULTRON_WITHIN, false);
	}

	/** Because he wants to, never by himself: the same body, with the same stones. @return false when he cannot */
	public static boolean become(ServerPlayer player) {
		if (!canBe(player)) return false;
		GauntletStones stones = VisionStone.stones(player);
		if (stones.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.infinite_empty"));
			return false;
		}
		McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		Disguise.drop(player);
		VisionStone.leave(player);
		player.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.INFINITE);
		player.setAttached(McuAttachments.INFINITE_STONES, stones);
		turned(player, 0.6f);
		player.sendSystemMessage(Component.translatable("message.mcu.infinite_born"));
		if (stones.isComplete()) awake(player);
		return true;
	}

	/** Vision again, with the same stones, and still able to come back. */
	public static boolean calm(ServerPlayer player) {
		if (!is(player)) return false;
		McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		GauntletStones stones = stones(player);
		leave(player);
		player.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.VISION);
		player.setAttached(McuAttachments.ULTRON_WITHIN, true); // also who was him before this could be chosen
		VisionStone.enter(player, stones);
		turned(player, 1.4f);
		player.sendOverlayMessage(Component.translatable("screen.mcu.vision_wheel.body"));
		return true;
	}

	private static void turned(ServerPlayer player, float pitch) {
		SynthPaths.keep(player);
		player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.2);
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, pitch);
	}

	/** An arrow goes on working: the mind was hit, not that body. */
	static void leave(ServerPlayer player) {
		player.removeAttached(McuAttachments.INFINITE_STONES);
		player.removeAttached(McuAttachments.UNMASKED);
	}

	/** Whatever changes in his chest goes by here. */
	public static void keep(ServerPlayer player, GauntletStones stones) {
		if (VisionStone.isVision(player)) VisionStone.keep(player, stones);
		if (!is(player)) return;
		boolean awakes = stones.isComplete() && !stones(player).isComplete();
		player.setAttached(McuAttachments.INFINITE_STONES, stones);
		if (stones.isEmpty()) calm(player); // without any, there is no Hexarch
		if (awakes) awake(player);
	}

	/** Takes out the one in use; with none, sets one they carry. @return whether anything changed */
	static boolean socket(ServerPlayer player, ServerLevel level) {
		if (isCut(player)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.infinite_cut"));
			return false;
		}
		GauntletStones stones = stones(player);
		if (!stones.isEmpty()) {
			InfinityStone out = InfinityStone.values()[stones.selected()];
			keep(player, stones.without(stones.selected()));
			player.getInventory().placeItemBackInInventory(out.bare(stones.universe(stones.selected())), Prediction.SERVER_ONLY);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.4f, 0.7f);
			player.sendOverlayMessage(Component.translatable("message.mcu.infinite_out", out.title()));
			return true;
		}
		for (InfinityStone stone : InfinityStone.values()) {
			ItemStack carried = NanoGauntlet.carried(player, stone);
			if (carried.isEmpty()) continue;
			int universe = StoneOrigin.of(carried);
			carried.shrink(1);
			keep(player, stones.with(stone.ordinal(), universe));
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.7f);
			player.sendOverlayMessage(stone.title());
			return true;
		}
		player.sendOverlayMessage(Component.translatable("message.mcu.infinite_empty"));
		return false;
	}

	/** The six at last: every world hears of it, and sees it in its sky. */
	private static void awake(ServerPlayer player) {
		ServerLevel here = player.level();
		ServerLevel first = here.getServer().overworld();
		here.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 1, player.getZ(), 1, 0, 0, 0, 0);
		here.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 120, 0.6, 1, 0.6, 0.35);
		long now = first.getGameTime();
		Long last = first.getAttached(McuAttachments.INFINITE_SKY);
		if (last != null && now >= last && now - last < AGAIN) return; // one stone in and out is no news
		for (ServerLevel level : here.getServer().getAllLevels()) level.setAttached(McuAttachments.INFINITE_SKY, now);
		Alert alert = new Alert(Component.translatable("alert.mcu.infinite"), Component.translatable("alert.mcu.infinite.text", player.getDisplayName()), 0x8A4DFF, SoundEvents.WITHER_SPAWN, 140);
		for (ServerPlayer one : here.getServer().getPlayerList().getPlayers()) Alerts.send(one, alert);
	}

	/** An arrow with a mind of its own, in the eye: his stones no longer hear him. @return whether he was one */
	public static boolean cut(ServerPlayer player) {
		if (!is(player)) return false;
		ServerLevel level = player.level();
		player.setAttached(McuAttachments.STONES_CUT, level.getGameTime() + CUT);
		player.sendSystemMessage(Component.translatable("message.mcu.infinite_cut"));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY(), player.getZ(), 60, 0.3, 0.3, 0.3, 0.4);
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2f, 0.5f);
		return true;
	}
}
