package com.mcumod.client.mixin.sodium;

import com.mcumod.client.render.energy.DomeView;
import com.mcumod.client.render.portal.LivePortals;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sodium sends changed blocks straight to the main renderer, whatever level they are in. Views through portals must
 * hear about them too, and changes in another dimension are none of the main renderer's business.
 */
@Mixin(value = LevelExtractor.class, priority = 1500)
public class SodiumLevelExtractorMixin {

	@Inject(method = "setBlocksDirty(IIIIII)V", at = @At("HEAD"), cancellable = true)
	private void mcu$blocks(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, CallbackInfo ci) {
		mcu$sections(minX >> 4, minY >> 4, minZ >> 4, maxX >> 4, maxY >> 4, maxZ >> 4, ci);
	}

	@Inject(method = "setSectionDirtyWithNeighbors(III)V", at = @At("HEAD"), cancellable = true)
	private void mcu$neighbours(int x, int y, int z, CallbackInfo ci) {
		mcu$sections(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1, ci);
	}

	@Inject(method = "setBlockDirty(Lnet/minecraft/core/BlockPos;Z)V", at = @At("HEAD"), cancellable = true)
	private void mcu$block(BlockPos pos, boolean important, CallbackInfo ci) {
		mcu$sections(pos.getX() - 1 >> 4, pos.getY() - 1 >> 4, pos.getZ() - 1 >> 4, pos.getX() + 1 >> 4, pos.getY() + 1 >> 4, pos.getZ() + 1 >> 4, ci);
	}

	/** Around the player, {@link com.mcumod.client.mixin.LevelExtractorMixin} passes it on. */
	@Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"), cancellable = true)
	private void mcu$section(int x, int y, int z, boolean important, CallbackInfo ci) {
		if (LivePortals.isElsewhere((LevelExtractor) (Object) this)) mcu$sections(x, y, z, x, y, z, ci);
	}

	@Unique
	private void mcu$sections(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, CallbackInfo ci) {
		LevelExtractor self = (LevelExtractor) (Object) this;
		if (LivePortals.hasViews()) {
			for (int x = minX; x <= maxX; x++) {
				for (int y = minY; y <= maxY; y++) {
					for (int z = minZ; z <= maxZ; z++) LivePortals.sectionChanged(self, x, y, z);
				}
			}
		}
		for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++) DomeView.changed(self, x, y, z);
		if (LivePortals.isElsewhere(self)) ci.cancel();
	}
}
