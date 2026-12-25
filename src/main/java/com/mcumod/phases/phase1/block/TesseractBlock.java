package com.mcumod.phases.phase1.block;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import com.mcumod.phases.phase2.item.Phase2Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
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

	/** Mined, it comes along whole. Crouching, one breaks it for good, and only what it held is left. */
	@Override
	public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
		if (!player.isShiftKeyDown()) {
			super.playerDestroy(level, player, pos, state, entity, tool);
			return;
		}
		Vec3 at = Vec3.atCenterOf(pos);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 120, 0.2, 0.2, 0.2, 0.6);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.3, 0.3, 0.3, 0.4);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2f, 0.6f);
		popResource(level, pos, new ItemStack(Phase2Items.SPACE_STONE));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
				pos.getY() + 0.25 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7, 0, 0.02, 0);
	}
}
