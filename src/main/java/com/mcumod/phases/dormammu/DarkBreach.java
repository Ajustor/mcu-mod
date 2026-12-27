package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.WorldEvent;
import com.mcumod.phases.dormammu.BreachRules.Cause;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;

/** What the game says of a dark breach, see {@link Breaches}; the event itself is a {@link Breach}. */
final class DarkBreach implements WorldEvent {

	static final DarkBreach INSTANCE = new DarkBreach();

	private DarkBreach() {
	}

	@Override
	public Identifier id() {
		return McuMod.id("dark_breach");
	}

	@Override
	public Alert alert(ServerLevel level, BlockPos at) {
		return new Alert(Component.translatable("alert.mcu.breach"), Component.translatable("alert.mcu.breach.text"), Alert.HOSTILE, SoundEvents.WARDEN_NEARBY_CLOSEST, 130);
	}

	@Override
	public int notice() {
		return BreachRules.Stage.NOTICE.lasts();
	}

	@Override
	public boolean canStart(ServerLevel level, BlockPos at) {
		return Breaches.refusal(level) == null;
	}

	@Override
	public void start(ServerLevel level, BlockPos at) {
		Breaches.start(level, at, Cause.WILD);
	}

	@Override
	public boolean tick(ServerLevel level) {
		Breach now = Breaches.now(level);
		return now != null && now.tick();
	}

	@Override
	public void stop(ServerLevel level) {
		Breach now = Breaches.now(level);
		if (now != null) now.vanish();
	}
}
