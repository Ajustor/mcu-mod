package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase3.svartalfheim.AetherRules.Answer;
import com.mcumod.phases.story.Stories;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Aether under the split stone: there once in a world, and there again if it is lost ({@link UniqueStones}). Taken, its light goes
 * out in the hall, from the altar up.
 * <p>
 * For whoever is to guard it: {@link #onApproach} says that somebody comes, {@link #guard} keeps their hands off it.
 */
public final class Aether {

	public static final BlockPos ALTAR = new BlockPos(0, AetherMonolith.ALTAR, 0);
	/** From the middle of the stone: they are on the flat ground around it. Beyond the second one they have left. */
	public static final int COMES = SvartalfPlan.PLACE - 6, LEAVES = SvartalfPlan.PLACE + 30;
	private static final int PERIOD = 10;
	/** The light of the hall only comes back when nobody is that near. */
	private static final int UNSEEN = 48;

	private static final List<BiConsumer<ServerLevel, ServerPlayer>> COMING = new ArrayList<>();
	private static BiPredicate<ServerLevel, ServerPlayer> guard = (level, player) -> false;
	private static final Set<UUID> AROUND = new HashSet<>();
	private static final List<BlockPos> LIGHTS = AetherMonolith.lights().stream().map(at -> new BlockPos(at[0], at[1], at[2])).toList();
	/** How many of the lights have changed so far, less than nothing when none is going out nor coming back; and which of the two. */
	private static int turning = -1;
	private static boolean full;
	/** Whether the hall is as it should be since the world was opened: until then nobody has seen it otherwise. */
	private static boolean settled;

	private Aether() {
	}

	/**
	 * Called on the server when somebody alive comes near the hall, before they see it: again each time they come back after they left, died
	 * or quit, whether the Aether is still there or not. Nothing is saved.
	 */
	public static void onApproach(BiConsumer<ServerLevel, ServerPlayer> then) {
		COMING.add(then);
	}

	/** Whether somebody keeps that player from taking it right now. One guard at most; without one, nobody does. */
	public static void guard(BiPredicate<ServerLevel, ServerPlayer> refuses) {
		guard = refuses;
	}

	/** Whoever is near walks up to it again. */
	static void forget() {
		AROUND.clear();
	}

	/** Whether it is there for whoever comes. */
	public static boolean waits(ServerLevel level) {
		return !UniqueStones.isFound(level, InfinityStone.REALITY);
	}

	/** Whether one sees it there: whoever guards it may have it in them. */
	private static boolean shows(ServerLevel level) {
		return waits(level) && !AetherWatch.isDrawn(level);
	}

	static boolean isLit(ServerLevel level) {
		BlockState altar = level.getBlockState(ALTAR);
		return altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL);
	}

	static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!Svartalfheim.isSvartalfheim(level)) return;
			turnOn(level);
			if (level.getGameTime() % PERIOD != 0) return;
			watch(level);
			if (turning < 0) light(level);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			AROUND.clear();
			turning = -1;
			settled = false;
		});
	}

	static double away(ServerPlayer player) {
		return Math.hypot(player.getX(), player.getZ());
	}

	private static void watch(ServerLevel level) {
		AROUND.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || !comes(player) || away(player) > LEAVES);
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (comes(player) && away(player) < COMES && AROUND.add(player.getUUID())) COMING.forEach(then -> then.accept(level, player));
		}
	}

	/** Neither those who only look nor those who build. */
	private static boolean comes(ServerPlayer player) {
		return Stories.takesPart(player) && !player.isCreative();
	}

	static void touch(ServerPlayer player, ServerLevel level, BlockPos altar) {
		ItemStack orb = orb(player);
		Answer answer = AetherRules.answer(!waits(level), guard.test(level, player), player.isCreative(), !orb.isEmpty(), player.isShiftKeyDown());
		if (answer == Answer.GONE || answer == Answer.GUARDED || answer == Answer.WARNED) {
			player.sendOverlayMessage(Component.translatable("message.mcu.aether_" + answer.name().toLowerCase(java.util.Locale.ROOT)));
			return;
		}
		if (answer == Answer.SEALED && !player.isCreative()) orb.shrink(1);
		ItemStack given = StoneOrigin.mark(new ItemStack(answer == Answer.SEALED ? Phase2Items.AETHER_VESSEL : Phase2Items.REALITY_STONE), Universes.of(level));
		// At once: nobody else may take it in the same second.
		UniqueStones.saw(level, InfinityStone.REALITY, player.getScoreboardName(), altar);
		if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, given);
		else player.getInventory().placeItemBackInInventory(given, Prediction.SERVER_ONLY);
		level.sendParticles(new DustParticleOptions(InfinityStone.REALITY.color, 1.6f), altar.getX() + 0.5, altar.getY() + 1.4, altar.getZ() + 0.5, 140, 0.5, 0.9, 0.5, 0.05);
		level.playSound(null, altar, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 2f, 0.6f);
		level.playSound(null, altar, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4f, 0.5f);
		player.sendOverlayMessage(Component.translatable(answer == Answer.SEALED ? "message.mcu.aether_sealed" : "message.mcu.aether_bare"));
		if (altar.equals(ALTAR) && Svartalfheim.isSvartalfheim(level)) turn(level);
	}

	/** Anywhere on them. */
	private static ItemStack orb(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(Phase2Items.CONTAINMENT_ORB)) return player.getInventory().getItem(i);
		return ItemStack.EMPTY;
	}

	/** It left its altar, or is back on it: its light goes out or comes back, before everybody. */
	static void turn(ServerLevel level) {
		turning = 0;
		full = shows(level);
	}

	/** One after the other, from the altar up. */
	private static void turnOn(ServerLevel level) {
		if (turning < 0) return;
		if (!level.isLoaded(ALTAR) || turning >= LIGHTS.size()) {
			turning = -1;
			return;
		}
		if (turning == 0) show(level, full);
		light(level, LIGHTS.get(turning++), full);
	}

	private static void light(ServerLevel level, BlockPos at, boolean on) {
		BlockState there = level.getBlockState(at);
		if (on ? there.isAir() : there.is(AetherBlocks.LIGHT)) level.setBlock(at, on ? AetherBlocks.LIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
	}

	private static void show(ServerLevel level, boolean full) {
		BlockState altar = level.getBlockState(ALTAR);
		if (altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL) != full) level.setBlock(ALTAR, altar.setValue(AetherAltarBlock.FULL, full), 2);
	}

	/** Found elsewhere, or lost since: the hall says so to whoever comes next, never before somebody's eyes. */
	private static void light(ServerLevel level) {
		if (!level.isLoaded(ALTAR) || LIGHTS.isEmpty()) return;
		boolean full = shows(level), unseen = !settled;
		settled = true;
		BlockState altar = level.getBlockState(ALTAR), lamp = level.getBlockState(LIGHTS.getLast());
		if (altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL) == full && lamp.is(AetherBlocks.LIGHT) == full) return;
		if (!unseen && level.players().stream().anyMatch(p -> p.distanceToSqr(ALTAR.getX(), ALTAR.getY(), ALTAR.getZ()) < UNSEEN * UNSEEN)) return;
		show(level, full);
		for (BlockPos at : LIGHTS) light(level, at, full);
	}
}
