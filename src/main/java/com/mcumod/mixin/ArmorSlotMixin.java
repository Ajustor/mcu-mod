package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Mark suit is bolted on: outside creative its pieces cannot be pulled out of the armour slots by hand. */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class ArmorSlotMixin {

	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void mcu$suitIsBolted(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (!player.isCreative() && MarkSuitPieceItem.isStationOnly(((Slot) (Object) this).getItem())) cir.setReturnValue(false);
	}
}
