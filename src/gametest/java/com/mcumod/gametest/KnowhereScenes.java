package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.knowhere.Knowhere;
import com.mcumod.phases.phase3.knowhere.KnowherePlan;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

/** The free port in the head of a dead god: {@code MCU_PART} says what is played there. */
final class KnowhereScenes extends HeroScenes {

	private static final int G = KnowherePlan.GROUND;

	KnowhereScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		switch (Played.part("city")) {
			case "city" -> city();
			default -> throw new IllegalArgumentException(Played.part(""));
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void there(double x, double y, double z, float yaw, float pitch) {
		command("execute in mcu:knowhere run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		until(200, () -> ctx.computeOnClient(mc -> mc.level != null && Knowhere.isKnowhere(mc.level)));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Seen from a place where nobody stands. */
	private void seen(double x, double y, double z, float yaw, float pitch, String name) {
		command("gamemode spectator @a");
		there(x, y, z, yaw, pitch);
		until(200, () -> ctx.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()));
		ctx.waitTicks(20);
		shot(name);
	}

	private void city() {
		there(0.5, G, KnowherePlan.LAND_Z + 0.5, 180, 0);
		check("on the square, on firm ground", until(60, () -> test(p -> p.onGround() && Math.abs(p.getY() - G) < 0.1)));
		ctx.waitTicks(40);
		check("one breathes there", test(p -> p.getAirSupply() == p.getMaxAirSupply() && p.getHealth() == p.getMaxHealth()));
		seen(0.5, G + 2, 22.5, 180, -4, "a_from_the_square");
		seen(0.5, G + 1, -6.5, 180, 0, "b_street");
		seen(4.5, G + 1, -12.5, 60, 2, "c_stalls_left");
		seen(-4.5, G + 1, -12.5, -60, 2, "d_stalls_right");
		seen(0.5, G + 2, -40.5, 180, 5, "e_tavern");
		seen(0.5, G + 30, 20.5, 180, 32, "f_above");
		seen(0.5, G + 12, -28.5, 0, 0, "g_the_eyes");
		seen(10.5, 135, 190.5, 178, 6, "h_the_face");
		seen(-150.5, 150, 110.5, -126, 10, "i_three_quarters");
	}
}
