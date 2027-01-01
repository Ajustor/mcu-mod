package com.mcumod.client.gui;

import com.mcumod.client.render.SynthezoidRenderer;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.synth.SynthBodies;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The other bodies of whoever is in a synthetic one: where they stand, how whole they are, and into which to go. Vision also picks his colours here. */
public class BodiesScreen extends Screen {

	private static final int WIDTH = 300, ROW = 24, SHOWN = 5;

	private final List<SynthBodies.Row> rows;
	private int first;

	public BodiesScreen(List<SynthBodies.Row> rows) {
		super(Component.translatable("screen.mcu.bodies"));
		this.rows = rows;
	}

	public List<SynthBodies.Row> rows() {
		return rows;
	}

	private boolean vision() {
		return minecraft.player != null && SyntheticBody.of(minecraft.player) == SyntheticBody.VISION;
	}

	private int accent() {
		return 0xFF000000 | (vision() ? SynthezoidRenderer.MIND : SynthezoidRenderer.RED);
	}

	private int lines() {
		return Math.clamp(rows.size(), 1, SHOWN);
	}

	private int tall() {
		return 32 + lines() * ROW + (vision() ? 42 : 8);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - tall()) / 2;
	}

	@Override
	protected void init() {
		for (int i = 0; i < lines() && first + i < rows.size(); i++) {
			SynthBodies.Row row = rows.get(first + i);
			addRenderableWidget(new Sheet.Press(left() + WIDTH - 66, top() + 30 + i * ROW, 56, 18, Component.translatable("screen.mcu.bodies_go"), accent(), b -> {
				ClientPlayNetworking.send(new SynthBodies.Go(row.id()));
				onClose();
			}));
		}
		if (!vision()) return;
		int worn = SynthBodies.look(minecraft.player);
		for (int i = 0; i < SynthBodies.LOOKS; i++) {
			int look = i;
			addRenderableWidget(new Sheet.Press(left() + 10 + i * 95, top() + tall() - 26, 90, 18, Component.translatable("screen.mcu.look." + i), i == worn ? accent() : 0, b -> {
				ClientPlayNetworking.send(new SynthBodies.Dress(look));
				onClose();
			}));
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		int to = Math.clamp(first - (int) Math.signum(dy), 0, Math.max(0, rows.size() - SHOWN));
		if (to != first) {
			first = to;
			rebuildWidgets();
		}
		return true;
	}

	private static Component name(SynthBodies.Row row) {
		return row.name().isEmpty() ? Component.translatable(row.stoneless() ? "screen.mcu.bodies_bare" : "entity.mcu.synthezoid." + row.kind()) : Component.literal(row.name());
	}

	/** Near: how far. In another world: which, by its name as far as the game knows it. */
	private static Component place(SynthBodies.Row row) {
		String where = row.pos().getX() + " " + row.pos().getY() + " " + row.pos().getZ();
		return row.away() >= 0 ? Component.translatable("screen.mcu.bodies_near", row.away(), where) : Component.translatable("screen.mcu.bodies_far", Identifier.parse(row.world()).getPath().replace('_', ' '), where);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, tall());
		Sheet.title(g, font, title, x + 10, y + 7, WIDTH - 40, accent());
		if (rows.isEmpty()) Sheet.paragraph(g, font, Component.translatable("screen.mcu.bodies_none"), x + 12, y + 32, WIDTH - 24, ROW, Sheet.SOFT);
		for (int i = 0; i < lines() && first + i < rows.size(); i++) {
			SynthBodies.Row row = rows.get(first + i);
			int line = y + 30 + i * ROW;
			g.text(font, Sheet.fit(font, name(row), WIDTH - 130), x + 12, line, Sheet.WHITE);
			g.text(font, Sheet.fit(font, place(row), WIDTH - 90), x + 12, line + 10, Sheet.SOFT);
			String whole = row.health() + "%";
			g.text(font, whole, x + WIDTH - 74 - font.width(whole), line, row.health() < 50 ? Sheet.REFUSED : Sheet.INK);
		}
		if (rows.size() > SHOWN) g.text(font, first + 1 + "-" + Math.min(rows.size(), first + SHOWN) + "/" + rows.size(), x + WIDTH - 50, y + 10, Sheet.SOFT);
		if (vision()) g.text(font, Component.translatable("screen.mcu.looks"), x + 12, y + tall() - 38, Sheet.INK);
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isAlive() || !SynthBodies.canGo(minecraft.player)) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
