package com.mcumod.phases.phase2.synth;

import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase2.world.Reflections;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The regeneration cradle, two blocks long. A vibranium body and the Mind Stone in it, then lightning: Vision wakes up. Whoever goes
 * in themselves, by a neural link, needs no lightning: their mind is what wakes him, and needs no stone either. An arc reactor makes the
 * body stand up without anybody in it; that of Ultron knows no other way.
 */
public class CradleBlock extends HorizontalDirectionalBlock {

	public static final int EMPTY = 0, BODY = 1, STONE = 2, ULTRON = 3;
	public static final IntegerProperty CONTENT = IntegerProperty.create("content", EMPTY, ULTRON);
	public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);
	/** How near lightning must fall: a rod on the roof of the workshop will do. */
	private static final int REACH = 6;

	public CradleBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT).setValue(CONTENT, EMPTY));
	}

	public static void register() {
		CradleMenu.bootstrap();
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!(entity instanceof LightningBolt bolt)) return;
			// Not from inside the loading of an entity: the body is another one.
			level.getServer().execute(() -> strike(level, bolt.blockPosition()));
		});
	}

	private static void strike(ServerLevel level, BlockPos at) {
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-REACH, -REACH, -REACH), at.offset(REACH, REACH, REACH))) {
			if (!level.isLoaded(pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof CradleBlock cradle && state.getValue(PART) == BedPart.FOOT && state.getValue(CONTENT) == STONE && !Reflections.isReflection(level, pos)) {
				cradle.wake(level, pos.immutable(), state, SyntheticBody.VISION, level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 48, false));
				return;
			}
		}
	}

	private void wake(ServerLevel level, BlockPos foot, BlockState state, int kind, Player maker) {
		fill(level, foot, state, EMPTY);
		Vec3 at = above(foot, state);
		// Without the stone, a body and nobody in it.
		boolean bare = kind == SyntheticBody.VISION && state.getValue(CONTENT) == BODY;
		Synthezoid.create(level, kind, at, state.getValue(FACING).getOpposite().toYRot(), maker).stoneless(bare).look(bare ? SynthBodies.IVORY : SynthBodies.CLASSIC);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 120, 0.8, 0.8, 0.8, 0.5);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.5, 0.2, 0.5, 0);
		level.playSound(null, foot, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 0.8f);
		if (maker instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable(bare ? "message.mcu.spare_stands" : kind == SyntheticBody.VISION ? "message.mcu.vision_wakes" : "message.mcu.ultron_stands"));
		}
	}

	private static Vec3 above(BlockPos foot, BlockState state) {
		return Vec3.atBottomCenterOf(foot).add(Vec3.atLowerCornerOf(state.getValue(FACING).getUnitVec3i()).scale(0.5)).add(0, 0.85, 0);
	}

	/** Their mind goes straight into the one who lies there. If it cannot, he lies there still. */
	static boolean inhabit(ServerLevel level, BlockPos foot, ServerPlayer player) {
		BlockState state = level.getBlockState(foot);
		if (!level.mayInteract(player, foot) || !level.mayInteract(player, foot.relative(towardsOther(state)))) {
			player.sendOverlayMessage(Component.translatable("message.mcu.cradle_guarded"));
			return false;
		}
		boolean bare = state.getValue(CONTENT) == BODY;
		Synthezoid synth = Synthezoid.create(level, SyntheticBody.VISION, above(foot, state), state.getValue(FACING).getOpposite().toYRot(), player).stoneless(bare).look(bare ? SynthBodies.IVORY : SynthBodies.CLASSIC);
		boolean in = SynthMind.enter(player, synth);
		if (in) fill(level, foot, state, EMPTY);
		else synth.discard();
		return in;
	}

	/** The foot of the cradle there, if Vision lies in it and only waits for a mind; or null. */
	static BlockPos ready(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof CradleBlock) || state.getValue(CONTENT) != STONE && state.getValue(CONTENT) != BODY || Reflections.isReflection(level, pos)) return null;
		return state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(towardsOther(state));
	}

	/** Both halves show the same thing. */
	private static void fill(Level level, BlockPos pos, BlockState state, int content) {
		level.setBlock(pos, state.setValue(CONTENT, content), 3);
		BlockPos other = pos.relative(towardsOther(state));
		BlockState half = level.getBlockState(other);
		if (half.is(state.getBlock())) level.setBlock(other, half.setValue(CONTENT, content), 3);
	}

	private static Direction towardsOther(BlockState state) {
		return state.getValue(PART) == BedPart.FOOT ? state.getValue(FACING) : state.getValue(FACING).getOpposite();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		int content = state.getValue(CONTENT);
		if ((content == STONE || content == BODY) && stack.is(Phase2Items.NEURAL_LINK)) {
			if (level instanceof ServerLevel server) NeuralLink.enter((ServerPlayer) player, stack, server, state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(towardsOther(state)));
			return InteractionResult.SUCCESS;
		}
		boolean reactor = (content == ULTRON || content == BODY) && Phase1Items.reactors().contains(stack.getItem());
		int next = content == EMPTY && stack.is(Phase2Items.VIBRANIUM_BODY) ? BODY : content == EMPTY && stack.is(Phase2Items.ULTRON_BODY) ? ULTRON
				: content == BODY && stack.is(Phase2Items.MIND_STONE) ? STONE : -1;
		if (next < 0 && !reactor) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (next == STONE && StoneOrigin.of(stack) != Universes.of(level)) {
			((ServerPlayer) player).sendOverlayMessage(Component.translatable("message.mcu.stone_foreign"));
			return InteractionResult.FAIL;
		}
		stack.consume(1, player);
		if (reactor) {
			BlockPos foot = state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(towardsOther(state));
			wake(server, foot, level.getBlockState(foot), content == ULTRON ? SyntheticBody.ULTRON : SyntheticBody.VISION, player);
			return InteractionResult.SUCCESS_SERVER;
		}
		fill(level, pos, state, next);
		level.playSound(null, pos, next == STONE ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1f, 0.8f);
		tell((ServerPlayer) player, next);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		int content = state.getValue(CONTENT);
		if (player.isShiftKeyDown() && content != EMPTY) {
			// The last thing put in comes out first.
			popResource(level, pos.above(), content == STONE ? InfinityStone.MIND.bare(Universes.of(level)) : new ItemStack(content == ULTRON ? Phase2Items.ULTRON_BODY : Phase2Items.VIBRANIUM_BODY));
			fill(level, pos, state, content == STONE ? BODY : EMPTY);
		} else {
			BlockPos foot = state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(towardsOther(state));
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CradleMenu(id, inventory, new Bed(level, foot)), getName()));
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** What lies in it, for its screen; the block alone knows. */
	private record Bed(Level level, BlockPos foot) implements Container {
		private int content() {
			return level.getBlockState(foot).getValueOrElse(CONTENT, EMPTY);
		}

		@Override
		public int getContainerSize() {
			return CradleMenu.PLACES;
		}

		@Override
		public boolean isEmpty() {
			return content() == EMPTY;
		}

		@Override
		public ItemStack getItem(int place) {
			int content = content();
			if (place == CradleMenu.STONE) return content == STONE ? InfinityStone.MIND.bare(Universes.of(level)) : ItemStack.EMPTY;
			return content == EMPTY ? ItemStack.EMPTY : new ItemStack(content == ULTRON ? Phase2Items.ULTRON_BODY : Phase2Items.VIBRANIUM_BODY);
		}

		@Override
		public ItemStack removeItem(int place, int count) {
			return count > 0 ? removeItemNoUpdate(place) : ItemStack.EMPTY;
		}

		@Override
		public ItemStack removeItemNoUpdate(int place) {
			ItemStack out = getItem(place);
			if (!out.isEmpty()) setItem(place, ItemStack.EMPTY);
			return out;
		}

		@Override
		public void setItem(int place, ItemStack stack) {
			BlockState state = level.getBlockState(foot);
			if (!(state.getBlock() instanceof CradleBlock)) return;
			int next = place == CradleMenu.STONE ? stack.isEmpty() ? BODY : STONE : stack.isEmpty() ? EMPTY : stack.is(Phase2Items.ULTRON_BODY) ? ULTRON : BODY;
			if (next == content()) return;
			fill(level, foot, state, next);
			level.playSound(null, foot, next == STONE ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1f, 0.8f);
		}

		@Override
		public void setChanged() {
		}

		@Override
		public boolean stillValid(Player player) {
			return level.getBlockState(foot).getBlock() instanceof CradleBlock && player.distanceToSqr(Vec3.atCenterOf(foot)) <= 64;
		}

		@Override
		public void clearContent() {
			setItem(CradleMenu.BODY, ItemStack.EMPTY);
		}
	}

	/** What is missing. */
	private static void tell(ServerPlayer player, int content) {
		player.sendOverlayMessage(Component.translatable("message.mcu.cradle_" + content));
	}

	// ------------------------------------------------------------------------------------------------ two halves

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART, CONTENT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection();
		BlockPos other = context.getClickedPos().relative(facing);
		return context.getLevel().getBlockState(other).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(other)
				? defaultBlockState().setValue(FACING, facing) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (!level.isClientSide()) level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD), 3);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos from, BlockState neighbour, RandomSource random) {
		if (side == towardsOther(state) && !(neighbour.is(this) && neighbour.getValue(PART) != state.getValue(PART))) return Blocks.AIR.defaultBlockState();
		return super.updateShape(state, level, ticks, pos, side, from, neighbour, random);
	}

	/** In creative mode nothing drops, whichever half is broken. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.isCreative() && state.getValue(PART) == BedPart.HEAD) {
			BlockPos foot = pos.relative(towardsOther(state));
			if (level.getBlockState(foot).is(this)) level.setBlock(foot, Blocks.AIR.defaultBlockState(), 35);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** What lay in it is never lost. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(state, level, pos, moved);
		if (state.getValue(PART) != BedPart.FOOT || level.getBlockState(pos).is(this)) return;
		int content = state.getValue(CONTENT);
		Item body = content == ULTRON ? Phase2Items.ULTRON_BODY : Phase2Items.VIBRANIUM_BODY;
		if (content != EMPTY) popResource(level, pos, new ItemStack(body));
		if (content == STONE) popResource(level, pos, InfinityStone.MIND.bare(Universes.of(level)));
	}
}
