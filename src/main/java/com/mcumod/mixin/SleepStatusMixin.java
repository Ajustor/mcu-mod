package com.mcumod.mixin;

import com.mcumod.core.progression.SyntheticBody;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Synthetic bodies never sleep: the night does not wait for them. */
@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {

	@ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
	private List<ServerPlayer> mcu$whoeverSleeps(List<ServerPlayer> players) {
		return players.stream().anyMatch(SyntheticBody::is) ? players.stream().filter(player -> !SyntheticBody.is(player)).toList() : players;
	}
}
