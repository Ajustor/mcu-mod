package com.mcumod.phases.ultron.block;

import com.mcumod.phases.story.Stories;
import com.mcumod.phases.ultron.Uprisings;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The engine Ultron built under Sokovia. Whoever the story sent there wakes it up, as many times as it takes: nothing is needed for it. */
public class CoreBlock extends Block {

	/** The town is rising, or about to. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final int PERIOD = 40, SURE = 100;
	/** Who was asked whether they mean it, and until when. */
	private static final Map<UUID, Long> ASKED = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ASKED.clear());
	}

	public CoreBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	public static void light(ServerLevel level, BlockPos pos, boolean on) {
		BlockState state = level.getBlockState(pos);
		if (state.is(UltronBlocks.CORE) && state.getValue(LIT) != on) level.setBlock(pos, state.setValue(LIT, on), 3);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (state.getValue(LIT)) level.scheduleTick(pos, this, PERIOD);
	}

	/** Left on by an uprising that is no more (a world put back from a copy, a game that crashed): it goes out. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) return;
		if (Uprisings.isAt(level, pos)) level.scheduleTick(pos, this, PERIOD);
		else light(level, pos, false);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(server)) return InteractionResult.FAIL;
		server.sendOverlayMessage(Component.translatable(answer(here, pos, server)));
		return InteractionResult.SUCCESS_SERVER;
	}

	private static String answer(ServerLevel level, BlockPos pos, ServerPlayer player) {
		if (Uprisings.isActive(level)) return "message.mcu.core_already";
		if (!Uprisings.needsMore(player)) return Uprisings.hasBeaten(player) ? "message.mcu.core_over" : "message.mcu.core_asleep";
		String why = Uprisings.refusal(level);
		if (why != null) return why;
		// Nobody lifts a town by a slip of the hand.
		Long until = ASKED.remove(player.getUUID());
		if (until == null || until < level.getGameTime() || until > level.getGameTime() + SURE) {
			ASKED.put(player.getUUID(), level.getGameTime() + SURE);
			return "message.mcu.core_sure";
		}
		Uprisings.start(level, pos, player);
		return "message.mcu.core_starts";
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = state.getValue(LIT) ? 3 : 0; i > 0; i--) level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
				pos.getY() + 0.3 + random.nextDouble(), pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4, 0, 0.12, 0);
	}
}
