package com.mcumod.client.fx;

import com.mcumod.client.OldWorld;
import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/** Mark 43: living things outlined through walls for a while, on the screen of whoever scans and nobody else's. */
public final class InfraredScan {

	public static final double RANGE = 40;
	private static final int TICKS = 200;
	private static long until = Long.MIN_VALUE;

	static {
		OldWorld.forget(() -> until = Long.MIN_VALUE); // it is an hour of its clock
	}

	private InfraredScan() {
	}

	static void start(Player scanner) {
		if (scanner == Minecraft.getInstance().player) until = scanner.level().getGameTime() + TICKS;
	}

	/** A cloaked agent does not show either. */
	public static boolean shows(Entity entity) {
		Player me = Minecraft.getInstance().player;
		if (me == null || entity == me || !(entity instanceof LivingEntity) || entity instanceof ArmorStand) return false;
		long left = until - me.level().getGameTime();
		boolean seen = left > 0 && left <= TICKS && entity.distanceTo(me) < RANGE || NewSuitsFx.scouted(entity);
		return seen && !entity.getAttachedOrElse(McuAttachments.STEALTH, false);
	}
}
