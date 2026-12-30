package com.mcumod.phases.phase1.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One of the two blocks of the wall that slide away. Whether one may go through is said by the block alone; this only knows how far its
 * two halves are, for whoever looks. Nothing of it is kept: a world that is left while they close finds them open.
 */
public class WorldTreeBlockEntity extends BlockEntity {

	/** How long the halves take to slide, either way. */
	public static final int SLIDE = 34;

	/** On the server: on its way back. */
	private boolean closing;
	private float from, to;
	private long since = Long.MIN_VALUE / 2;

	public WorldTreeBlockEntity(BlockPos pos, BlockState state) {
		super(Phase1Blocks.WORLD_TREE_ENTITY, pos, state);
		// Whoever comes later finds it as it is.
		from = to = state.getValue(WorldTreeBlock.OPEN) ? 1 : 0;
	}

	boolean closing() {
		return closing;
	}

	void closing(boolean closing) {
		this.closing = closing;
	}

	/** The state comes first when it opens, and last once it is shut. */
	@Override
	public void setBlockState(BlockState state) {
		boolean was = getBlockState().getValue(WorldTreeBlock.OPEN), open = state.getValue(WorldTreeBlock.OPEN);
		super.setBlockState(state);
		if (open == was) return;
		if (open) slide(1);
		else from = to = 0;
	}

	@Override
	public boolean triggerEvent(int event, int value) {
		if (event != WorldTreeBlock.SLIDES) return super.triggerEvent(event, value);
		if (level != null && level.isClientSide()) slide(value);
		return true;
	}

	private void slide(float where) {
		if (level == null) return;
		from = out(0);
		to = where;
		since = level.getGameTime();
	}

	/** From 0, shut, to 1, gone into the stones on both sides. */
	public float out(float partial) {
		if (level == null || from == to) return to;
		float t = Mth.clamp((level.getGameTime() - since + partial) / SLIDE, 0, 1);
		return Mth.lerp(t * t * (3 - 2 * t), from, to);
	}

	public boolean moves() {
		return level != null && from != to && level.getGameTime() - since < SLIDE;
	}
}
