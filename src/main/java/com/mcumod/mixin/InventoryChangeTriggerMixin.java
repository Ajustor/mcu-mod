package com.mcumod.mixin;

import com.mcumod.phases.stark.ward.Lent;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Being lent a suit is not having made it: no advancement, no recipe. */
@Mixin(InventoryChangeTrigger.class)
public class InventoryChangeTriggerMixin {

	@Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
	private void mcu$notTheirs(ServerPlayer player, Inventory inventory, ItemStack changed, CallbackInfo ci) {
		if (Lent.is(changed)) ci.cancel();
	}
}
