package com.mcumod.phases.phase1.block;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Tesseract: endless energy. Placed, it recharges arc reactors nearby; in hand, it opens short jumps in space. */
public class TesseractBlock extends Block {

	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 8, 12);
	private static final int PERIOD = 10;
	private static final double RADIUS = 6;
	private static final float ENERGY_PER_PULSE = 60f;

	public TesseractBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		level.scheduleTick(pos, this, PERIOD);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(RADIUS))) {
			if (!HeroPowers.has(player, IronManAbilities.PATH)) continue;
			ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
			if (pool.isSaturated(ResourceType.ARC_ENERGY)) continue;
			player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, ENERGY_PER_PULSE));
		}
		level.scheduleTick(pos, this, PERIOD);
	}

	/** World generation places the block without {@code onPlace}: random ticks restart the pulse. */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, PERIOD);
	}

	/** In another universe it stays in the hand: once set down, nothing could tell it from the one that belongs there. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (StoneOrigin.of(context.getItemInHand()) == Universes.of(context.getLevel())) return super.getStateForPlacement(context);
		if (context.getPlayer() instanceof ServerPlayer player) player.sendOverlayMessage(Component.translatable("message.mcu.stone_foreign"));
		return null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level instanceof ServerLevel here && by instanceof ServerPlayer player) UniqueStones.placed(here, InfinityStone.SPACE, player.getScoreboardName(), pos);
	}

	/** In a shrine nobody robbed, while the real one was found elsewhere: only its light was there. */
	private static boolean isEcho(ServerLevel level, BlockPos pos) {
		if (!UniqueStones.isFound(level, InfinityStone.SPACE) || UniqueStones.isAt(level, InfinityStone.SPACE, pos)) return false;
		// The game only knows the middle of a ruin, which may have moved a few blocks away from it.
		Structure shrine = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(McuMod.id("tesseract_shrine"));
		if (shrine == null) return false;
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			StructureStart start = level.getChunk((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z).getStartForStructure(shrine);
			if (start != null && start.isValid() && isNear(start.getBoundingBox().getCenter(), pos)) return true;
		}
		return LaidStructure.around(level, ChunkPos.containing(pos), shrine).stream().anyMatch(middle -> isNear(middle, pos));
	}

	private static boolean isNear(BlockPos middle, BlockPos pos) {
		return Math.abs(middle.getX() - pos.getX()) <= 12 && Math.abs(middle.getZ() - pos.getZ()) <= 12;
	}

	/** Mined, it comes along whole. Crouching, one breaks it for good, and only what it held is left. */
	@Override
	public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
		if (isEcho(level, pos)) {
			UniqueStones.instead(new ItemStack(this)).forEach(stack -> popResource(level, pos, stack));
			UniqueStones.tellElsewhere(player, InfinityStone.SPACE);
			return;
		}
		if (!player.isShiftKeyDown()) {
			if (Universes.of(level) == 0) super.playerDestroy(level, player, pos, state, entity, tool);
			else popResource(level, pos, StoneOrigin.mark(new ItemStack(this), Universes.of(level)));
			return;
		}
		Vec3 at = Vec3.atCenterOf(pos);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 120, 0.2, 0.2, 0.2, 0.6);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.3, 0.3, 0.3, 0.4);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2f, 0.6f);
		popResource(level, pos, InfinityStone.SPACE.bare(Universes.of(level)));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
				pos.getY() + 0.25 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7, 0, 0.02, 0);
	}
}
