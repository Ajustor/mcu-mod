package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.phase1.ability.SuitTraits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nothing is drunk through a closed helmet. Food is refused before, see {@link PlayerMixin}. */
@Mixin(Consumable.class)
public class ConsumableMixin {

	@ModifyReturnValue(method = "canConsume", at = @At("RETURN"))
	private boolean mcu$openTheHelmet(boolean can, LivingEntity who, ItemStack what) {
		if (!can || !(who instanceof Player player) || !SuitTraits.isSwallowed(what) || !SuitTraits.isFaceShut(player)) return can;
		SuitTraits.askToOpen(player);
		return false;
	}
}
