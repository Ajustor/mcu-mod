package com.mcumod.phases.phase2.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The stones that rise and sink around the light. Where they are only depends on the time of the world: everybody sees the same, and
 * nothing is worked out for a place where nobody is. Put the light out, and they fall.
 */
public class AetherLightBlockEntity extends BlockEntity {

	/** One block of a stone, from the light, and which stone it is part of. */
	public record Stone(BlockPos at, BlockState state, int group) {
		static final Codec<Stone> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("at").forGetter(Stone::at), BlockState.CODEC.fieldOf("state").forGetter(Stone::state),
				Codec.INT.fieldOf("group").forGetter(Stone::group)).apply(i, Stone::new));
	}

	/** Ticks from one time it is at the top to the next, for the quickest of them; and how far from its middle, in blocks. */
	private static final int PERIOD = 200;
	public static final double RISE = 0.8;

	private List<Stone> stones = List.of();

	public AetherLightBlockEntity(BlockPos pos, BlockState state) {
		super(AetherBlocks.LIGHT_ENTITY, pos, state);
	}

	public List<Stone> stones() {
		return stones;
	}

	void hold(List<Stone> stones) {
		this.stones = List.copyOf(stones);
		setChanged();
	}

	/** How far above its middle that stone is. */
	public static double rise(long time, float partial, int group) {
		int period = PERIOD + group * 34;
		return Math.sin((time % period + partial) / period * 2 * Math.PI + group * 1.9) * RISE;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (!(level instanceof ServerLevel server)) return;
		for (Stone stone : stones) {
			BlockPos at = pos.offset(stone.at);
			if (!server.isLoaded(at) || !server.getBlockState(at).isAir()) continue;
			FallingBlockEntity falling = FallingBlockEntity.fall(server, at, stone.state);
			falling.disableDrop();
			falling.setPos(falling.getX(), falling.getY() + rise(server.getGameTime(), 0, stone.group), falling.getZ());
		}
		stones = List.of();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		stones = input.read("stones", Stone.CODEC.listOf()).orElse(List.of());
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("stones", Stone.CODEC.listOf(), stones);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
