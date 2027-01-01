package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.Hearing;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;

/** Talking to a base: what is said to it, what it answers, and what it says by itself. */
public final class BaseTalk {

	/** Names of the routines of the base that listens to a player, for their own game to know them when they are said. Along with {@link JarvisBases#HEARING}. */
	public static final AttachmentType<List<String>> ROUTINES = AttachmentRegistry.create(McuMod.id("jarvis_routine_names"), b -> b
			.syncWith(ByteBufCodecs.stringUtf8(com.mcumod.phases.stark.jarvis.DeviceNames.LENGTH).apply(ByteBufCodecs.list(Routines.MOST)), AttachmentSyncPredicate.targetOnly()));
	private static final int PERIOD = 5;

	private BaseTalk() {
	}

	/** After {@link JarvisBases}: it looks at who is heard first. */
	public static void register() {
		RoutinePayloads.register();
		BaseOrders.register();
		BaseAlerts.register();
		BaseDepartures.register();
		BaseCrafts.register();
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % PERIOD == 0) for (ServerPlayer player : level.players()) update(player);
			BaseOrders.tick(level);
			BaseAlerts.tick(level);
			BaseCrafts.tick(level);
		});
	}

	private static void update(ServerPlayer player) {
		List<String> now = player.getAttached(JarvisBases.HEARING) instanceof Hearing hearing && player.level().isLoaded(hearing.server())
				&& player.level().getBlockEntity(hearing.server()) instanceof JarvisServerBlockEntity base ? base.routines().names() : List.of();
		if (now.equals(player.getAttachedOrElse(ROUTINES, List.of()))) return;
		if (now.isEmpty()) player.removeAttached(ROUTINES);
		else player.setAttached(ROUTINES, now);
	}
}
