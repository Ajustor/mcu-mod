package com.mcumod.client.render;

import com.mcumod.core.suit.SuitPiece;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.item.ItemStack;

/** The armour left in a gantry, by {@link SuitPiece}. */
public class ArmorGantryRenderState extends BlockEntityRenderState {
	public final ItemStack[] rack = new ItemStack[SuitPiece.values().length];
}
