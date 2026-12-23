package com.mcumod.mixin;

import com.mcumod.phases.phase1.entity.RestingMjolnir;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mjolnir never lies around as an item: dropped, lost or thrown out, it stands on the ground as {@link RestingMjolnir}. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mcu$standsOnTheGround(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.isRemoved() || !self.getItem().is(Phase1Items.MJOLNIR) || !(self.level() instanceof ServerLevel level)) return;
		RestingMjolnir.replace(level, self);
		ci.cancel();
	}

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mcu$notByWalkingOverIt(Player player, CallbackInfo ci) {
		if (((ItemEntity) (Object) this).getItem().is(Phase1Items.MJOLNIR)) ci.cancel();
	}
}
