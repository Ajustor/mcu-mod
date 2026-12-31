package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.phases.falcon.FalconPlans;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What takes plans comes out of a workbench for whoever has read them only. */
@Mixin(CraftingMenu.class)
public class CraftingMenuMixin {

	@ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack mcu$plans(ItemStack made, @Local(argsOnly = true) Player player) {
		return player instanceof ServerPlayer one && !FalconPlans.mayMake(one, made) ? ItemStack.EMPTY : made;
	}
}
