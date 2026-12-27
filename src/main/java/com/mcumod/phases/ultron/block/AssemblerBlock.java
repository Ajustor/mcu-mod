package com.mcumod.phases.ultron.block;

import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Puts one more drone on its feet every now and then, for as long as nobody stops it. The terminal of the factory winds it up again for a new visitor. */
public class AssemblerBlock extends Block {

	public static final BooleanProperty RUNNING = BooleanProperty.create("running");
	/** What the missions call it. */
	public static final String STOPPED = "mcu:drone_assembler";
	/** In seconds: from one to the next, and how long it is heard before. */
	private static final int EVERY = 14, HEARD = 3;
	private static final int CROWD = 5;

	public AssemblerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(RUNNING, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RUNNING);
	}

	public static void run(ServerLevel level, BlockPos pos, boolean on) {
		BlockState state = level.getBlockState(pos);
		if (state.is(UltronBlocks.ASSEMBLER) && state.getValue(RUNNING) != on) level.setBlock(pos, state.setValue(RUNNING, on), 3);
	}

	/** Once a second, while somebody is in the hall. @param base the terminal, which counts whoever comes out as one of its own */
	public static void work(ServerLevel level, BlockPos pos, BlockPos base) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(UltronBlocks.ASSEMBLER) || !state.getValue(RUNNING)) return;
		long second = level.getGameTime() / 20 % EVERY;
		if (second < EVERY - HEARD && second != 0 || level.getEntitiesOfClass(UltronDrone.class, new AABB(pos).inflate(26, 8, 26), LivingEntity::isAlive).size() >= CROWD) return;
		Vec3 out = Vec3.atBottomCenterOf(pos.south(2));
		if (second != 0) {
			level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.6f + 0.1f * (second - EVERY + HEARD));
			level.sendParticles(ParticleTypes.LARGE_SMOKE, out.x, out.y + 0.6, out.z, 12, 0.4, 0.5, 0.4, 0.02);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, out.x, out.y + 1, out.z, 14, 0.4, 0.6, 0.4, 0.1);
			return;
		}
		Vec3 at = Garrison.spot(level, out, 0, 2.5, 20);
		UltronDrone one = (level.getRandom().nextBoolean() ? UltronEntities.ULTRON_STRIKER : UltronEntities.ULTRON_SENTINEL).create(level, EntitySpawnReason.STRUCTURE);
		if (at == null || one == null) return;
		one.snapTo(at.x, at.y, at.z, 0, 0);
		one.station(base, pos.south(8), 10);
		level.addFreshEntity(one);
		level.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 1f, 0.8f);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(server)) return InteractionResult.FAIL;
		boolean running = state.getValue(RUNNING);
		// Counted even when a friend was faster.
		server.sendOverlayMessage(Component.translatable(running ? "message.mcu.assembler_off" : "message.mcu.assembler_silent"));
		if (running) {
			run(here, pos, false);
			if (here.getBlockEntity(pos.subtract(Post.ASSEMBLER).offset(Post.DRONE_FACTORY.at)) instanceof TransmitterBlockEntity terminal) terminal.stop();
			here.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4f, 0.7f);
			here.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 30, 0.6, 0.5, 0.6, 0.02);
		}
		Stories.used(server, STOPPED);
		return InteractionResult.SUCCESS_SERVER;
	}
}
