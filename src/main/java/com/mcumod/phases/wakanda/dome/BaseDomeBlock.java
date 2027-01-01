package com.mcumod.phases.wakanda.dome;

import com.mcumod.core.energy.EnergyDome;
import com.mcumod.phases.outriders.OutriderItems;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Puts a dome over the place where it stands, fed by the arc reactor one puts in it. It belongs to whoever placed it: for anybody else it is as
 * hard as the one of the hidden city.
 */
public class BaseDomeBlock extends BaseEntityBlock {

	/** Whether there is a reactor in it; whether the dome is there. */
	public static final BooleanProperty REACTOR = BooleanProperty.create("reactor"), ON = BooleanProperty.create("on");
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);
	/** As if it was that hard, for those who may take it. */
	private static final float HARD = 6;

	public BaseDomeBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(REACTOR, false).setValue(ON, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(REACTOR, ON);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BaseDomeBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, BaseDomes.ENTITY, (l, pos, s, generator) -> generator.tick());
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean moved) {
		super.neighborChanged(state, level, pos, block, orientation, moved);
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BaseDomeBlockEntity generator) generator.listen();
	}

	/** Nobody else even scratches it. */
	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof BaseDomeBlockEntity generator) || !generator.mayUse(player)) return 0;
		return player.getDestroySpeed(state) / HARD / 30;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (placer instanceof Player player && level.getBlockEntity(pos) instanceof BaseDomeBlockEntity generator) generator.belongTo(player);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean amplifies = stack.is(OutriderItems.AMPLIFIER);
		if (!(stack.getItem() instanceof ArcReactorItem || amplifies) || !(level.getBlockEntity(pos) instanceof BaseDomeBlockEntity generator)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (amplifies) generator.amplify(server, hand);
		else generator.feed(server, hand);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof BaseDomeBlockEntity generator)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		generator.open(server);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ON)) return;
		if (random.nextInt(3) == 0) level.addParticle(new DustParticleOptions(EnergyDome.BLUE_VIOLET, 0.7f), pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.85, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.12, 0);
		if (random.nextInt(60) == 0) level.playLocalSound(pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.4f, false);
	}
}
