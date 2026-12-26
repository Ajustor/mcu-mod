package com.mcumod.client.mixin.horizons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.McuMod;
import com.mcumod.client.render.ShipCrossing;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Diorama stops the game until the map of the world left behind is written. On the way to space and back it is written all the
 * same, but the game goes on; the map of that world is only opened again once done. Without that mod, this does nothing.
 */
@Pseudo
@Mixin(targets = "dev.diorama.data.TileStore", remap = false)
public class TileStoreMixin {

	@Unique
	private static final Map<Path, Future<?>> mcu$writing = new ConcurrentHashMap<>();

	@Shadow
	@Final
	private Path folder;

	@WrapOperation(method = "close", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/Future;get()Ljava/lang/Object;"))
	private Object mcu$later(Future<?> written, Operation<Object> original) {
		if (!ShipCrossing.isUnderWay()) return original.call(written);
		mcu$writing.put(folder, written);
		return null;
	}

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mcu$firstTheRest(CallbackInfo ci) {
		Future<?> written = mcu$writing.remove(folder);
		if (written == null) return;
		try {
			written.get();
		} catch (ExecutionException e) {
			McuMod.LOGGER.error("The map in {} could not be written", folder, e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
