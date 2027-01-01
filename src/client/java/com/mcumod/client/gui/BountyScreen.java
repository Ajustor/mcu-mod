package com.mcumod.client.gui;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.knowhere.Bounties;
import com.mcumod.phases.phase3.knowhere.BountyRules;
import com.mcumod.phases.phase3.knowhere.BountyRules.Notice;
import com.mcumod.phases.phase3.knowhere.FolkLook;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The bounty board: the three of the day, and below them what one has taken on. */
public class BountyScreen extends Screen {

	private static final int CARD = 104, GAP = 6, WIDTH = 3 * CARD + 2 * GAP + 20, HEIGHT = 206, ACCENT = 0xFFE8913A, CARDS = 28, TALL = 134, FACE = 40;

	private Bounties.Board board;

	public BountyScreen(Bounties.Board board) {
		super(Component.translatable("screen.mcu.bounties"));
		this.board = board;
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Bounties.Board.TYPE, (board, context) -> {
			if (context.client().gui.screen() instanceof BountyScreen open) open.show(board);
			else context.client().gui.setScreen(new BountyScreen(board));
		});
	}

	private void show(Bounties.Board board) {
		this.board = board;
		rebuildWidgets();
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	private int card(int which) {
		return left() + 10 + which * (CARD + GAP);
	}

	private boolean isTaken(int which) {
		return board.busy() && board.fromToday() && board.taken().tier() == which;
	}

	@Override
	protected void init() {
		for (int i = 0; i < board.today().size(); i++) {
			int which = i;
			boolean done = (board.done() >> i & 1) != 0;
			String text = done ? "screen.mcu.bounty_done" : isTaken(i) ? "screen.mcu.bounty_taken" : "screen.mcu.bounty_take";
			Sheet.Press take = new Sheet.Press(card(i) + 6, top() + CARDS + TALL - 22, CARD - 12, 16, Component.translatable(text), 0, b -> act(which));
			take.active = !done && !board.busy();
			if (take.active) take.color = ACCENT;
			else take.ink = Sheet.SOFT;
			addRenderableWidget(take);
		}
		if (!board.busy()) return;
		int act = board.slain() ? Bounties.Act.CLAIM : Bounties.Act.ABANDON;
		addRenderableWidget(new Sheet.Press(left() + WIDTH - 100, top() + HEIGHT - 31, 90, 18, Component.translatable(board.slain() ? "screen.mcu.bounty_claim" : "screen.mcu.bounty_abandon"), board.slain() ? ACCENT : 0, b -> act(act)));
	}

	private static void act(int what) {
		ClientPlayNetworking.send(new Bounties.Act(what));
	}

	private static Component name(Notice one) {
		return Component.translatable("bounty.mcu.name." + one.name());
	}

	private static Component planet(Notice one) {
		return Component.translatable("planet.mcu." + one.planet().name().toLowerCase(Locale.ROOT));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		Sheet.title(g, font, title, x + 10, y + 7, WIDTH - 40, ACCENT);
		for (int i = 0; i < board.today().size(); i++) card(g, board.today().get(i), card(i), y + CARDS, isTaken(i));
		Component state = !board.busy() ? Component.translatable("screen.mcu.bounty_none")
				: Component.translatable(board.slain() ? "screen.mcu.bounty_slain" : "screen.mcu.bounty_hunt", name(board.taken()), planet(board.taken()));
		Sheet.paragraph(g, font, state, x + 14, y + HEIGHT - 34, WIDTH - (board.busy() ? 122 : 24), 26, board.slain() ? Sheet.WHITE : Sheet.INK);
	}

	private void card(GuiGraphicsExtractor g, Notice one, int x, int y, boolean taken) {
		g.fill(x, y, x + CARD, y + TALL, Sheet.WELL);
		g.outline(x, y, CARD, TALL, taken ? ACCENT : Sheet.EDGE);
		// A face out of the picture of the whole body.
		Identifier body = McuMod.id("textures/entity/knowhere/" + FolkLook.outlaw(one.look()).id + ".png");
		g.fill(x + 5, y + 5, x + 7 + FACE, y + 7 + FACE, Sheet.FAINT);
		g.blit(RenderPipelines.GUI_TEXTURED, body, x + 6, y + 6, 8f, 8f, FACE, FACE, 8, 8, 128, 64);
		g.text(font, Component.translatable("screen.mcu.bounty_danger"), x + 52, y + 8, Sheet.SOFT, false);
		for (int i = 0; i < BountyRules.A_DAY; i++) g.fill(x + 52 + i * 12, y + 19, x + 62 + i * 12, y + 23, i <= one.tier() ? Sheet.REFUSED : Sheet.FAINT);
		g.text(font, Component.translatable("screen.mcu.bounty_reward", BountyRules.reward(one.tier())), x + 52, y + 32, ACCENT, false);
		Sheet.paragraph(g, font, name(one), x + 6, y + 52, CARD - 12, 10, Sheet.WHITE);
		g.text(font, planet(one), x + 6, y + 64, Sheet.INK, false);
		Sheet.paragraph(g, font, Component.translatable("bounty.mcu.crime." + one.crime()), x + 6, y + 77, CARD - 12, 32, Sheet.SOFT);
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isAlive()) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
