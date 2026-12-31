package com.mcumod.phases.stark.platform;

import com.mcumod.phases.stark.power.CableNetworks;
import java.util.stream.Stream;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A machine still to be set into a floor: used on the middle block of it, it takes the place of those of its {@link FloorPlan} and keeps them. */
public class FloorItem extends BlockItem {

	/** What one stands on has all of this: neither a hole, nor water, nor the lower half of a step; but a path, a field and mud do. */
	private static final VoxelShape FLOOR = Block.box(0, 13, 0, 16, 14, 16);

	private final FloorPlan plan;

	private FloorItem(FloorPlan plan, Block block, Properties properties) {
		super(block, properties);
		this.plan = plan;
	}

	public static FloorItem platform(Block block, Properties properties) {
		return new FloorItem(FloorPlan.PLATFORM, block, properties);
	}

	public static FloorItem ring(Block block, Properties properties) {
		return new FloorItem(FloorPlan.RING, block, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		BlockPos middle = context.getClickedPos();
		if (level.getBlockState(middle).canBeReplaced()) middle = middle.below(); // grass or snow on the floor
		Player player = context.getPlayer();
		Direction facing = context.getHorizontalDirection().getOpposite();
		Component refusal = refusal(plan, level, player, middle, facing);
		if (refusal != null) {
			if (player instanceof ServerPlayer server) server.sendOverlayMessage(refusal.copy().withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		set(plan, level, middle, facing);
		SoundType sound = plan.block().defaultBlockState().getSoundType();
		level.playSound(null, middle, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
		level.gameEvent(GameEvent.BLOCK_PLACE, middle, GameEvent.Context.of(player, level.getBlockState(middle)));
		if (player instanceof ServerPlayer server) CriteriaTriggers.PLACED_BLOCK.trigger(server, middle, context.getItemInHand());
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Why it cannot go there, or null. */
	public static Component refusal(FloorPlan plan, ServerLevel level, Player player, BlockPos middle, Direction facing) {
		for (int i = 0; i < plan.count(); i++) {
			BlockPos pos = plan.cell(middle, facing, i);
			if (!CableNetworks.isThere(level, pos)) return Component.translatable("message.mcu.platform.far");
			if (player != null && !level.mayInteract(player, pos)) return Component.translatable("message.mcu.platform.guarded");
			BlockState state = level.getBlockState(pos);
			if (Stream.of(FloorPlan.values()).anyMatch(one -> state.is(one.block()))) return Component.translatable("message.mcu.platform.taken");
			if (state.hasBlockEntity()) return Component.translatable("message.mcu.platform.holds", state.getBlock().getName(), where(pos));
			if (state.getDestroySpeed(level, pos) < 0) return Component.translatable("message.mcu.platform.unbreakable", state.getBlock().getName(), where(pos));
			if (state.canBeReplaced() || Shapes.joinIsNotEmpty(FLOOR, state.getCollisionShape(level, pos), BooleanOp.ONLY_FIRST)) return Component.translatable("message.mcu.platform." + plan.missing, where(pos));
		}
		return null;
	}

	private static String where(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	/** Once it may. Nothing around reacts before all of it is there, or a block could fall apart that is about to be kept. */
	public static void set(FloorPlan plan, ServerLevel level, BlockPos middle, Direction facing) {
		BlockState[] floor = new BlockState[plan.count()];
		for (int i = 0; i < floor.length; i++) floor[i] = level.getBlockState(plan.cell(middle, facing, i));
		level.setBlock(middle, plan.block(facing, plan.heart()), DresserBlockEntity.QUIETLY);
		if (!(level.getBlockEntity(middle) instanceof DresserBlockEntity machine)) return;
		machine.keep(floor);
		for (int i = 0; i < floor.length; i++) if (i != plan.heart()) level.setBlock(plan.cell(middle, facing, i), machine.block(i), DresserBlockEntity.QUIETLY);
		for (int i = 0; i < floor.length; i++) DresserBlockEntity.tell(level, plan.cell(middle, facing, i));
	}
}
