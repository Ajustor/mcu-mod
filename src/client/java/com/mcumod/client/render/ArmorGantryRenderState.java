package com.mcumod.client.render;

import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.SuitPiece;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.phys.Vec3;

/** Snapshot of the gantry for one frame. */
public class ArmorGantryRenderState extends BlockEntityRenderState {
	public GantrySequence.Phase phase = GantrySequence.Phase.IDLE;
	/** Sequence time in ticks, interpolated with partial ticks; goes on while the arms fold. */
	public float time;
	/** After an interruption: how far the arms have gone back from where they were, 0 to 1. */
	public float giveUp;
	/** Whoever stands on the platform, from its middle, and the way their body is turned. */
	public Vec3 wearer = Vec3.ZERO;
	public float wearerYaw, wearerSize = 1f;
	/** See {@link com.mcumod.client.anim.BodyAnim#standing}. */
	public float[] limbs = new float[9];
	/** Seen through the wearer's eyes: plates spread less, or they would fill the screen. */
	public boolean ownEyes;
	/** Number of pieces currently on the rack (0..4). */
	public int rackCount;
	/** Rack contents by SuitPiece ordinal, and whether the platform is free to show them standing on it. */
	public final ItemStack[] rack = new ItemStack[SuitPiece.values().length];
	public boolean platformFree;
}
