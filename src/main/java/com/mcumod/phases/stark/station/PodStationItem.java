package com.mcumod.phases.stark.station;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The pod station, still to be put down: in front of whoever does, with the block they aim at in its front row. */
public class PodStationItem extends BlockItem {

	public PodStationItem(Block block, Item.Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		BlockPos at = context.getClickedPos();
		if (!level.getBlockState(at).canBeReplaced()) at = at.relative(context.getClickedFace());
		Player player = context.getPlayer();
		Direction ahead = context.getHorizontalDirection(), right = ahead.getClockWise();
		double aside = context.getClickLocation().subtract(Vec3.atCenterOf(at)).dot(right.getUnitVec3());
		BlockPos corner = PodCells.cornerFrom(at, ahead.getOpposite(), aside >= 0);
		Component refusal = refusal(level, player, corner);
		if (refusal != null) {
			if (player instanceof ServerPlayer server) server.sendOverlayMessage(refusal.copy().withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		PodStationBlockEntity station = set(level, corner, ahead.getOpposite());
		if (station == null) return InteractionResult.FAIL;
		SoundType sound = station.getBlockState().getSoundType();
		level.playSound(null, at, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
		level.gameEvent(GameEvent.BLOCK_PLACE, at, GameEvent.Context.of(player, station.getBlockState()));
		if (player instanceof ServerPlayer server) {
			station.belongTo(server);
			CriteriaTriggers.PLACED_BLOCK.trigger(server, at, context.getItemInHand());
		}
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Why it cannot go there, or null. */
	public static Component refusal(ServerLevel level, Player player, BlockPos corner) {
		for (BlockPos pos : PodCells.all(corner)) {
			if (!level.isInsideBuildHeight(pos.getY())) return words("high");
			if (player != null && !level.mayInteract(player, pos)) return words("guarded");
			BlockState state = level.getBlockState(pos);
			if (!state.canBeReplaced()) return words("room", state.getBlock().getName(), pos.getX() + " " + pos.getY() + " " + pos.getZ());
		}
		AABB room = new AABB(corner).expandTowards(PodCells.WIDE - 1, PodCells.TALL - 1, PodCells.WIDE - 1);
		return level.getEntities((net.minecraft.world.entity.Entity) null, room, one -> one.blocksBuilding && !one.isRemoved()).isEmpty() ? null : words("somebody");
	}

	private static Component words(String key, Object... with) {
		return Component.translatable("message.mcu.pod_station." + key, with);
	}

	/** Once it may. @return null if the world would not have it */
	public static PodStationBlockEntity set(ServerLevel level, BlockPos corner, Direction front) {
		for (BlockPos pos : PodCells.all(corner)) level.setBlock(pos, PodStationBlock.at(pos.subtract(corner), front), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		for (BlockPos pos : PodCells.all(corner)) level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
		return PodStationBlock.of(level, corner);
	}
}
