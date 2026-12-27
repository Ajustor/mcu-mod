package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.hud.HudSpace;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.story.StoryProgress;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The reminder: what to do next and which way, small, on the left edge at mid height: the corners and the bottom belong to helmets and gauges. The journal hides it, for good if one likes. */
public final class StoryHud {

	/** What there is to do now, and where, as far as is known. */
	public record Next(Story.Entry entry, int goal, StoryProgress.Place place) {

		public Component text(StoryProgress progress, Story story) {
			Component text = Component.translatable(entry.goalKey(goal));
			int count = entry.mission().goals().get(goal).count();
			return count > 1 ? Component.translatable("hud.mcu.story_count", text, story.count(progress, entry, goal), count) : text;
		}
	}

	private static final int WIDTH = 110, MARGIN = 4;

	private StoryHud() {
	}

	public static void register() {
		HudElementRegistry.addLast(McuMod.id("story"), StoryHud::extract);
	}

	/** Null when there is nothing left to do. */
	public static Next next(LocalPlayer player) {
		Story story = Stories.of(player.registryAccess());
		StoryProgress progress = Stories.progress(player);
		for (Story.Entry entry : story.open(progress)) {
			int goal = story.current(progress, entry);
			if (goal >= 0) return new Next(entry, goal, progress.places().get(entry.place(goal)));
		}
		return null;
	}

	/** Blocks from here to there, or a word when it is in another world or not known yet. */
	public static Component distance(LocalPlayer player, Next next) {
		StoryProgress.Place at = next.place();
		if (at == null) return Component.translatable(next.entry().place(next.goal()).isEmpty() ? "hud.mcu.story_anywhere" : "hud.mcu.story_unknown");
		if (!here(player, at)) return Component.translatable("hud.mcu.story_elsewhere");
		return Component.translatable("hud.mcu.story_away", Math.round(Math.hypot(at.x() + 0.5 - player.getX(), at.z() + 0.5 - player.getZ())));
	}

	public static boolean here(LocalPlayer player, StoryProgress.Place at) {
		return player.level().dimension().identifier().toString().equals(at.world());
	}

	/** Clockwise from where one looks, in radians. */
	public static float bearing(LocalPlayer player, StoryProgress.Place at) {
		double yaw = Math.atan2(-(at.x() + 0.5 - player.getX()), at.z() + 0.5 - player.getZ());
		return (float) Mth.wrapDegrees(Math.toDegrees(yaw) - player.getYRot()) * Mth.DEG_TO_RAD;
	}

	/** Pointing up at 0. */
	public static void arrow(GuiGraphicsExtractor g, float x, float y, float angle, int colour) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().rotate(angle);
		// A long triangle, notched at its foot: readable at any angle, which thin shafts are not.
		for (int i = 0; i < 9; i++) {
			int half = i / 2, notch = Math.max(0, i - 6);
			if (notch == 0) g.fill(-half, i - 5, half + 1, i - 4, colour);
			else {
				g.fill(-half, i - 5, 1 - notch, i - 4, colour);
				g.fill(notch, i - 5, half + 1, i - 4, colour);
			}
		}
		g.pose().popMatrix();
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.isSpectator() || mc.gui.screen() != null) return;
		StoryProgress progress = Stories.progress(player);
		if (progress.quiet()) return;
		Next next = next(player);
		if (next == null) return;
		Font font = mc.font;
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(next.text(progress, Stories.of(player.registryAccess())), WIDTH - 26);
		List<net.minecraft.util.FormattedCharSequence> way = font.split(distance(player, next), WIDTH - 12);
		int h = 9 + (lines.size() + way.size()) * 10, x = 0, y = top(g.guiHeight(), h);
		Sheet.plate(g, x, y, WIDTH, h, HelmetHud.on() ? 0x60081824 : 0xB0111B26, 6, 0);
		g.fill(x, y, x + 2, y + h, HelmetHud.on() ? 0xC05FE6FF : Sheet.EDGE);
		int line = y + 4;
		for (var row : lines) {
			g.text(font, row, x + 7, line, Sheet.INK, false);
			line += 10;
		}
		for (var row : way) {
			g.text(font, row, x + 7, line + 1, HelmetHud.on() ? 0xFFAEEFFF : Sheet.SOFT, false);
			line += 10;
		}
		if (next.place() != null && here(player, next.place())) arrow(g, x + WIDTH - 11, y + h / 2f, bearing(player, next.place()), Sheet.WHITE);
	}

	/** In the middle of the left edge, or just under a map that is there already. */
	private static int top(int screen, int h) {
		int y = (screen - h) / 2;
		for (HudSpace.Area area : java.util.stream.Stream.concat(MinimapBridge.covered().stream(), HelmetHud.covered().stream()).toList()) {
			if (area.left() < WIDTH && area.top() < y + h && area.bottom() > y && area.bottom() + MARGIN + h < screen) y = area.bottom() + MARGIN;
		}
		return y;
	}
}
