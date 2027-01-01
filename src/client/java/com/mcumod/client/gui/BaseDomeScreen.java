package com.mcumod.client.gui;

import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.wakanda.dome.BaseDomeBlockEntity;
import com.mcumod.phases.wakanda.dome.BaseDomePayloads;
import com.mcumod.phases.wakanda.dome.BaseDomePayloads.Act;
import com.mcumod.phases.wakanda.dome.BaseDomeRules;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The generator of one's own dome: what it has left, how wide it is, who may touch it. Every change is asked of the server. */
public class BaseDomeScreen extends Screen {

	private static final int WIDTH = 236, HEIGHT = 235, ROW = 13, ROWS = 3, ACCENT = 0xFF000000 | EnergyDome.BLUE_VIOLET;
	/** Ticks without another click before the server is asked for that radius: it looks at the land each time. */
	private static final int WAIT = 8;

	private BaseDomePayloads.View view;
	private int radius, asking = -1, scroll;
	private EditBox name;

	private BaseDomeScreen(BaseDomePayloads.View view) {
		super(Component.translatable("block.mcu.base_dome_generator"));
		this.view = view;
		radius = view.radius();
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BaseDomePayloads.View.TYPE, (view, context) -> {
			if (context.client().gui.screen() instanceof BaseDomeScreen screen && screen.view.pos().equals(view.pos())) screen.told(view);
			else context.client().setScreenAndShow(new BaseDomeScreen(view));
		});
	}

	private void told(BaseDomePayloads.View now) {
		view = now;
		if (asking < 0) radius = now.radius();
		rebuildWidgets();
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int listTop() {
		return top() + 144;
	}

	@Override
	protected void init() {
		int x = left(), y = top();
		addRenderableWidget(new Sheet.Press(x + WIDTH - 78, y + 34, 68, 18, Component.translatable(view.on() ? "screen.mcu.dome_switch_off" : "screen.mcu.dome_switch_on"), view.on() ? 0 : ACCENT, b -> ask(Act.SWITCH, view.on() ? 0 : 1, "")));
		Sheet.Press redstone = new Sheet.Press(x + WIDTH - 78, y + 12, 68, 18, Component.translatable("screen.mcu.dome_redstone_button"), view.redstone() ? ACCENT : 0, b -> ask(Act.REDSTONE, view.redstone() ? 0 : 1, ""));
		redstone.setTooltip(Tooltip.create(Component.translatable(view.redstone() ? "screen.mcu.dome_redstone_on" : "screen.mcu.dome_redstone_off", Component.translatable("screen.mcu.dome_redstone"))));
		addRenderableWidget(redstone);
		if (!view.reactor().isEmpty()) addRenderableWidget(new Sheet.Press(x + WIDTH - 78, y + 60, 68, 18, Component.translatable("screen.mcu.dome_eject"), 0, b -> ask(Act.EJECT, 0, "")));
		if (!view.amplifier().isEmpty()) addRenderableWidget(new Sheet.Press(x + WIDTH - 78, y + 82, 68, 18, Component.translatable("screen.mcu.dome_take_amplifier"), 0, b -> ask(Act.EJECT, 1, "")));
		int[] steps = {-8, -1, 1, 8};
		for (int i = 0; i < 4; i++) {
			int step = steps[i];
			addRenderableWidget(new Sheet.Press(x + WIDTH - 118 + i * 28, y + 108, 24, 18, Component.literal(step > 0 ? "+" + step : "−" + -step), 0, b -> widen(step)));
		}
		if (!view.manage()) {
			name = null;
			return;
		}
		String typed = name == null ? "" : name.getValue();
		name = new EditBox(font, x + 15, listTop() + ROWS * ROW + 9, 132, 10, Component.translatable("screen.mcu.dome_name"));
		name.setBordered(false);
		name.setMaxLength(16);
		name.setHint(Component.translatable("screen.mcu.dome_name").withStyle(ChatFormatting.GRAY));
		name.setResponder(text -> name.setSuggestion(completed(text).substring(text.length())));
		name.setValue(typed);
		addRenderableWidget(name);
		addRenderableWidget(new Sheet.Press(x + WIDTH - 78, listTop() + ROWS * ROW + 4, 68, 18, Component.translatable("screen.mcu.dome_add"), 0, b -> invite()));
	}

	/** What was typed, up to the end of the name of somebody who is there. */
	private String completed(String text) {
		if (text.isEmpty() || minecraft.getConnection() == null) return text;
		return minecraft.getConnection().getOnlinePlayers().stream().map(info -> info.getProfile().name())
				.filter(one -> one.regionMatches(true, 0, text, 0, text.length()) && !one.equals(view.owner()) && view.friends().stream().noneMatch(friend -> friend.name().equals(one)))
				.sorted().findFirst().map(one -> text + one.substring(text.length())).orElse(text);
	}

	private void invite() {
		if (name == null || name.getValue().isBlank()) return;
		String whole = completed(name.getValue().strip());
		name.setValue("");
		ask(Act.INVITE, 0, whole);
	}

	private void widen(int by) {
		int before = radius;
		radius = BaseDomeRules.radius(radius + by);
		if (radius != before) asking = WAIT;
	}

	private void ask(Act act, int value, String who) {
		ClientPlayNetworking.send(new BaseDomePayloads.Wish(view.pos(), act, value, who));
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isWithinBlockInteractionRange(view.pos(), 4) || !(minecraft.level.getBlockEntity(view.pos()) instanceof BaseDomeBlockEntity)) {
			onClose();
			return;
		}
		if (asking >= 0 && --asking < 0) ask(Act.RADIUS, radius, "");
	}

	@Override
	public void onClose() {
		if (asking >= 0) ask(Act.RADIUS, radius, "");
		super.onClose();
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		if (minecraft.level == null) return;
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		Sheet.title(g, font, title, x + 10, y + 8, WIDTH - 92, ACCENT);

		EnergyDome dome = EnergyDomes.of(minecraft.level, view.pos());
		long now = minecraft.level.getGameTime();
		boolean fed = dome != null && !view.reactor().isEmpty();
		float left = fed ? dome.reserve().left(dome.rules(), now) : 0;
		boolean fallen = fed && !dome.reserve().holds(dome.rules(), now);
		Component state = view.reactor().isEmpty() ? Component.translatable("screen.mcu.dome_empty")
				: fallen ? Component.translatable("screen.mcu.dome_fallen", (dome.rules().absence() - (now - dome.reserve().at()) + 19) / 20)
				: Component.translatable(view.on() ? "screen.mcu.dome_up" : "screen.mcu.dome_off");
		g.text(font, state, x + 10, y + 32, fallen ? Sheet.REFUSED : view.on() && fed ? Sheet.WHITE : Sheet.SOFT);
		int wide = WIDTH - 118;
		g.fill(x + 10, y + 44, x + 10 + wide, y + 49, Sheet.WELL);
		g.fill(x + 10, y + 44, x + 10 + Math.round(wide * left), y + 49, fallen ? Sheet.REFUSED : view.on() ? ACCENT : Sheet.SOFT);
		String percent = Math.round(left * 100) + " %";
		g.text(font, percent, x + 16 + wide, y + 42, Sheet.SOFT);

		piece(g, view.reactor(), "screen.mcu.dome_no_reactor", x, y + 58);
		piece(g, view.amplifier(), "screen.mcu.dome_no_amplifier", x, y + 80);

		g.text(font, Component.translatable("screen.mcu.dome_radius", radius), x + 10, y + 113, asking >= 0 ? Sheet.WHITE : Sheet.INK);

		g.text(font, Component.translatable("screen.mcu.dome_friends", view.owner()), x + 10, y + 133, Sheet.SOFT);
		List<Friend> friends = view.friends();
		scroll = Math.clamp(scroll, 0, Math.max(0, friends.size() - ROWS));
		if (friends.isEmpty()) g.text(font, Component.translatable("screen.mcu.dome_nobody"), x + 14, listTop() + 3, Sheet.FAINT);
		int hovered = rowAt(mouseX, mouseY);
		for (int i = scroll; i < Math.min(friends.size(), scroll + ROWS); i++) {
			int at = listTop() + (i - scroll) * ROW;
			if (i == hovered) g.fill(x + 8, at, x + WIDTH - 8, at + ROW - 1, Sheet.HOVER);
			g.text(font, friends.get(i).name(), x + 14, at + 2, Sheet.INK);
			if (view.manage()) g.text(font, "x", x + WIDTH - 18, at + 2, i == hovered && onDismiss(mouseX) ? Sheet.REFUSED : Sheet.SOFT);
		}
		if (friends.size() > ROWS) {
			int tall = ROWS * ROW, bar = tall * ROWS / friends.size(), from = listTop() + (tall - bar) * scroll / (friends.size() - ROWS);
			g.fill(x + WIDTH - 5, from, x + WIDTH - 3, from + bar, Sheet.SOFT);
		}
		if (name != null) {
			g.fill(name.getX() - 5, name.getY() - 5, name.getX() + 137, name.getY() + 13, Sheet.WELL);
			g.outline(name.getX() - 5, name.getY() - 5, 142, 18, name.isFocused() ? Sheet.WHITE : Sheet.EDGE);
		}
		Component said = view.notice().orElse(null);
		if (said != null) Sheet.paragraph(g, font, said, x + 16, y + HEIGHT - 26, WIDTH - 26, 20, Sheet.REFUSED);
	}

	/** What is in it, or what may be put there. */
	private void piece(GuiGraphicsExtractor g, ItemStack stack, String none, int x, int y) {
		Sheet.well(g, x + 10, y, 20, Sheet.EDGE, stack.isEmpty() ? Sheet.FAINT : ACCENT);
		if (stack.isEmpty()) {
			Component text = Component.translatable(none);
			g.textWithWordWrap(font, text, x + 38, font.width(text) > WIDTH - 50 ? y + 2 : y + 7, WIDTH - 50, Sheet.SOFT);
			return;
		}
		g.fakeItem(stack, x + 12, y + 2);
		Component name = stack.getHoverName();
		g.textWithWordWrap(font, name, x + 38, font.width(name) > WIDTH - 122 ? y + 2 : y + 7, WIDTH - 122, Sheet.INK);
	}

	private int rowAt(double mx, double my) {
		if (mx < left() + 8 || mx >= left() + WIDTH - 8 || my < listTop() || my >= listTop() + ROWS * ROW) return -1;
		int row = (int) (my - listTop()) / ROW + scroll;
		return row < view.friends().size() ? row : -1;
	}

	private boolean onDismiss(double mx) {
		return mx >= left() + WIDTH - 24;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		if (row < 0 || !view.manage() || !onDismiss(event.x())) return super.mouseClicked(event, doubled);
		ask(Act.DISMISS, 0, view.friends().get(row).name());
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		scroll -= (int) Math.signum(dy);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name != null && name.isFocused() && event.isConfirmation()) {
			invite();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
