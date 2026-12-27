package com.mcumod.phases.invasion;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.Stories;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The machine that opens the sky. The Tesseract in it is nothing but the state of the block: there cannot be two of it, and it is
 * there for as long as the block is. While the hole is open nothing breaks it nor moves it.
 */
public class PortalDeviceBlock extends Block {

	public enum Content implements StringRepresentable {
		EMPTY,
		/** Somebody's Tesseract, theirs to take back. */
		TESSERACT,
		/** That of the story: it leaves with the last of the Chitauri, and nobody can take it. */
		LENT,
		/** A machine that came out of the sky, and goes with it. */
		FALLEN;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);
	/** The hole is open, or about to be. */
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);
	private static final int PERIOD = 40, SURE = 100;
	/** Who was asked whether they mean it, and until when. */
	private static final Map<UUID, Long> ASKED = new HashMap<>();

	public PortalDeviceBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(CONTENT, Content.EMPTY).setValue(ACTIVE, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CONTENT, ACTIVE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		return state.getValue(ACTIVE) || state.getValue(CONTENT) == Content.LENT ? 0f : super.getDestroyProgress(state, player, level, pos);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (state.getValue(ACTIVE)) level.scheduleTick(pos, this, PERIOD);
	}

	/** Left on by an invasion that is no more (a world put back from a copy, a game that crashed): it goes out. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ACTIVE)) return;
		if (Invasions.isAt(level, pos)) level.scheduleTick(pos, this, PERIOD);
		else rest(level, pos, false);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(ACTIVE) && !level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, PERIOD);
	}

	/** Off again, and what was in it is where it belongs. */
	static void rest(ServerLevel level, BlockPos pos, boolean won) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(InvasionBlocks.PORTAL_DEVICE)) return;
		Content content = state.getValue(CONTENT);
		if (content == Content.FALLEN) {
			level.removeBlock(pos, false);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.02);
			return;
		}
		level.setBlock(pos, state.setValue(ACTIVE, false).setValue(CONTENT, won && content == Content.LENT ? Content.EMPTY : content), 3);
	}

	// ------------------------------------------------------------------------------------------------ in the hands of players

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean scepter = stack.is(Phase2Items.LOKI_SCEPTER) || stack.is(Phase2Items.SCEPTER_EMPTY);
		boolean tesseract = stack.is(Phase1Blocks.TESSERACT.asItem()) && state.getValue(CONTENT) == Content.EMPTY;
		if (!tesseract && !(scepter && state.getValue(ACTIVE))) return super.useItemOn(stack, state, level, pos, player, hand, hit);
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(server)) return InteractionResult.FAIL;
		if (tesseract) {
			stack.shrink(1); // in creative too: it would come back twice
			here.setBlock(pos, state.setValue(CONTENT, Content.TESSERACT), 3);
			here.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.3f);
			server.sendOverlayMessage(Component.translatable("message.mcu.portal_ready"));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (stack.is(Phase2Items.SCEPTER_EMPTY)) {
			server.sendOverlayMessage(Component.translatable("message.mcu.portal_scepter_empty"));
			return InteractionResult.FAIL;
		}
		if (Invasions.close(here, pos, server)) return InteractionResult.SUCCESS_SERVER;
		server.sendOverlayMessage(Component.translatable("message.mcu.portal_too_strong"));
		here.playSound(null, pos, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
		return InteractionResult.FAIL;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(server)) return InteractionResult.FAIL;
		if (state.getValue(ACTIVE)) {
			server.sendOverlayMessage(Component.translatable(Invasions.canClose(here) ? "message.mcu.portal_needs_scepter" : "message.mcu.portal_too_strong"));
			return InteractionResult.SUCCESS_SERVER;
		}
		Content content = state.getValue(CONTENT);
		if (content == Content.EMPTY) {
			server.sendOverlayMessage(Component.translatable("message.mcu.portal_empty"));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (server.isShiftKeyDown() && content == Content.TESSERACT) {
			here.setBlock(pos, state.setValue(CONTENT, Content.EMPTY), 3);
			server.getInventory().placeItemBackInInventory(new ItemStack(Phase1Blocks.TESSERACT), Prediction.SERVER_ONLY);
			here.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.3f);
			return InteractionResult.SUCCESS_SERVER;
		}
		String why = content == Content.TESSERACT && !Invasions.mayCall(server) ? "message.mcu.portal_not_yet" : Invasions.refusal(here, pos);
		if (why != null) {
			server.sendOverlayMessage(Component.translatable(why));
			return InteractionResult.SUCCESS_SERVER;
		}
		// An army is not called by a slip of the hand.
		Long until = ASKED.remove(server.getUUID());
		if (until == null || until < here.getGameTime() || until > here.getGameTime() + SURE) {
			ASKED.put(server.getUUID(), here.getGameTime() + SURE);
			server.sendOverlayMessage(Component.translatable("message.mcu.portal_sure"));
			return InteractionResult.SUCCESS_SERVER;
		}
		Invasions.start(here, pos);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(CONTENT) == Content.EMPTY) return;
		for (int i = state.getValue(ACTIVE) ? 4 : 1; i > 0; i--) level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9,
				pos.getY() + 0.7 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9, 0, 0.05, 0);
	}
}
