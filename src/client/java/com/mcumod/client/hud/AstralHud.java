package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.astral.AstralState;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Out of one's body: what is left of the energy that keeps one there, how the body fares, how far it is. */
public final class AstralHud {

	private static final int WIDTH = 150, AMBER = 0xFFFF9A3D, RED = 0xFFFF5A4A, HALO = 0xFFFFC24A, NEAR = 6;

	private AstralHud() {
	}

	public static void register() {
		HudElementRegistry.addLast(McuMod.id("astral_hud"), AstralHud::extract);
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		AstralState state = player == null ? null : player.getAttached(McuAttachments.ASTRAL);
		if (state == null) return;
		Font font = mc.font;
		int x = (g.guiWidth() - WIDTH) / 2, y = g.guiHeight() - 50;
		Sheet.plate(g, x, y, WIDTH, 44, 0xD0111B26, 4, 0);
		Sheet.frame(g, x, y, WIDTH, 44, Sheet.EDGE, 4, 0);
		float mana = player.getAttachedOrCreate(McuAttachments.RESOURCES).ratio(ResourceType.MYSTIC_MANA);
		line(g, font, Component.translatable("hud.mcu.astral_energy"), Math.round(mana * 100) + " %", x, y + 6, mana, mana < 0.2f ? RED : AMBER);
		float health = Math.clamp(state.health() / player.getMaxHealth(), 0f, 1f);
		int away = (int) Math.round(Vec3.atBottomCenterOf(state.place().pos()).distanceTo(player.position()));
		line(g, font, Component.translatable("hud.mcu.astral_body"), Component.translatable("hud.mcu.astral_away", away, state.reach()).getString(), x, y + 19, health, health < 0.5f ? RED : 0xFF7BE36A);
		if (away >= NEAR) way(g, mc, state, away);
		Component back = Component.translatable("hud.mcu.astral_back", key(player));
		g.text(font, back, x + (WIDTH - font.width(back)) / 2, y + 33, Sheet.SOFT);
	}

	/** Where the body lies: the game does not draw it behind a wall. Off the screen, the side to turn to. */
	private static void way(GuiGraphicsExtractor g, Minecraft mc, AstralState state, int away) {
		Vec3 body = Vec3.atBottomCenterOf(state.place().pos()).add(0, 0.3, 0);
		Vec3 seen = mc.gameRenderer.projectPointToScreen(body);
		int w = g.guiWidth(), h = g.guiHeight(), x, y;
		String text = away + " m";
		if (seen.z < 1 && Math.abs(seen.x) < 0.95 && Math.abs(seen.y) < 0.95) {
			x = (int) Math.round((seen.x + 1) / 2 * w);
			y = (int) Math.round((1 - seen.y) / 2 * h);
			for (int i = 0; i < 4; i++) {
				g.fill(x - i, y - 4 + i, x + i + 1, y - 3 + i, HALO);
				g.fill(x - i, y + 3 - i, x + i + 1, y + 4 - i, HALO);
			}
			g.text(mc.font, text, x - mc.font.width(text) / 2, y - 15, HALO);
			return;
		}
		Vec3 to = body.subtract(mc.player.getEyePosition());
		boolean right = mc.player.getLookAngle().cross(new Vec3(0, 1, 0)).dot(to) > 0;
		x = right ? w - 12 : 12;
		y = h / 2;
		for (int i = 0; i < 5; i++) g.fill(right ? x + 4 - i : x - 4 + i, y - i, right ? x + 5 - i : x - 3 + i, y + i + 1, HALO);
		g.text(mc.font, text, right ? x - 5 - mc.font.width(text) : x + 7, y - 4, HALO);
	}

	private static void line(GuiGraphicsExtractor g, Font font, Component name, String value, int x, int y, float ratio, int color) {
		g.text(font, name, x + 7, y, Sheet.WHITE);
		g.text(font, value, x + WIDTH - 7 - font.width(value), y, Sheet.WHITE);
		g.fill(x + 7, y + 9, x + WIDTH - 7, y + 11, 0xFF22303E);
		g.fill(x + 7, y + 9, x + 7 + Math.round((WIDTH - 14) * ratio), y + 11, color);
	}

	private static Component key(LocalPlayer player) {
		PlayerCaster caster = new PlayerCaster(player);
		for (ActionSlot slot : ActionSlot.values()) {
			if (McuCore.INPUT_ROUTER.resolve(caster, slot).filter(grant -> grant.ability().equals(Astral.ID)).isPresent()) return McuKeyMappings.key(slot).getTranslatedKeyMessage();
		}
		return Component.literal("?");
	}
}
