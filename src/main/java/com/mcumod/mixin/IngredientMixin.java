package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.SuitReactor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A gauntlet is not a chestplate, and no recipe is to eat one with its reactor. */
@Mixin(Ingredient.class)
public abstract class IngredientMixin {

	@Inject(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
	private void mcu$notAShare(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (SuitParts.isShare(stack) || SuitReactor.get(stack) != null) cir.setReturnValue(false);
	}
}
