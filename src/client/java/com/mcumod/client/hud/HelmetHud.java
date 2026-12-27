package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.hud.HudSpace;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.gear.SuitReport;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What is read inside a closed helmet, and, less of it, on the glasses: where one is, what threatens, what is left of
 * the reactor and of the armour. Everything is worked out once a tick; drawing only shows it.
 */
public final class HelmetHud {

	private static final int WIDTH = 124, LINE = 10, RADAR = 24, SIGHT = 32, AROUND = 34;
	private static final int BLUE = 0xFF5FE6FF, AMBER = 0xFFFFB347, RED = 0xFFFF5A4A, DIM = 0xFF9FB0BF, BACK = 0xD0111B26;
	private static final String[] WINDS = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};
	/** Ticks over which the use of the reactor is measured. */
	private static final int TREND = 60;

	private static boolean helmet, glasses;
	private static final List<LivingEntity> THREATS = new ArrayList<>();
	private static LivingEntity target;
	private static double speed;
	private static Vec3 last = Vec3.ZERO;
	private static final float[] CHARGE = new float[TREND];
	private static int ticks;
	private static HudSpace.Area covered;

	private HelmetHud() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(HelmetHud::tick);
		HudElementRegistry.addLast(McuMod.id("helmet_hud"), HelmetHud::extract);
	}

	/** What the panel hides, for others to stay clear of; empty when it is not there. */
	static List<HudSpace.Area> covered() {
		return covered == null ? List.of() : List.of(covered);
	}

	/** For test scenes. */
	public static int threats() {
		return THREATS.size();
	}

	public static LivingEntity target() {
		return target;
	}

	/** Seconds the reactor lasts at this pace, or -1 when it is not being used up. */
	public static int autonomy() {
		if (ticks < TREND) return -1;
		float now = CHARGE[(ticks - 1) % TREND], then = CHARGE[ticks % TREND], used = (then - now) / (TREND - 1);
		return used < 0.02f ? -1 : Math.round(now / used / 20);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		helmet = player != null && !player.isSpectator() && Assistants.helmetClosed(player);
		glasses = player != null && !player.isSpectator() && !helmet && Assistants.glasses(player);
		THREATS.clear();
		target = null;
		if (!helmet && !glasses) {
			ticks = 0;
			return;
		}
		if (mc.isPaused()) return;
		Vec3 at = player.position();
		Entity ride = player.getRootVehicle();
		double moved = at.distanceTo(last);
		last = at;
		speed = moved > 10 ? 0 : Mth.lerp(0.25, speed, moved * 20); // a teleport is not a speed
		if (ride != player && moved < 1e-4) speed = 0;
		CHARGE[ticks++ % TREND] = player.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY);

		THREATS.addAll(player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RADAR), e -> threatens(player, e)));
		THREATS.sort(Comparator.comparingDouble(player::distanceToSqr));
		target = lookedAt(player);
	}

	private static boolean threatens(LocalPlayer player, LivingEntity e) {
		if (!(e instanceof Enemy) || !visible(player, e)) return false;
		return !(e instanceof NeutralMob) || e instanceof Mob mob && mob.isAggressive();
	}

	/** Not what hides from everybody: invisible, or cloaked. */
	private static boolean visible(LocalPlayer player, LivingEntity e) {
		return e.isAlive() && !e.isInvisibleTo(player) && !e.getAttachedOrElse(McuAttachments.STEALTH, false);
	}

	private static LivingEntity lookedAt(LocalPlayer player) {
		Vec3 eye = player.getEyePosition(), to = eye.add(player.getLookAngle().scale(SIGHT));
		HitResult wall = player.level().clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL,
				net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, to, player.getBoundingBox().expandTowards(to.subtract(eye)).inflate(1),
				e -> e instanceof LivingEntity seen && !(e instanceof ArmorStand) && e != player.getVehicle() && visible(player, seen), SIGHT * SIGHT);
		return hit == null ? null : (LivingEntity) hit.getEntity();
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		covered = null;
		if (player == null || !helmet && !glasses || mc.getDebugOverlay().showDebugScreen()) return;
		Font font = mc.font;
		List<SuitReport.Entry> suits = player.getAttachedOrElse(McuAttachments.SUIT_REPORT, SuitReport.NONE).suits();
		int shown = helmet ? 0 : Math.min(3, suits.size());
		boolean reactor = HeroPowers.has(player, HeroProfile.IRON_MAN);
		int height = 6 + LINE * (3 + (reactor ? 1 : 0)) + (helmet ? 40 : LINE * (1 + shown));
		int x = 5, y = 5;
		for (HudSpace.Area map : MinimapBridge.covered()) if (map.left() < x + WIDTH && map.top() < y + height) y = Math.max(y, map.bottom() + 4);
		covered = new HudSpace.Area(x, y, x + WIDTH, y + height);
		Sheet.plate(g, x, y, WIDTH, height, BACK, 5, 0);
		Sheet.frame(g, x, y, WIDTH, height, 0x9033495C, 5, 0);

		int row = y + 5;
		int yaw = Math.floorMod(Math.round(player.getYRot()), 360);
		row = line(g, font, x, row, Component.translatable("hud.mcu.heading." + WINDS[(yaw + 22) / 45 % 8], String.format(Locale.ROOT, "%03d", (yaw + 180) % 360)),
				Component.translatable("hud.mcu.altitude", player.getBlockY()), Sheet.WHITE, Sheet.WHITE);
		row = line(g, font, x, row, Component.literal(clock(player)), Component.translatable("hud.mcu.speed", String.format(Locale.ROOT, "%.0f", speed)), Sheet.INK, Sheet.INK);
		row = line(g, font, x, row, biome(player), weather(player), DIM, DIM);
		if (reactor) {
			float charge = player.getAttachedOrCreate(McuAttachments.RESOURCES).ratio(ResourceType.ARC_ENERGY);
			int left = autonomy();
			Component state = Component.literal(Math.round(charge * 100) + " %" + (left < 0 ? "" : String.format(Locale.ROOT, " · %d:%02d", Math.min(left, 5999) / 60, Math.min(left, 5999) % 60)));
			row = line(g, font, x, row, Component.translatable("hud.mcu.reactor"), state, BLUE, charge < 0.15f ? RED : Sheet.WHITE);
		}
		Component threats = Component.translatable("hud.mcu.threats", THREATS.size());
		int alarm = THREATS.isEmpty() ? DIM : RED;
		if (helmet) {
			armour(g, font, player, x + 7, row + 3);
			g.text(font, threats, x + 42, row + 4, alarm);
			if (!THREATS.isEmpty()) g.text(font, Component.translatable("hud.mcu.nearest", (int) THREATS.getFirst().distanceTo(player)), x + 42, row + 14, Sheet.INK);
			around(g, player, delta.getGameTimeDeltaPartialTick(false));
		} else {
			row = line(g, font, x, row, threats, Component.empty(), alarm, alarm);
			for (int i = 0; i < shown; i++) row = suit(g, font, player, suits.get(i), x, row);
		}
		if (target != null) target(g, font, target);
	}

	private static int line(GuiGraphicsExtractor g, Font font, int x, int y, Component left, Component right, int one, int two) {
		int w = font.width(right), room = WIDTH - 12 - w - (w == 0 ? 0 : 4);
		if (font.width(left) > room) left = Component.literal(font.plainSubstrByWidth(left.getString(), room - font.width("…")) + "…");
		g.text(font, left, x + 6, y, one);
		g.text(font, right, x + WIDTH - 6 - w, y, two);
		return y + LINE;
	}

	private static String clock(LocalPlayer player) {
		long time = Math.floorMod(player.level().getDefaultClockTime() + 6000, 24000L);
		return String.format(Locale.ROOT, "%02d:%02d", time / 1000, time % 1000 * 60 / 1000);
	}

	private static Component biome(LocalPlayer player) {
		return player.level().getBiome(player.blockPosition()).unwrapKey()
				.map(key -> (Component) Component.translatable(key.identifier().toLanguageKey("biome"))).orElse(Component.empty());
	}

	private static Component weather(LocalPlayer player) {
		if (!player.level().dimensionType().hasSkyLight()) return Component.empty();
		return Component.translatable("hud.mcu.weather." + (player.level().isThundering() ? "storm" : player.level().isRaining() ? "rain" : "clear"));
	}

	/** Where it is, and what is left of its worst piece. */
	private static int suit(GuiGraphicsExtractor g, Font font, LocalPlayer player, SuitReport.Entry suit, int x, int y) {
		BlockPos at = suit.at();
		Component where = suit.place() == SuitReport.Place.CARRIED ? Component.empty()
				: Component.translatable("hud.mcu.suit_away", (int) Math.sqrt(at.distSqr(player.blockPosition())));
		return line(g, font, x, y, Component.translatable("suit.mcu." + suit.suit()).append(" ").append(where), Component.literal(suit.state() + " %"), Sheet.INK, colour(suit.state() / 100f));
	}

	/** Blue when whole, then amber, then red. */
	static int colour(float state) {
		return state > 0.5f ? mix(AMBER, BLUE, (state - 0.5f) * 2) : mix(RED, AMBER, state * 2);
	}

	private static int mix(int from, int to, float t) {
		int c = 0xFF;
		for (int shift = 16; shift >= 0; shift -= 8) c = c << 8 | Math.round(Mth.lerp(Mth.clamp(t, 0, 1), from >> shift & 0xFF, to >> shift & 0xFF));
		return c;
	}

	/** A small figure: helmet, chest with its arms, legs, boots. What is not worn is only outlined. */
	private static void armour(GuiGraphicsExtractor g, Font font, LocalPlayer player, int x, int y) {
		int[][] helmet = {{10, 0, 7, 6}}, chest = {{8, 7, 11, 10}, {4, 7, 3, 11}, {20, 7, 3, 11}}, legs = {{8, 18, 5, 8}, {14, 18, 5, 8}}, boots = {{7, 27, 6, 4}, {14, 27, 6, 4}};
		int[][][] parts = new int[SuitPiece.values().length][][];
		parts[SuitPiece.HELMET.ordinal()] = helmet;
		parts[SuitPiece.CHEST.ordinal()] = chest;
		parts[SuitPiece.LEGS.ordinal()] = legs;
		parts[SuitPiece.BOOTS.ordinal()] = boots;
		int worst = 101;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			int state = worn.isEmpty() ? 0 : SuitReport.state(worn);
			if (!worn.isEmpty()) worst = Math.min(worst, state);
			for (int[] r : parts[piece.ordinal()]) {
				if (worn.isEmpty()) g.outline(x + r[0], y + r[1], r[2], r[3], Sheet.EDGE);
				else g.fill(x + r[0], y + r[1], x + r[0] + r[2], y + r[1] + r[3], colour(state / 100f));
			}
		}
		if (worst <= 100) g.text(font, Component.translatable("hud.mcu.armour", worst), x + 35, y + 21, colour(worst / 100f));
	}

	/** Around the crosshair, the side from which come those that one does not see. */
	private static void around(GuiGraphicsExtractor g, LocalPlayer player, float partial) {
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, drawn = 0;
		for (LivingEntity threat : THREATS) {
			Vec3 to = threat.getPosition(partial).subtract(player.getPosition(partial));
			float side = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - player.getViewYRot(partial));
			if (Math.abs(side) < 45) continue;
			if (++drawn > 6) return;
			double a = Math.toRadians(side);
			int x = cx + (int) Math.round(Math.sin(a) * AROUND), y = cy - (int) Math.round(Math.cos(a) * AROUND);
			int colour = threat.distanceTo(player) < 8 ? RED : AMBER;
			g.fill(x - 1, y - 2, x + 2, y + 3, colour);
			g.fill(x - 2, y - 1, x + 3, y + 2, colour);
		}
	}

	private static void target(GuiGraphicsExtractor g, Font font, LivingEntity who) {
		Component name = who.getDisplayName();
		float health = Mth.clamp(who.getHealth() / who.getMaxHealth(), 0, 1);
		String life = Mth.ceil(who.getHealth()) + " / " + Mth.ceil(who.getMaxHealth());
		int w = Math.max(50, Math.max(font.width(name), font.width(life)));
		int x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 - AROUND - 32; // over the marks around the crosshair: the assistant speaks underneath
		g.fill(x - 3, y - 3, x + w + 3, y + 23, BACK);
		g.text(font, name, x + (w - font.width(name)) / 2, y, who instanceof Enemy ? RED : who instanceof Player ? BLUE : Sheet.WHITE);
		g.fill(x, y + 10, x + w, y + 12, 0xFF22303E);
		g.fill(x, y + 10, x + Math.round(w * health), y + 12, colour(health));
		g.text(font, life, x + (w - font.width(life)) / 2, y + 14, Sheet.INK);
	}
}
