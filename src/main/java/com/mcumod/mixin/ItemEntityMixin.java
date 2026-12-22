package com.mcumod.mixin;

import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The unworthy cannot pick Mjolnir up. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mcu$onlyTheWorthy(Player player, CallbackInfo ci) {
		if (((ItemEntity) (Object) this).getItem().is(Phase1Items.MJOLNIR) && !Worthiness.isWorthy(player)) ci.cancel();
	}
}
