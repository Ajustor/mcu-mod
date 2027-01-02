package com.mcumod.phases.phase2.world;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.OwnBlocks;
import com.mcumod.phases.invasion.PortalDeviceBlock;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.stark.ReactorBay;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.ultron.block.AssemblerBlock;
import com.mcumod.phases.ultron.block.CoreBlock;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperGolemStatueBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What tells a block reflected from the real world from one that belongs to the Mirror Dimension. A reflection gives
 * nothing: neither itself, nor its content, nor experience, or the mirror would double everything one owns; nor does it
 * call or make anybody ({@link MirrorLife}). What is brought, placed or grown there is as real as anywhere else.
 */
public final class Reflections {

	/** Reflections that went away during this tick: the game often draws the loot after removing the block. */
	private static final Set<BlockPos> JUST_GONE = new HashSet<>();
	private static long tick;

	private Reflections() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> JUST_GONE.clear());
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (MirrorDimension.isMirror(context.getLevel()) && ofReflection(context)) drops.clear();
		});
		ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) -> !MirrorDimension.isMirror(level)
				|| (entity instanceof ExperienceOrb ? fromDisk || !gives(level, entity.blockPosition()) : MirrorLife.allows(entity, level, reason, fromDisk)));
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!(player instanceof ServerPlayer serverPlayer) || !MirrorDimension.isMirror(level) || !player.getItemInHand(hand).is(Items.BUCKET)) {
				return InteractionResult.PASS;
			}
			if (!(player.pick(player.blockInteractionRange(), 1f, true) instanceof BlockHitResult hit) || !isReflection(level, hit.getBlockPos())
					|| level.getBlockState(hit.getBlockPos()).isAir()) return InteractionResult.PASS;
			serverPlayer.containerMenu.sendAllDataToRemote(); // their game already filled the bucket
			return refuse(serverPlayer);
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> unique(player, level, hit.getBlockPos()));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> level.getBlockState(pos).is(Blocks.DRAGON_EGG)
				? unique(player, level, pos) : InteractionResult.PASS);
	}

	/** Whether what a machine held is only a reflection too: asked while it goes away, before or after its block. */
	public static boolean holdsNothing(Level level, BlockPos pos) {
		return tick == level.getGameTime() && MirrorDimension.isMirror(level) && JUST_GONE.contains(pos) || isReflection(level, pos);
	}

	/** Things one takes, or that move, without breaking them; and machines that call or make somebody, or begin something. */
	private static InteractionResult unique(Player player, Level level, BlockPos pos) {
		if (!(player instanceof ServerPlayer serverPlayer) || !MirrorDimension.isMirror(level)) return InteractionResult.PASS;
		BlockState state = level.getBlockState(pos);
		if (!state.is(Phase1Blocks.MJOLNIR_ROCK) && !state.is(Blocks.DRAGON_EGG) && !calls(state.getBlock()) && !state.hasProperty(ReactorBay.REACTOR) || !isReflection(level, pos)) return InteractionResult.PASS;
		return refuse(serverPlayer);
	}

	private static boolean calls(Block block) {
		return block instanceof TransmitterBlock || block instanceof AssemblerBlock || block instanceof CoreBlock || block instanceof PortalDeviceBlock || block instanceof CradleBlock;
	}

	private static InteractionResult refuse(ServerPlayer player) {
		player.sendOverlayMessage(Component.translatable("message.mcu.only_a_reflection"));
		return InteractionResult.FAIL;
	}

	private static boolean ofReflection(LootContext context) {
		if (!context.hasParameter(LootContextParams.BLOCK_STATE) || !context.hasParameter(LootContextParams.ORIGIN)) return false;
		Vec3 at = context.getOptional(LootContextParams.ORIGIN);
		return gives(context.getLevel(), BlockPos.containing(at));
	}

	/** True if what comes out of this place right now comes out of a reflection. */
	private static boolean gives(ServerLevel level, BlockPos pos) {
		return tick == level.getGameTime() && JUST_GONE.contains(pos) || isReflection(level, pos) && !level.getBlockState(pos).isAir();
	}

	/**
	 * True if whoever comes out of an egg, a stone or a statue right there comes out of a reflection. The game sometimes makes them before
	 * removing the block; tadpoles start one block lower.
	 */
	static boolean hatches(ServerLevel level, BlockPos pos) {
		if (tick == level.getGameTime() && (JUST_GONE.contains(pos) || JUST_GONE.contains(pos.above()))) return true;
		Block block = level.getBlockState(pos).getBlock();
		return (block instanceof InfestedBlock || block instanceof CopperGolemStatueBlock) && isReflection(level, pos);
	}

	/** Still what was reflected there. Only for the server: players' games do not know. */
	public static boolean isReflection(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel) || !MirrorDimension.isMirror(level) || level.isOutsideBuildHeight(pos)) return false;
		OwnBlocks own = level.getChunkAt(pos).getAttached(McuAttachments.OWN_BLOCKS);
		return own == null || !own.contains(pos);
	}

	/**
	 * A block has changed. A reflection that merely changes state or kind (a door that opens, copper that is scraped)
	 * remains one; once it is gone, whatever comes in its place is real.
	 */
	public static void changed(LevelChunk chunk, BlockPos pos, BlockState before, BlockState after) {
		if (!(chunk.getLevel() instanceof ServerLevel level) || !MirrorDimension.isMirror(level)) return;
		if (!before.canBeReplaced() && !after.canBeReplaced()) return;
		OwnBlocks own = chunk.getAttachedOrCreate(McuAttachments.OWN_BLOCKS, OwnBlocks::new);
		if (!own.add(pos)) return;
		chunk.markUnsaved();
		if (tick != level.getGameTime()) {
			tick = level.getGameTime();
			JUST_GONE.clear();
		}
		if (!before.isAir()) JUST_GONE.add(pos.immutable());
	}
}
