package com.mcumod.phases.wakanda.block;

import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.wakanda.Grudges;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What feeds a dome. Cut off, the dome melts and the guards know who did it; it starts again by itself. */
public class DomeGeneratorBlock extends Block {

	public static final BooleanProperty ON = BooleanProperty.create("on");
	/** Until it starts again: three minutes. */
	public static final int RESTARTS = 3600;
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

	public DomeGeneratorBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(ON, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ON);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel here) || !(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (state.getValue(ON)) {
			if (!player.isSecondaryUseActive()) {
				EnergyDome dome = EnergyDomes.of(level, pos);
				visitor.sendOverlayMessage(dome == null ? Component.translatable("message.mcu.generator_alone")
						: Component.translatable("message.mcu.generator", Math.round(100 * dome.reserve().left(dome.rules(), level.getGameTime()))));
				return InteractionResult.SUCCESS;
			}
			turn(here, pos, false);
			visitor.sendOverlayMessage(Component.translatable("message.mcu.generator_off"));
			Grudges.blame(visitor, "generator");
		} else {
			turn(here, pos, true);
			visitor.sendOverlayMessage(Component.translatable("message.mcu.generator_on"));
		}
		return InteractionResult.SUCCESS;
	}

	public static void turn(ServerLevel level, BlockPos pos, boolean on) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(WakandaBlocks.GENERATOR) || state.getValue(ON) == on) return;
		level.setBlock(pos, state.setValue(ON, on), 3);
		EnergyDomes.power(level, pos, on);
		level.playSound(null, pos, on ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1, 0.8f);
		if (!on) level.scheduleTick(pos, state.getBlock(), RESTARTS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ON) && !level.getBlockTicks().hasScheduledTick(pos, this)) turn(level, pos, true);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(state, level, pos, moved);
		EnergyDomes.power(level, pos, false);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (level instanceof ServerLevel here && !old.is(this)) EnergyDomes.power(here, pos, state.getValue(ON));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ON)) return;
		if (random.nextInt(3) == 0) level.addParticle(new DustParticleOptions(EnergyDome.BLUE_VIOLET, 0.8f), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.1, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.12, 0);
		if (random.nextInt(40) == 0) level.playLocalSound(pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.2f, false);
	}
}
