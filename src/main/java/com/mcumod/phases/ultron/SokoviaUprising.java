package com.mcumod.phases.ultron;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.WorldEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;

/** What the game says of the uprising of Sokovia, see {@link Uprisings}; the event itself is an {@link Uprising}. */
final class SokoviaUprising implements WorldEvent {

	static final SokoviaUprising INSTANCE = new SokoviaUprising();

	private SokoviaUprising() {
	}

	@Override
	public Identifier id() {
		return McuMod.id("sokovia_uprising");
	}

	@Override
	public Alert alert(ServerLevel level, BlockPos at) {
		return new Alert(Component.translatable("alert.mcu.uprising"), Component.translatable("alert.mcu.uprising.text"), Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 130);
	}

	@Override
	public int notice() {
		return UprisingRules.Stage.NOTICE.lasts();
	}

	@Override
	public boolean canStart(ServerLevel level, BlockPos at) {
		return Uprisings.refusal(level) == null;
	}

	@Override
	public void start(ServerLevel level, BlockPos at) {
		Uprisings.start(level, at, null);
	}

	@Override
	public boolean tick(ServerLevel level) {
		Uprising now = Uprisings.now(level);
		return now != null && now.tick();
	}

	@Override
	public void stop(ServerLevel level) {
		Uprising now = Uprisings.now(level);
		if (now != null) now.vanish();
	}
}
