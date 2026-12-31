package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.ContractSums;
import com.mcumod.client.gui.ContractsPage;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.hud.HudSpace;
import com.mcumod.phases.contract.Contract;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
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

/** The reminder: what to do next and which way, small, on the left edge at mid height: the corners and the bottom belong to helmets and gauges. The journal hides it, for good if one likes. A contract takes the place of the missions there. */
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
		return distance(player, at);
	}

	public static Component distance(LocalPlayer player, StoryProgress.Place at) {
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

	/** What the reminder says. @param under the way there, or how to answer @param place where to, if that is known @param edge 0 for the plain one */
	public record Note(Component text, Component under, StoryProgress.Place place, int edge) {
	}

	/** What there is to do in a contract, how far one is included. */
	public static Component task(ContractView.Current contract) {
		return Component.translatable(contract.task(), contract.count(), contract.total());
	}

	public static StoryProgress.Place place(ContractView.Current contract) {
		return new StoryProgress.Place(Goal.OVERWORLD, contract.goal().getX(), contract.goal().getZ());
	}

	/** Where one has to go now, as told by the reminder: null when nobody knows, or wants to be told. */
	public static StoryProgress.Place place(LocalPlayer player) {
		Note note = note(player);
		return note == null ? null : note.place();
	}

	/** A contract was asked for: it goes before the missions, and is told even to those who hide them. Null when there is nothing to say. */
	public static Note note(LocalPlayer player) {
		ContractView view = Contracts.view(player);
		if (view.current().isPresent()) {
			ContractView.Current contract = view.current().get();
			StoryProgress.Place at = place(contract);
			return new Note(task(contract), distance(player, at), at, ContractsPage.accent(player, contract.contract(), contract.rival()));
		}
		if (view.invitation().isPresent()) {
			ContractView.Invitation one = view.invitation().get();
			Contract contract = one.rival() ? Contracts.get(player.registryAccess(), one.contract()) : null;
			return new Note(contract != null ? Component.translatable("hud.mcu.contract_called." + contract.kind().id()) : Component.translatable("hud.mcu.contract_asked", one.from()), Component.translatable("hud.mcu.contract_answer",
					McuKeyMappings.journalKey().getTranslatedKeyMessage(), ContractSums.seconds(one.until(), player.level().getGameTime())), null, ContractsPage.accent(player, one.contract(), one.rival()));
		}
		StoryProgress progress = Stories.progress(player);
		Next next = progress.quiet() ? null : next(player);
		return next == null ? null : new Note(next.text(progress, Stories.of(player.registryAccess())), distance(player, next), next.place(), 0);
	}

	/** On a sheet: how far it is, with an arrow and the exact place when it is in this world. */
	public static void way(GuiGraphicsExtractor g, Font font, LocalPlayer player, StoryProgress.Place at, Component distance, int x, int y) {
		boolean near = at != null && here(player, at);
		if (near) arrow(g, x + 6, y + 7, bearing(player, at), Sheet.WHITE);
		g.text(font, distance, x + (near ? 18 : 0), y, Sheet.INK, false);
		if (near) g.text(font, Component.translatable("hud.mcu.story_at", at.x(), at.z()), x + 18, y + 10, Sheet.SOFT, false);
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.isSpectator() || mc.gui.screen() != null) return;
		Note note = note(player);
		if (note == null) return;
		Font font = mc.font;
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(note.text(), WIDTH - 26);
		List<net.minecraft.util.FormattedCharSequence> way = font.split(note.under(), WIDTH - 12);
		int h = 9 + (lines.size() + way.size()) * 10, x = 0, y = top(g.guiHeight(), h);
		Sheet.plate(g, x, y, WIDTH, h, HelmetHud.on() ? 0x60081824 : 0xB0111B26, 6, 0);
		g.fill(x, y, x + 2, y + h, note.edge() != 0 ? note.edge() : HelmetHud.on() ? 0xC05FE6FF : Sheet.EDGE);
		int line = y + 4;
		for (var row : lines) {
			g.text(font, row, x + 7, line, Sheet.INK, false);
			line += 10;
		}
		for (var row : way) {
			g.text(font, row, x + 7, line + 1, HelmetHud.on() ? 0xFFAEEFFF : Sheet.SOFT, false);
			line += 10;
		}
		if (note.place() != null && here(player, note.place())) arrow(g, x + WIDTH - 11, y + h / 2f, bearing(player, note.place()), Sheet.WHITE);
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
