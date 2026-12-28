package com.mcumod.mixin;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.ward.Lent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Right-clicking another armour must not swap a bolted Mark piece out either. */
@Mixin(Equippable.class)
public abstract class EquippableMixin {

	@Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
	private void mcu$suitIsBolted(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack worn = player.getItemBySlot(((Equippable) (Object) this).slot());
		if (Lent.is(worn) || !player.isCreative() && MarkSuitPieceItem.isStationOnly(worn)) cir.setReturnValue(InteractionResult.FAIL);
	}
}
