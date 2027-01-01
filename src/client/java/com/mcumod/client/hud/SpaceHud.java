package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.space.ShipFlight;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.client.render.SpaceView;
import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.SpaceFarer;
import com.mcumod.phases.phase3.space.Vacuum;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Out in space: what is left to breathe, and at the controls the planet one looks at. Also the small jets of one's own suit. */
public final class SpaceHud {

	private static final int BLUE = 0xFF7FD8FF, RED = 0xFFFF6A3D, WIDTH = 64;

	private SpaceHud() {
	}

	public static void register() {
		HudElementRegistry.addLast(McuMod.id("space_hud"), SpaceHud::extract);
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			LocalPlayer player = mc.player;
			if (player == null || mc.isPaused()) return;
			if (SpaceView.comesDown(player.level(), player.getY()) && !player.isPassenger() && player.input.hasForwardImpulse() && !player.input.keyPresses.jump()) {
				Vec3 v = player.getDeltaMovement(); // a suit flies level, wherever one looks: it would stay up there
				player.setDeltaMovement(v.x, Orbit.sink(player.getY(), new ShipFlight.Motion(v.x, v.y, v.z)).y(), v.z);
			}
			if (!Space.isSpace(player.level()) || player.isPassenger() || player.isSpectator() || !player.isAlive()) return;
			jets(mc, player);
			player.setDeltaMovement(Space.around(player.level(), player.position(), player.getDeltaMovement(), SpaceFarer.canComeDown(player)));
		});
	}

	private static void jets(Minecraft mc, LocalPlayer player) {
		if (!Vacuum.floats(player) || HoverFlight.isUp(player)) return; // a suit flies by its own means
		boolean keys = mc.gui.screen() == null;
		player.setDeltaMovement(Vacuum.thrust(player, keys && mc.options.keyJump.isDown(), keys && mc.options.keyShift.isDown()));
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.isSpectator()) return;
		boolean diving = player.isEyeInFluid(FluidTags.WATER) && Oxygen.suited(player);
		if (!Space.isSpace(player.level()) && !diving) return;
		if (player.getVehicle() instanceof Benatar ship) {
			if (ship.jumping() <= 0) planet(g, mc.font, ship.position(), player.getLookAngle(), ship.getControllingPassenger() == player);
		} else if (com.mcumod.phases.cosmic.CosmicPath.isReady(player) && player.getAbilities().flying) planet(g, mc.font, player.position(), player.getLookAngle(), true);
		ItemStack from = Oxygen.source(player);
		if (Oxygen.room(from) > 0) oxygen(g, mc.font, from);
	}

	/** Under the crosshair, out of the way of messages. @param jumps whether they may jump there */
	private static void planet(GuiGraphicsExtractor g, Font font, Vec3 at, Vec3 look, boolean jumps) {
		Planet goal = Space.aimed(at, look);
		if (goal == null) return;
		int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 16;
		long away = Math.round((Space.from(goal, at).length() - Planet.ENTERED) / 10) * 10;
		centred(g, font, Component.translatable("hud.mcu.planet", Component.translatable("planet.mcu." + goal.name().toLowerCase(Locale.ROOT)), Math.max(0, away)), x, y, Sheet.WHITE);
		if (jumps && Space.ahead(at, look) != null) {
			centred(g, font, Component.translatable("hud.mcu.jump", Minecraft.getInstance().options.keySprint.getTranslatedKeyMessage()), x, y + 11, BLUE);
		}
	}

	private static void centred(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int colour) {
		int w = font.width(text);
		g.fill(x - w / 2 - 3, y - 2, x + w / 2 + 3, y + 9, 0x90111B26);
		g.text(font, text, x - w / 2, y, colour, false);
	}

	/** Right of the hotbar, clear of the messages: one bar a bottle, and the time left. */
	private static void oxygen(GuiGraphicsExtractor g, Font font, ItemStack from) {
		int left = Oxygen.left(from), room = Oxygen.room(from), x = g.guiWidth() / 2 + 101, y = g.guiHeight() - 9;
		boolean low = left <= 1200;
		g.fill(x - 2, y - 10, x + WIDTH, y + 5, 0xB0111B26);
		int seconds = left / 20;
		g.text(font, Component.translatable("hud.mcu.oxygen", String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)), x, y - 9, low ? RED : Sheet.WHITE, false);
		int wide = (WIDTH - 2 - (room - 1) * 2) / room;
		for (int i = 0; i < room; i++) {
			int x0 = x + i * (wide + 2);
			g.fill(x0, y + 1, x0 + wide, y + 4, 0xFF26323F);
			if (i < Oxygen.tanks(from).size()) g.fill(x0, y + 1, x0 + Math.round((float) wide * Oxygen.tanks(from).get(i) / Oxygen.FULL), y + 4, low ? RED : BLUE);
		}
	}
}
