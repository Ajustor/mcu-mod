package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.LineCells;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.power.CableNetworks;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

/** The production line, still to be set up: the block one points at is the middle of its front, and all of it goes away from whoever sets it. */
public class ProductionLineItem extends BlockItem {

	public ProductionLineItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		Player player = context.getPlayer();
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos heart = new BlockPlaceContext(context).getClickedPos().relative(facing.getOpposite());
		Component refusal = refusal(level, player, heart, facing);
		if (refusal != null) {
			if (player instanceof ServerPlayer server) server.sendOverlayMessage(refusal.copy().withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		set(level, heart, facing, player);
		SoundType sound = StarkBlocks.LINE.defaultBlockState().getSoundType();
		level.playSound(null, heart, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
		level.gameEvent(GameEvent.BLOCK_PLACE, heart, GameEvent.Context.of(player, level.getBlockState(heart)));
		if (player instanceof ServerPlayer server) CriteriaTriggers.PLACED_BLOCK.trigger(server, heart, context.getItemInHand());
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Why it cannot go there, or null. */
	public static Component refusal(ServerLevel level, Player player, BlockPos heart, Direction facing) {
		for (int i = 0; i < LineCells.COUNT; i++) {
			BlockPos pos = ProductionLineBlock.cell(heart, i, facing);
			if (!level.isInsideBuildHeight(pos.getY())) return words("height");
			if (!CableNetworks.isThere(level, pos)) return words("far");
			if (player != null && !level.mayInteract(player, pos)) return words("guarded");
			BlockState state = level.getBlockState(pos);
			if (!state.canBeReplaced()) return words("room", state.getBlock().getName(), pos.getX() + " " + pos.getY() + " " + pos.getZ());
		}
		AABB all = AABB.encapsulatingFullBlocks(ProductionLineBlock.cell(heart, 0, facing), ProductionLineBlock.cell(heart, LineCells.COUNT - 1, facing));
		return level.getEntitiesOfClass(LivingEntity.class, all, one -> !one.isSpectator()).stream().findFirst().map(one -> words("somebody", one.getDisplayName())).orElse(null);
	}

	private static Component words(String key, Object... values) {
		return Component.translatable("message.mcu.line." + key, values);
	}

	/** Once it may. Nothing around reacts before all of it is there. */
	public static void set(ServerLevel level, BlockPos heart, Direction facing, Player owner) {
		level.setBlock(heart, ProductionLineBlock.state(LineCells.HEART, facing), ProductionLineBlockEntity.QUIETLY);
		if (!(level.getBlockEntity(heart) instanceof ProductionLineBlockEntity line)) return;
		if (owner != null) line.belongTo(owner);
		for (int i = 0; i < LineCells.COUNT; i++) if (i != LineCells.HEART) level.setBlock(ProductionLineBlock.cell(heart, i, facing), ProductionLineBlock.state(i, facing), ProductionLineBlockEntity.QUIETLY);
		for (int i = 0; i < LineCells.COUNT; i++) ProductionLineBlockEntity.tell(level, ProductionLineBlock.cell(heart, i, facing));
	}
}
