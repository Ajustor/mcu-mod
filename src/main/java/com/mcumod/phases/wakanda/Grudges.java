package com.mcumod.phases.wakanda;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Whom the guards hold a grudge against: whoever attacks, or is seen stealing. It passes, or ends with the life of the thief. */
public final class Grudges {

	/** Three minutes. */
	public static final int LASTS = 3600;
	private static final double SEEN = 18;

	/** On a player: until when. Saved; not kept through death. */
	private static final AttachmentType<Long> UNTIL = AttachmentRegistry.create(McuMod.id("wakanda_grudge"), b -> b.persistent(Codec.LONG));

	private Grudges() {
	}

	static void register() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (player instanceof ServerPlayer thief && isTheirs(state)) theft(thief, pos);
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer thief && level.getBlockState(hit.getBlockPos()).is(Blocks.CHEST)) theft(thief, hit.getBlockPos());
			return InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Long until = player.getAttached(UNTIL);
				if (until == null || player.level().getGameTime() < until) continue;
				player.removeAttached(UNTIL);
				player.sendOverlayMessage(Component.translatable("message.mcu.grudge_over"));
			}
		});
	}

	/** What they do not give away. */
	private static boolean isTheirs(BlockState state) {
		return state.is(Phase1Blocks.VIBRANIUM_ORE) || state.is(Phase3Blocks.HEART_SHAPED_HERB) || state.is(Blocks.CHEST);
	}

	private static void theft(ServerPlayer thief, BlockPos pos) {
		if (thief.isCreative() || thief.isSpectator() || !WakandaCities.isWithin(thief.level(), pos) || !WakandaCities.isTheirs(thief.level(), pos)) return;
		// What nobody sees is not known.
		boolean seen = thief.level().getEntitiesOfClass(Wakandan.class, thief.getBoundingBox().inflate(SEEN), w -> w.isAlive() && w.hasLineOfSight(thief)).stream().findAny().isPresent();
		if (seen) blame(thief, "theft");
	}

	public static boolean against(Player player) {
		return player.getAttached(UNTIL) instanceof Long until && player.level().getGameTime() < until && Stories.takesPart(player);
	}

	/** @param why {@code message.mcu.grudge_<why>} is what they are told */
	public static void blame(ServerPlayer player, String why) {
		if (player.isCreative() || player.isSpectator()) return;
		boolean known = against(player);
		player.setAttached(UNTIL, player.level().getGameTime() + LASTS);
		if (known) return;
		player.sendOverlayMessage(Component.translatable("message.mcu.grudge_" + why));
		ServerLevel level = player.level();
		Vec3 at = player.position();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.RAID_HORN.value(), SoundSource.NEUTRAL, 24, 1.3f);
	}

	/** Forgiven at once: for the scenes, and for those who won their respect. */
	public static void forgive(ServerPlayer player) {
		player.removeAttached(UNTIL);
	}
}
