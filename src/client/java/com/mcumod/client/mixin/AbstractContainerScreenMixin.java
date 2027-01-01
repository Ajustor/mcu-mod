package com.mcumod.client.mixin;

import com.mcumod.client.gui.StonePouchMouse;
import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The wheel of the mouse chooses among the stones of a gauntlet or of a Mark 85, where the game has it choose in a bundle. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

	@Shadow
	protected abstract void addItemSlotMouseAction(ItemSlotMouseAction action);

	@Inject(method = "init", at = @At("TAIL"))
	private void mcu$stones(CallbackInfo ci) {
		addItemSlotMouseAction(new StonePouchMouse());
	}
}
