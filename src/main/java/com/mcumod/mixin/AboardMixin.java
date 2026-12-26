package com.mcumod.mixin;

import com.mcumod.phases.phase3.space.Benatar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A jump ends where nothing is loaded yet. The game puts whatever gets there to sleep, players apart, and takes it away from
 * those who see it: they would find themselves adrift, without their ship. It stays awake with them, and all aboard as well.
 */
@Mixin(Entity.class)
public class AboardMixin {

	@Unique
	private boolean mcu$awake;

	/**
	 * Only where the world runs for everything: elsewhere the game would never have heard that this one started, or would not be
	 * told that it stopped, and would keep a ghost of it.
	 */
	@Inject(method = "baseTick", at = @At("HEAD"))
	private void mcu$flown(CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		Benatar ship = self instanceof Benatar mine ? mine : self.getVehicle() instanceof Benatar other ? other : null;
		if (ship == null && !mcu$awake) return;
		if (self.level() instanceof ServerLevel level && level.isPositionEntityTicking(self.blockPosition())) mcu$awake = ship != null && ship.hasPlayer();
	}

	@Inject(method = "isAlwaysTicking", at = @At("HEAD"), cancellable = true)
	private void mcu$awake(CallbackInfoReturnable<Boolean> cir) {
		if (mcu$awake) cir.setReturnValue(true);
	}
}
