package com.mcumod.mixin.multiverse;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.phases.multiverse.Universes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A frame of obsidian lights up in every universe. */
@Mixin(BaseFireBlock.class)
public abstract class FireMixin {

	@ModifyExpressionValue(method = "inPortalDimension", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;dimension()Lnet/minecraft/resources/ResourceKey;"))
	private static ResourceKey<Level> mcu$asInOurs(ResourceKey<Level> world) {
		return Universes.base(world);
	}
}
