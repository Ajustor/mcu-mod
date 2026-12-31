package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase3.svartalfheim.AetherRules.Answer;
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
	/** How many of the lights are out so far, less than nothing when none is going out. */
	private static int fading = -1;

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

	/** Whether it is there for whoever comes. */
	public static boolean waits(ServerLevel level) {
		return !UniqueStones.isFound(level.getServer(), InfinityStone.REALITY);
	}

	static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!Svartalfheim.isSvartalfheim(level)) return;
			fade(level);
			if (level.getGameTime() % PERIOD != 0) return;
			watch(level);
			if (fading < 0) light(level);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			AROUND.clear();
			fading = -1;
		});
	}

	private static double away(ServerPlayer player) {
		return Math.hypot(player.getX(), player.getZ());
	}

	private static void watch(ServerLevel level) {
		AROUND.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || away(player) > LEAVES);
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (player.isAlive() && !player.isSpectator() && away(player) < COMES && AROUND.add(player.getUUID())) COMING.forEach(then -> then.accept(level, player));
		}
	}

	static void touch(ServerPlayer player, ServerLevel level, BlockPos altar) {
		ItemStack orb = orb(player);
		Answer answer = AetherRules.answer(!waits(level), guard.test(level, player), player.isCreative(), !orb.isEmpty(), player.isShiftKeyDown());
		if (answer == Answer.GONE || answer == Answer.GUARDED || answer == Answer.WARNED) {
			player.sendOverlayMessage(Component.translatable("message.mcu.aether_" + answer.name().toLowerCase(java.util.Locale.ROOT)));
			return;
		}
		if (answer == Answer.SEALED && !player.isCreative()) orb.shrink(1);
		ItemStack given = new ItemStack(answer == Answer.SEALED ? Phase2Items.AETHER_VESSEL : Phase2Items.REALITY_STONE);
		// At once: nobody else may take it in the same second.
		UniqueStones.saw(level, InfinityStone.REALITY, player.getScoreboardName(), altar);
		if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, given);
		else player.getInventory().placeItemBackInInventory(given, Prediction.SERVER_ONLY);
		level.sendParticles(new DustParticleOptions(InfinityStone.REALITY.color, 1.6f), altar.getX() + 0.5, altar.getY() + 1.4, altar.getZ() + 0.5, 140, 0.5, 0.9, 0.5, 0.05);
		level.playSound(null, altar, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 2f, 0.6f);
		level.playSound(null, altar, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4f, 0.5f);
		player.sendOverlayMessage(Component.translatable(answer == Answer.SEALED ? "message.mcu.aether_sealed" : "message.mcu.aether_bare"));
		if (altar.equals(ALTAR) && Svartalfheim.isSvartalfheim(level)) fading = 0;
	}

	/** Anywhere on them. */
	private static ItemStack orb(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(Phase2Items.CONTAINMENT_ORB)) return player.getInventory().getItem(i);
		return ItemStack.EMPTY;
	}

	/** One after the other, from the altar up. */
	private static void fade(ServerLevel level) {
		if (fading < 0) return;
		if (fading == 0) show(level, false);
		if (level.isLoaded(ALTAR) && fading < LIGHTS.size()) {
			BlockPos at = LIGHTS.get(fading++);
			if (level.getBlockState(at).is(AetherBlocks.LIGHT)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
		} else fading = -1;
	}

	private static void show(ServerLevel level, boolean full) {
		BlockState altar = level.getBlockState(ALTAR);
		if (altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL) != full) level.setBlock(ALTAR, altar.setValue(AetherAltarBlock.FULL, full), 2);
	}

	/** Found elsewhere, or lost since: the hall says so to whoever comes next, never before somebody's eyes. */
	private static void light(ServerLevel level) {
		if (!level.isLoaded(ALTAR) || LIGHTS.isEmpty()) return;
		boolean full = waits(level);
		BlockState altar = level.getBlockState(ALTAR), lamp = level.getBlockState(LIGHTS.getLast());
		if (altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL) == full && lamp.is(AetherBlocks.LIGHT) == full) return;
		if (level.players().stream().anyMatch(p -> p.distanceToSqr(ALTAR.getX(), ALTAR.getY(), ALTAR.getZ()) < UNSEEN * UNSEEN)) return;
		show(level, full);
		for (BlockPos at : LIGHTS) {
			BlockState there = level.getBlockState(at);
			if (full ? there.isAir() : there.is(AetherBlocks.LIGHT)) level.setBlock(at, full ? AetherBlocks.LIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
		}
	}
}
