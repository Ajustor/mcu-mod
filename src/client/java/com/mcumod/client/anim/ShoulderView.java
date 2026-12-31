package com.mcumod.client.anim;

import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.phases.combo.ShoulderRide;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Whoever sits on a shoulder stays on it as it is drawn: it leans in flight, which the server knows nothing of. */
public final class ShoulderView {

	private ShoulderView() {
	}

	/** After {@link BodyAnim}, {@link FastFlight} and {@link SpiderMotion}: they say how everybody leans, and turn them. */
	public static void register() {
		ShoulderRide.leaning = carrier -> new float[]{BodyAnim.lean(carrier, 1f), BodyAnim.roll(carrier, 1f)};
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player carrier : level.players()) {
				for (Entity passenger : carrier.getPassengers()) {
					if (!(passenger instanceof Player rider)) continue;
					carrier.positionRider(rider);
					// Turns with them, as in a boat, and may still look anywhere.
					if (rider == Minecraft.getInstance().player) rider.setYRot(rider.getYRot() + Mth.wrapDegrees(carrier.yBodyRot - carrier.yBodyRotO));
				}
			}
		});
	}
}
