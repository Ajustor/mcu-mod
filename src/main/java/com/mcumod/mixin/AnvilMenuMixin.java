package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.SuitReactor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merging two chestplate shares here would eat the second one, or the reactor in it. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends AbstractContainerMenu {

	private AnvilMenuMixin(MenuType<?> type, int id) {
		super(type, id);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void mcu$keepShares(CallbackInfo ci) {
		ItemStack first = getSlot(AnvilMenu.INPUT_SLOT).getItem(), second = getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem();
		if (!first.is(second.getItem()) || !SuitParts.isShare(first) && !SuitParts.isShare(second) && SuitReactor.get(second) == null) return;
		getSlot(AnvilMenu.RESULT_SLOT).set(ItemStack.EMPTY);
		ci.cancel();
	}
}
