package com.mcumod.phases.phase3.space;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Two bottles side by side, filled in half a minute each. */
public class OxygenCompressorBlockEntity extends BlockEntity {

	public static final int PLACES = 2;
	/** Added to each bottle every tick. */
	private static final int RATE = Oxygen.FULL / 600;
	private static final int MOST_ICE = Oxygen.FULL * 8;

	private final List<Integer> bottles = new ArrayList<>();
	/** Oxygen still to be drawn from the ice put in. */
	private int ice;

	public OxygenCompressorBlockEntity(BlockPos pos, BlockState state) {
		super(SpaceBlocks.COMPRESSOR_ENTITY, pos, state);
	}

	void put(ServerPlayer player, ItemStack stack) {
		if (bottles.size() >= PLACES) {
			player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_full"));
			return;
		}
		bottles.add(stack.getOrDefault(Oxygen.LEFT, 0));
		stack.consume(1, player);
		sound(player, 1.4f);
		changed();
		if (dry()) player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_needs_ice"));
	}

	void feed(ServerPlayer player, ItemStack stack) {
		int more = OxygenCompressorBlock.ice(stack);
		if (ice + more > MOST_ICE) {
			player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_ice", ice * 100 / Oxygen.FULL));
			return;
		}
		ice += more;
		stack.consume(1, player);
		level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.5f, 1.2f);
		player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_ice", ice * 100 / Oxygen.FULL));
		setChanged();
	}

	/** The fullest first. */
	void take(ServerPlayer player) {
		if (bottles.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_empty"));
			return;
		}
		Integer most = Collections.max(bottles);
		bottles.remove(most);
		player.getInventory().placeItemBackInInventory(Oxygen.bottle(most), Prediction.SERVER_ONLY);
		sound(player, 1.7f);
		player.sendOverlayMessage(Component.translatable("message.mcu.oxygen_taken", most * 100 / Oxygen.FULL));
		changed();
	}

	private void sound(ServerPlayer player, float pitch) {
		level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, pitch);
	}

	/** Nothing to work with. */
	private boolean dry() {
		return ice <= 0 && Vacuum.isAirless(level);
	}

	void tick() {
		boolean run = false;
		for (int i = 0; i < bottles.size() && !dry(); i++) {
			int more = Math.min(RATE, Oxygen.FULL - bottles.get(i));
			if (more <= 0) continue;
			run = true;
			bottles.set(i, bottles.get(i) + more);
			if (Vacuum.isAirless(level)) ice = Math.max(0, ice - more);
			if (bottles.get(i) == Oxygen.FULL) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
		}
		if (run) {
			setChanged();
			if (level.getGameTime() % 30 == 0) level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 1.8f);
			if (level.getGameTime() % 8 == 0) ((ServerLevel) level).sendParticles(ParticleTypes.SNOWFLAKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, 1, 0.15, 0, 0.15, 0.005);
		}
		if (getBlockState().getValue(OxygenCompressorBlock.RUNNING) != run) level.setBlock(worldPosition, getBlockState().setValue(OxygenCompressorBlock.RUNNING, run), 3);
	}

	private void changed() {
		setChanged();
		level.setBlock(worldPosition, getBlockState().setValue(OxygenCompressorBlock.BOTTLES, bottles.size()), 3);
	}

	/** Broken: the bottles fall out. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) for (int one : bottles) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), Oxygen.bottle(one));
		bottles.clear();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		bottles.clear();
		for (int i = 0; i < Math.min(PLACES, input.getIntOr("bottles", 0)); i++) bottles.add(input.getIntOr("bottle_" + i, 0));
		ice = input.getIntOr("ice", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("bottles", bottles.size());
		for (int i = 0; i < bottles.size(); i++) output.putInt("bottle_" + i, bottles.get(i));
		output.putInt("ice", ice);
	}
}
