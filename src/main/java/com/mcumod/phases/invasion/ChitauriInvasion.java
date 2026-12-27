package com.mcumod.phases.invasion;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.WorldEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;

/** What the game says of the invasion of New York, see {@link Invasions}; the event itself is an {@link Invasion}. */
final class ChitauriInvasion implements WorldEvent {

	static final ChitauriInvasion INSTANCE = new ChitauriInvasion();

	private ChitauriInvasion() {
	}

	@Override
	public Identifier id() {
		return McuMod.id("chitauri_invasion");
	}

	@Override
	public Alert alert(ServerLevel level, BlockPos at) {
		return new Alert(Component.translatable("alert.mcu.invasion"), Component.translatable("alert.mcu.invasion.text"), Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 120);
	}

	@Override
	public int notice() {
		return InvasionRules.Stage.NOTICE.lasts();
	}

	@Override
	public boolean canStart(ServerLevel level, BlockPos at) {
		return Invasions.refusal(level, at) == null;
	}

	@Override
	public void start(ServerLevel level, BlockPos at) {
		Invasions.start(level, at);
	}

	@Override
	public boolean tick(ServerLevel level) {
		Invasion now = Invasions.now(level);
		return now != null && now.tick();
	}

	@Override
	public void stop(ServerLevel level) {
		Invasion now = Invasions.now(level);
		if (now != null) now.vanish();
	}
}
