package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.SuitReactor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Merging two chestplate shares here would eat the second one, or the reactor in it. */
@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin extends AbstractContainerMenu {

	private GrindstoneMenuMixin(MenuType<?> type, int id) {
		super(type, id);
	}

	@Inject(method = "mergeItems", at = @At("HEAD"), cancellable = true)
	private void mcu$keepShares(ItemStack first, ItemStack second, CallbackInfoReturnable<ItemStack> cir) {
		if (SuitParts.isShare(first) || SuitParts.isShare(second) || SuitReactor.get(second) != null) cir.setReturnValue(ItemStack.EMPTY);
	}
}
