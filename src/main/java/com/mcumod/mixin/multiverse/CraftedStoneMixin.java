package com.mcumod.mixin.multiverse;

import com.mcumod.phases.phase2.stone.StoneOrigin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A stone keeps its universe on the crafting table. */
@Mixin({ShapedRecipe.class, ShapelessRecipe.class})
public abstract class CraftedStoneMixin {

	@Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
	private void mcu$sameUniverse(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
		StoneOrigin.crafted(cir.getReturnValue(), input);
	}
}
