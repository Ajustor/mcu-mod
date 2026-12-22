package com.mcumod.client.render;

import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/** Snapshot of the gantry for one frame. */
public class ArmorGantryRenderState extends BlockEntityRenderState {
	public GantrySequence.Phase phase = GantrySequence.Phase.IDLE;
	/** Sequence time in ticks, interpolated with partial ticks. */
	public float time;
	/** Number of pieces currently on the rack (0..4). */
	public int rackCount;
	/** Rack contents by SuitPiece ordinal, and whether the platform is free to show them standing on it. */
	public final ItemStack[] rack = new ItemStack[SuitPiece.values().length];
	public boolean platformFree;
}
