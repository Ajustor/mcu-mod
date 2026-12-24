package com.mcumod.mixin;

import com.mcumod.phases.phase2.entity.SlingPortal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One's arm goes through portals: blocks near the other end are within reach. */
@Mixin(Player.class)
public class PlayerMixin {

	@Inject(method = "isWithinBlockInteractionRange", at = @At("RETURN"), cancellable = true)
	private void mcu$throughPortals(BlockPos pos, double extra, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (!cir.getReturnValueZ() && SlingPortal.reaches(self, pos, self.blockInteractionRange() + extra)) cir.setReturnValue(true);
	}
}
