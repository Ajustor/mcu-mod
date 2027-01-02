package com.mcumod.phases.phase3.morag;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase2.stone.UniqueStones;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where the Orb waits on Morag: one takes it with one's hand. If its stone has been found elsewhere in that world, only what it was kept
 * in is there. A stone lost for good comes back to it, once nobody is around to see.
 */
public class OrbStandBlock extends Block {

	public static final BooleanProperty HOLDS = BooleanProperty.create("holds");
	private static final VoxelShape FULL = Block.box(2, 0, 2, 14, 16, 14), EMPTY = Block.box(2, 0, 2, 14, 7, 14);
	private static final double SEEN = 48;

	public OrbStandBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HOLDS, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HOLDS);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HOLDS) ? FULL : EMPTY;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!state.getValue(HOLDS)) return InteractionResult.PASS;
		if (level instanceof ServerLevel here && player instanceof ServerPlayer visitor) take(state, here, pos, visitor);
		return InteractionResult.SUCCESS;
	}

	private void take(BlockState state, ServerLevel level, BlockPos pos, ServerPlayer player) {
		boolean elsewhere = !player.isCreative() && UniqueStones.isFound(level, InfinityStone.POWER);
		ItemStack orb = StoneOrigin.mark(new ItemStack(Phase2Items.POWER_ORB), Universes.of(level));
		level.setBlockAndUpdate(pos, state.setValue(HOLDS, false));
		for (ItemStack stack : elsewhere ? UniqueStones.instead(orb) : List.of(orb)) player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.7f);
		if (elsewhere) {
			UniqueStones.tellElsewhere(player, InfinityStone.POWER);
			return;
		}
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 60, 0.2, 0.2, 0.2, 0.3);
		UniqueStones.saw(level, InfinityStone.POWER, player.getScoreboardName(), pos);
		OrbTaken.EVENT.invoker().taken(level, player, pos);
	}

	/** The one of the temple is looked at every second its place is loaded: whoever comes back to the planet finds it as it should be. */
	static void register() {
		BlockPos stand = new BlockPos(DrownedTemple.ORB[0], DrownedTemple.ORB[1], DrownedTemple.ORB[2]);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % 20 != 0 || !Morag.isMorag(level) || !level.isLoaded(stand)) return;
			BlockState state = level.getBlockState(stand);
			if (state.getBlock() instanceof OrbStandBlock) comeBack(state, level, stand);
		});
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		comeBack(state, level, pos);
	}

	private static void comeBack(BlockState state, ServerLevel level, BlockPos pos) {
		if (state.getValue(HOLDS) || UniqueStones.isFound(level, InfinityStone.POWER)) return;
		if (level.players().stream().anyMatch(player -> player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) < SEEN * SEEN)) return;
		level.setBlockAndUpdate(pos, state.setValue(HOLDS, true));
	}

	/** The light of the stone leaks out of it. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(HOLDS)) return;
		double turn = random.nextDouble() * Math.PI * 2;
		level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5 + Math.cos(turn) * 0.35, pos.getY() + 0.72, pos.getZ() + 0.5 + Math.sin(turn) * 0.35, Math.cos(turn) * 0.02, 0.01, Math.sin(turn) * 0.02);
	}
}
