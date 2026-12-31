package com.mcumod.mixin;

import com.mcumod.core.combat.FastMoves;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every leap, dash or blow of ours goes through here: the server tells a player how fast they go now. */
@Mixin(ServerEntity.class)
public class ThrownPlayerMixin {

	@Shadow
	@Final
	private Entity entity;

	@Inject(method = "sendChanges", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;syncVelocity:Z", opcode = Opcodes.PUTFIELD))
	private void mcu$thrown(CallbackInfo ci) {
		if (entity instanceof ServerPlayer player) FastMoves.thrown(player);
	}
}
