package com.mcumod.mixin.multiverse;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.phases.multiverse.Universes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Nether and the End one goes to are those of the universe one is in. */
@Mixin({NetherPortalBlock.class, EndPortalBlock.class})
public abstract class PortalBlocksMixin {

	@ModifyExpressionValue(method = "getPortalDestination", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
	private ResourceKey<Level> mcu$asInOurs(ResourceKey<Level> world) {
		return Universes.base(world);
	}

	@WrapOperation(method = "getPortalDestination", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getLevel(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/server/level/ServerLevel;"))
	private ServerLevel mcu$sameUniverse(MinecraftServer server, ResourceKey<Level> world, Operation<ServerLevel> get, @Local(argsOnly = true) ServerLevel from) {
		return get.call(server, Universes.in(world, Universes.of(from)));
	}
}
