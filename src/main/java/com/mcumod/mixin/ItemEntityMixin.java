package com.mcumod.mixin;

import com.mcumod.phases.phase1.entity.RestingMjolnir;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Thor's weapons never lie around as items: dropped, lost or thrown out, they stand on the ground as {@link RestingMjolnir}. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mcu$standsOnTheGround(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.isRemoved() || !ThorWeaponItem.is(self.getItem()) || !(self.level() instanceof ServerLevel level)) return;
		RestingMjolnir.replace(level, self);
		ci.cancel();
	}

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mcu$notByWalkingOverIt(Player player, CallbackInfo ci) {
		if (ThorWeaponItem.is(((ItemEntity) (Object) this).getItem())) ci.cancel();
	}
}
