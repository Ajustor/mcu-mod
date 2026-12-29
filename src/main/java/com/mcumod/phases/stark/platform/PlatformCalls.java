package com.mcumod.phases.stark.platform;

import com.mcumod.assistant.Line;
import com.mcumod.assistant.Suits;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisBases.Heard;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity.Ready;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** "Prepare the suit", said to a base one of whose platforms has it. */
public final class PlatformCalls {

	private PlatformCalls() {
	}

	/**
	 * The one they stand on first, then one that can, then the nearest.
	 *
	 * @param suit  null for any
	 * @param stood only the one they stand on
	 * @return what is answered; null if no platform of the base that hears them has it, or if its suits are not theirs to command
	 */
	public static Line.Said prepare(ServerPlayer player, SuitDefinition suit, boolean stood) {
		if (!(JarvisBases.hearing(player) instanceof Heard heard) || !heard.base().commandsSuits(player)) return null;
		List<SuitPlatformBlockEntity> all = heard.base().devices().stream().filter(device -> device.kind() == DeviceKind.PLATFORM && device.here()).map(Device::pos)
				.map(pos -> SuitPlatformBlock.of(player.level(), pos)).filter(platform -> platform != null && platform.has(suit) && (!stood || platform.isInMiddle(player)))
				.sorted(Comparator.comparing((SuitPlatformBlockEntity platform) -> !platform.isInMiddle(player)).thenComparing(platform -> platform.ready(player, true) != Ready.DRESS)
						.thenComparingDouble(platform -> platform.middle().distanceToSqr(player.position()))).toList();
		if (all.isEmpty()) return null;
		SuitPlatformBlockEntity platform = all.getFirst();
		Component name = Suits.name((suit == null ? platform.suit() : suit).id());
		long lacks = platform.lacks();
		Ready ready = platform.call(player);
		return switch (ready) {
			case DRESS -> (platform.isAwaiting() ? Line.SUIT_READY : Line.SUIT_CLOSES).with(name);
			case LACKS -> Line.BASE_FAILED.with(name, Component.translatable("message.mcu.platform.lacks", lacks));
			// Part of it is on them already, and the rest cannot follow.
			case UNDRESS -> Line.BASE_FAILED.with(name, lacks > 0 ? Component.translatable("message.mcu.platform.lacks", lacks) : SuitPlatformBlockEntity.why(Ready.WORN));
			case BUSY, AWAY, REACTOR, EMPTY, WORN -> Line.BASE_FAILED.with(name, SuitPlatformBlockEntity.why(ready));
		};
	}
}
