package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.SuitReactor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Two gauntlets on a crafting table would come out as a brand new chestplate, and a reactor would not come out at all. */
@Mixin(RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin {

	@Inject(method = "canCombine", at = @At("HEAD"), cancellable = true)
	private static void mcu$notShares(ItemStack first, ItemStack second, CallbackInfoReturnable<Boolean> cir) {
		if (SuitParts.isShare(first) || SuitParts.isShare(second) || SuitReactor.get(first) != null || SuitReactor.get(second) != null) cir.setReturnValue(false);
	}
}
