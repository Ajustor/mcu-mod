package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.phase3.ability.WallCrawl;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Head down, the eyes are where the feet were: for the view as for the aim. */
@Mixin(Avatar.class)
public abstract class AvatarMixin {

	@ModifyReturnValue(method = "getDefaultDimensions", at = @At("RETURN"))
	private EntityDimensions mcu$headDown(EntityDimensions size) {
		return WallCrawl.isHeadDown((Avatar) (Object) this) ? size.withEyeHeight(size.height() - size.eyeHeight()) : size;
	}
}
