package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.hud.HudSpace;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.stark.ward.Lent;
import com.mcumod.phases.story.StoryProgress;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Inside a closed helmet: light drawn on the visor, nothing solid. A ring around the crosshair is the compass, what is on
 * it lies in that direction; the reactor is on its left and the armour on its right; what is looked at is framed where it stands.
 */
final class HelmetDisplay {

	private static final int BLUE = 0x5FE6FF, AMBER = 0xFFB347, RED = 0xFF5A4A, WHITE = 0xF2FDFF, PALE = 0xAEEFFF;
	/** Behind words, for them to be read on any sky. */
	private static final int SHADE = 0x081824;
	/** Bearings between which the ring is drawn: open at the bottom, where one is spoken to. */
	private static final int OPEN = 125;
	/** Of the gauges on both sides, from their foot to their top. */
	private static final int FOOT = 122, TOP = 58, STEPS = 22;
	private static final int LADDER = 22;
	private static final String[] WINDS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
	private static final Identifier RING = McuMod.id("textures/gui/helmet/ring.png"), LEFT = McuMod.id("textures/gui/helmet/visor_left.png"),
			RIGHT = McuMod.id("textures/gui/helmet/visor_right.png");

	private final GuiGraphicsExtractor g;
	private final Minecraft mc = Minecraft.getInstance();
	private final Font font = mc.font;
	private final LocalPlayer player = mc.player;
	private final int width, height, cx, cy, radius, pixels;
	/** From nothing to all of it, while it lights up. */
	private final float light;
	private final float partial;

	HelmetDisplay(GuiGraphicsExtractor g, float light, float partial) {
		this.g = g;
		this.light = light;
		this.partial = partial;
		width = g.guiWidth();
		height = g.guiHeight();
		cx = width / 2;
		cy = height / 2;
		radius = Math.round(Mth.clamp(height * 0.29f, 56, 122) * (0.8f + 0.2f * light));
		pixels = Math.max(1, mc.getWindow().getGuiScale());
	}

	/** Returns what its corner takes. */
	HudSpace.Area draw(List<LivingEntity> threats, List<LivingEntity> seen, LivingEntity target, float locked, StoryProgress.Place next, double speed, int autonomy) {
		int side = height * 2 / 5;
		blit(LEFT, 0, 0, side, height, 0.5f);
		blit(RIGHT, width - side, 0, side, height, 0.5f);
		blit(RING, cx - radius * 128 / 100, cy - radius * 128 / 100, radius * 256 / 100, radius * 256 / 100, 0.75f);
		compass(next);
		boolean air = player.getAbilities().flying || player.isFallFlying() || player.getVehicle() != null && !player.getVehicle().onGround();
		if (air) horizon();
		instruments(speed, air);
		if (HeroPowers.has(player, HeroProfile.IRON_MAN) || Lent.wears(player)) reactor(autonomy);
		armour();
		threats(threats, seen, target);
		if (target != null) target(target, locked);
		return corner();
	}

	// ------------------------------------------------------------------------------------------------ the ring

	private void compass(StoryProgress.Place next) {
		float yaw = player.getViewYRot(partial) + 180;
		for (int a = 0; a < 360; a += 5) {
			float at = Mth.wrapDegrees(a - yaw);
			float fade = Mth.clamp((OPEN - Math.abs(at)) / 25f, 0, 1);
			if (fade <= 0) continue;
			boolean wind = a % 45 == 0, main = a % 90 == 0;
			tick(at, radius - (wind ? 5 : a % 15 == 0 ? 3 : 2), radius, wind ? 2 : 1, colour(wind ? WHITE : BLUE, (wind ? 0.95f : 0.55f) * fade));
			if (wind && Math.abs(at) > 14) {
				String name = Component.translatable("hud.mcu.heading." + WINDS[a / 45], "").getString().replace("°", "").trim();
				label(name, x(at, radius - 12), y(at, radius - 12) - 4, 0, colour(main ? WHITE : PALE, (main ? 1f : 0.8f) * fade));
			}
		}
		int heading = Math.floorMod(Math.round(yaw), 360);
		label(Component.translatable("hud.mcu.heading." + WINDS[(heading + 22) / 45 % 8], String.format(Locale.ROOT, "%03d", heading)).getString(), cx, cy - radius - 21, 0, colour(WHITE, 1));
		pointer(0, radius - 7, colour(WHITE, 1));
		if (next != null && StoryHud.here(player, next)) {
			float at = StoryHud.bearing(player, next) * Mth.RAD_TO_DEG;
			diamond(x(at, radius + 5), Math.min(y(at, radius + 5), cy + low()), colour(WHITE, 1));
		}
	}

	/** How far down the marks of the ring may go. */
	private int low() {
		return Math.round(radius * 0.62f);
	}

	private void threats(List<LivingEntity> threats, List<LivingEntity> seen, LivingEntity target) {
		int marks = 0;
		for (LivingEntity threat : threats) {
			if (++marks > 12) break;
			Vec3 to = threat.getPosition(partial).subtract(player.getPosition(partial));
			float at = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - player.getViewYRot(partial));
			int colour = colour(threat.distanceTo(player) < 8 ? RED : AMBER, 1);
			StoryHud.arrow(g, x(at, radius + 5), Math.min(y(at, radius + 5), cy + low()), at * Mth.DEG_TO_RAD, colour);
		}
		int heads = 0;
		for (LivingEntity threat : seen) {
			if (threat == target) continue;
			Vec3 on = screen(threat.getPosition(partial).add(0, threat.getBbHeight() + 0.45, 0));
			if (on == null || ++heads > 8) continue;
			StoryHud.arrow(g, (float) on.x, (float) on.y, Mth.PI, colour(RED, 0.9f));
		}
		if (threats.isEmpty()) return;
		int x = x(FOOT, radius + 13), y = y(FOOT, radius + 13);
		note(Component.translatable("hud.mcu.threats", threats.size()).getString(), x, y - 4, 1, colour(RED, 1));
		note(Component.translatable("hud.mcu.nearest", (int) threats.getFirst().distanceTo(player)).getString(), x, y + 6, 1, colour(WHITE, 0.9f));
	}

	// ------------------------------------------------------------------------------------------------ gauges

	private void reactor(int autonomy) {
		ResourcePool pool = PlayerCaster.resources(player);
		float charge = pool.ratio(ResourceType.ARC_ENERGY), heat = pool.isEnabled(ResourceType.OVERHEAT) ? pool.ratio(ResourceType.OVERHEAT) : 0;
		int colour = charge < 0.15f ? RED : BLUE;
		gauge(-1, radius + 6, 5, charge, colour);
		if (heat > 0.01f) gauge(-1, radius + 13, 2, heat, heat > 0.8f ? RED : AMBER);
		int x = x(-TOP, radius + 13), y = y(-TOP, radius + 13);
		note(HelmetHud.percent(charge) + " %", x, y, -1, colour(charge < 0.15f ? RED : WHITE, 1));
		note(Component.translatable("hud.mcu.reactor").getString(), x, y - 10, -1, colour(PALE, 1));
		if (autonomy >= 0) note(String.format(Locale.ROOT, "%d:%02d", Math.min(autonomy, 5999) / 60, Math.min(autonomy, 5999) % 60), x, y + 10, -1, colour(PALE, 1));
	}

	/** The worst piece on the gauge; each one on a small figure. What is not worn is only outlined. */
	private void armour() {
		int[][][] parts = new int[SuitPiece.values().length][][];
		parts[SuitPiece.HELMET.ordinal()] = new int[][]{{8, 0, 7, 6}};
		parts[SuitPiece.CHEST.ordinal()] = new int[][]{{6, 7, 11, 10}, {2, 7, 3, 11}, {18, 7, 3, 11}};
		parts[SuitPiece.LEGS.ordinal()] = new int[][]{{6, 18, 5, 8}, {12, 18, 5, 8}};
		parts[SuitPiece.BOOTS.ordinal()] = new int[][]{{5, 27, 6, 4}, {12, 27, 6, 4}};
		int worst = 100, x = cx + radius + 17, y = cy - 15;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			int state = worn.isEmpty() ? 0 : SuitReport.state(worn);
			if (!worn.isEmpty()) worst = Math.min(worst, state);
			int whole = HelmetHud.colour(state / 100f);
			for (int[] r : parts[piece.ordinal()]) {
				if (!worn.isEmpty()) g.fill(x + r[0], y + r[1], x + r[0] + r[2], y + r[1] + r[3], colour(whole, 0.45f));
				g.outline(x + r[0], y + r[1], r[2], r[3], worn.isEmpty() ? colour(BLUE, 0.35f) : colour(whole, 1));
			}
		}
		int colour = HelmetHud.colour(worst / 100f);
		gauge(1, radius + 6, 5, worst / 100f, colour);
		note(Component.translatable("hud.mcu.armour", worst).getString(), x(TOP, radius + 13), y(TOP, radius + 13) - 5, 1, colour(colour, 1));
	}

	/** Marks along the ring, filled from the bottom; {@code side} -1 on the left, 1 on the right. */
	private void gauge(int side, int from, int thick, float full, int colour) {
		int wide = Math.max(1, Math.round(from * Mth.DEG_TO_RAD * (FOOT - TOP) / STEPS * 0.62f * pixels));
		for (int i = 0; i < STEPS; i++) {
			float at = Mth.lerp((i + 0.5f) / STEPS, FOOT, TOP), part = Mth.clamp(full * STEPS - i, 0, 1);
			tick(side * at, from, from + thick, wide, colour(colour, 0.18f + 0.77f * part));
		}
	}

	// ------------------------------------------------------------------------------------------------ flying

	/** Speed and height at the foot of the ring, on the left; in the air, a ladder that runs for each, speed on the left. */
	private void instruments(double speed, boolean air) {
		int off = radius - 24, x = x(-FOOT, radius + 13), y = y(-FOOT, radius + 13);
		String fast = Component.translatable("hud.mcu.speed", String.format(Locale.ROOT, "%.0f", speed)).getString();
		double high = Space.altitude(player.level(), Mth.lerp(partial, player.yo, player.getY()));
		String at = Component.translatable("hud.mcu.altitude", Mth.floor(high)).getString();
		note(fast, x, y - 4, -1, colour(WHITE, 1));
		note(at, x, y + 6, -1, colour(PALE, 1));
		if (!air) return;
		ladder(cx - off, -1, speed, 2.5f, 2);
		ladder(cx + off, 1, high, 2.5f, 2);
	}

	private void ladder(int x, int side, double value, float unit, int step) {
		line(x, cy - LADDER, x, cy + LADDER, colour(BLUE, 0.7f));
		int first = Mth.ceil((value - LADDER / unit) / step);
		for (int i = first; i * step <= value + LADDER / unit; i++) {
			float y = cy - (float) ((i * step - value) * unit);
			line(x, y, x + side * (i % 5 == 0 ? 6 : 3), y, colour(BLUE, 0.85f));
		}
	}

	/** Level lines, every twenty degrees, where they really are. */
	private void horizon() {
		float yaw = player.getViewYRot(partial);
		Vec3 eye = camera().position();
		for (int up = -60; up <= 60; up += 20) {
			Vec3 on = screen(eye.add(Vec3.directionFromRotation(-up, yaw).scale(50)));
			if (on == null || Math.abs(on.y - cy) > radius * 0.6f) continue;
			float y = (float) on.y, in = radius * (up == 0 ? 0.2f : 0.26f), out = radius * (up == 0 ? 0.5f : 0.4f);
			int colour = colour(BLUE, up == 0 ? 0.9f : 0.5f);
			for (int side = -1; side <= 1; side += 2) {
				line(cx + side * in, y, cx + side * out, y, colour);
				if (up != 0) line(cx + side * out, y, cx + side * out, y + (up > 0 ? 3 : -3), colour);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ what is looked at

	/** Four corners that close in on it, and a line to what is known of it. */
	private void target(LivingEntity who, float locked) {
		AABB box = who.getBoundingBox().move(who.getPosition(partial).subtract(who.position()));
		box = box.setMaxY(box.maxY + 0.09 * box.getYsize()); // heads stand out of it
		double left = width, top = height, right = 0, bottom = 0;
		for (int i = 0; i < 8; i++) {
			Vec3 on = screen(new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
			if (on == null) continue;
			left = Math.min(left, on.x);
			right = Math.max(right, on.x);
			top = Math.min(top, on.y);
			bottom = Math.max(bottom, on.y);
		}
		float wide = radius * 0.85f, room = 3 + 14 * (1 - locked);
		// So near that it is all one sees: around the middle of the screen, then.
		float l = (float) Math.max(left - room, cx - wide), r = (float) Math.min(right + room, cx + wide);
		float t = (float) Math.max(top - room, cy - wide), b = (float) Math.min(bottom + room, cy + wide);
		if (r - l < 6 || b - t < 6) return;
		int colour = who instanceof Enemy ? RED : who instanceof Player ? BLUE : WHITE, c = colour(colour, 0.35f + 0.65f * locked);
		float arm = Math.min(7, Math.min(r - l, b - t) / 3);
		for (int i = 0; i < 4; i++) {
			float x = (i & 1) == 0 ? l : r, y = (i & 2) == 0 ? t : b, dx = (i & 1) == 0 ? arm : -arm, dy = (i & 2) == 0 ? arm : -arm;
			line(x, y, x + dx, y, c);
			line(x, y, x, y + dy, c);
		}
		if (locked < 1) return;
		String name = who.getDisplayName().getString(), life = Mth.ceil(who.getHealth()) + " / " + Mth.ceil(who.getMaxHealth());
		String away = Component.translatable("hud.mcu.suit_away", (int) who.distanceTo(player)).getString();
		int w = Math.max(48, Math.max(font.width(name), font.width(life) + font.width(away) + 8));
		int x = Math.min(Math.round(r) + 12, width - w - 44), y = Math.max(Math.round(t) - 14, 4);
		g.fill(x - 2, y - 2, x + w + 2, y + 25, colour(SHADE, 0.4f));
		line(r, t, x - 2, y + 10, c);
		line(x - 2, y + 10, x + w, y + 10, c);
		label(name, x, y, 1, colour(colour, 1));
		float health = Mth.clamp(who.getHealth() / who.getMaxHealth(), 0, 1);
		g.fill(x, y + 12, x + w, y + 14, colour(BLUE, 0.2f));
		g.fill(x, y + 12, x + Math.round(w * health), y + 14, colour(HelmetHud.colour(health), 1));
		label(life, x, y + 16, 1, colour(WHITE, 0.95f));
		label(away, x + w, y + 16, -1, colour(BLUE, 0.95f));
	}

	// ------------------------------------------------------------------------------------------------ the corner

	/** Time, sky and place, under a line that follows the edge of the visor. */
	private HudSpace.Area corner() {
		String first = HelmetHud.clock(player) + "  " + HelmetHud.weather(player).getString(), second = HelmetHud.biome(player).getString();
		int w = Math.max(70, Math.max(font.width(first), font.width(second)) + 4), x = height / 8, y = 8; // clear of the edge of the visor
		for (HudSpace.Area map : MinimapBridge.covered()) if (map.left() < x + w && map.top() < y + 30) y = Math.max(y, map.bottom() + 4);
		note(first, x, y, 1, colour(WHITE, 1));
		note(second, x, y + 10, 1, colour(PALE, 1));
		line(x, y + 21, x + w, y + 21, colour(BLUE, 0.7f));
		line(x + w, y + 21, x + w + 8, y + 13, colour(BLUE, 0.7f));
		return new HudSpace.Area(x - 2, y - 2, x + w + 10, y + 24);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private int colour(int rgb, float alpha) {
		return Math.max(5, Math.round(255 * Mth.clamp(alpha * light, 0, 1))) << 24 | rgb & 0xFFFFFF;
	}

	private float x(float bearing, float r) {
		return cx + Mth.sin(bearing * Mth.DEG_TO_RAD) * r;
	}

	private float y(float bearing, float r) {
		return cy - Mth.cos(bearing * Mth.DEG_TO_RAD) * r;
	}

	private int x(int bearing, int r) {
		return Math.round(x((float) bearing, (float) r));
	}

	private int y(int bearing, int r) {
		return Math.round(y((float) bearing, (float) r));
	}

	/** From one radius to another, {@code wide} in pixels of the screen. */
	private void tick(float bearing, int from, int to, int wide, int colour) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate(bearing * Mth.DEG_TO_RAD);
		g.pose().scale(1f / pixels);
		g.fill(-wide / 2, -to * pixels, wide - wide / 2, -from * pixels, colour);
		g.pose().popMatrix();
	}

	/** Thin whatever the size of the interface: a pixel, two from the third size on. */
	private void line(float x0, float y0, float x1, float y1, int colour) {
		int thick = pixels >= 3 ? 2 : 1;
		float long_ = Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0)) * pixels;
		if (x0 == x1 || y0 == y1) { // corners meet to the pixel
			g.pose().pushMatrix();
			g.pose().scale(1f / pixels);
			int half = thick / 2, l = Math.round(Math.min(x0, x1) * pixels) - half, t = Math.round(Math.min(y0, y1) * pixels) - half;
			g.fill(l, t, Math.round(Math.max(x0, x1) * pixels) - half + thick, Math.round(Math.max(y0, y1) * pixels) - half + thick, colour);
			g.pose().popMatrix();
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(Math.round(x0 * pixels) / (float) pixels, Math.round(y0 * pixels) / (float) pixels);
		g.pose().rotate((float) Math.atan2(y1 - y0, x1 - x0));
		g.pose().scale(1f / pixels);
		g.fill(0, 0, Math.max(1, Math.round(long_)), thick, colour);
		g.pose().popMatrix();
	}

	private void pointer(float bearing, float r, int colour) {
		StoryHud.arrow(g, x(bearing, r), y(bearing, r), 0, colour);
	}

	private void diamond(float x, float y, int colour) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().rotate(Mth.PI / 4);
		g.fill(-3, -3, 3, 3, colour);
		g.pose().popMatrix();
	}

	/** {@code side}: 1 starts there, -1 ends there, 0 is centred. */
	private void label(String text, float x, float y, int side, int colour) {
		int w = font.width(text);
		g.text(font, text, Math.round(side > 0 ? x : side < 0 ? x - w : x - w / 2f), Math.round(y), colour);
	}

	/** The same, on a light shade. */
	private void note(String text, int x, int y, int side, int colour) {
		int w = font.width(text), from = side > 0 ? x : x - w;
		g.fill(from - 2, y - 1, from + w + 1, y + 9, colour(SHADE, 0.35f));
		label(text, x, y, side, colour);
	}

	private void blit(Identifier texture, int x, int y, int w, int h, float alpha) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, 1, 1, 1, 1, colour(BLUE, alpha));
	}

	private Camera camera() {
		return mc.gameRenderer.mainCamera();
	}

	/** Where that is on the screen; null behind. */
	private Vec3 screen(Vec3 at) {
		var ahead = camera().forwardVector();
		Vec3 to = at.subtract(camera().position());
		if (to.x * ahead.x() + to.y * ahead.y() + to.z * ahead.z() < 0.1) return null;
		Vec3 on = mc.gameRenderer.projectPointToScreen(at);
		return new Vec3((on.x + 1) / 2 * width, (1 - on.y) / 2 * height, 0);
	}
}
