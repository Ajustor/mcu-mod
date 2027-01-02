package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.craft.ShopPayloads;
import com.mcumod.phases.stark.craft.ShopPayloads.Act;
import com.mcumod.phases.stark.craft.ShopPayloads.Order;
import com.mcumod.phases.stark.craft.ShopPayloads.Row;
import com.mcumod.phases.stark.craft.ShopPayloads.View;
import com.mcumod.phases.stark.craft.ShopPayloads.Work;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity.Held;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The workshop of a base: all it can make, what the chosen thing takes out of the chests around it, and how far the work is. The server decides of everything. */
public class WorkshopScreen extends Screen {

	public static final int WIDTH = 304, HEIGHT = 214;
	private static final int CYAN = JarvisServerScreen.CYAN, AMBER = JarvisServerScreen.AMBER;
	private static final int TOP = 32, LIST = 130, ROW = 16, FIELD = 16, TALL = HEIGHT - TOP - FIELD - 12, RIGHT = LIST + 18, WIDE = WIDTH - RIGHT - 8, ROWS_Y = TOP + 44, FOOT = HEIGHT - 46;
	/** Ticks between two questions, those the server may say nothing, and blocks one may go away. */
	private static final int LOOK = 10, SILENCE = 60, AWAY = 8;
	private static String sought = "";

	/** One thing it makes. @param plain its name as one types it */
	private record Made(ItemStack stack, String name, String plain) {
	}

	private final List<Made> all;
	private List<Made> found = List.of();
	private final Pane list = new Pane(), needs = new Pane();
	private EditBox field;
	private View view;
	private Item chosen = Items.AIR;
	private int count = 1, age, silent;

	public WorkshopScreen(View view) {
		super(Component.translatable("block.mcu.jarvis_workshop"));
		this.view = view;
		all = view.known().stream().map(ItemStack::new).map(stack -> new Made(stack, stack.getHoverName().getString(), plain(stack.getHoverName().getString()))).sorted(Comparator.comparing(Made::plain)).toList();
		if (view.work().isBusy()) chosen = view.work().item();
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(View.TYPE, (view, context) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.gui.screen() instanceof WorkshopScreen screen && screen.view.shop().equals(view.shop())) screen.told(view);
			else if (!view.known().isEmpty()) mc.setScreenAndShow(new WorkshopScreen(view));
		});
	}

	/** Without capitals nor accents. */
	private static String plain(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
	}

	private void told(View now) {
		view = now;
		silent = 0;
	}

	public View view() {
		return view;
	}

	/** What the list shows now. */
	public List<Item> found() {
		return found.stream().map(made -> made.stack.getItem()).toList();
	}

	public void seek(String text) {
		field.setValue(text);
	}

	public void choose(Item item) {
		chosen = item;
		needs.top();
		ask(Act.LOOK);
	}

	public void count(int wanted) {
		count = Math.clamp(wanted, 1, WorkshopBlockEntity.MOST);
		ask(Act.LOOK);
	}

	public int count() {
		return count;
	}

	/** The answer is about what is shown. */
	private boolean isKnown() {
		return chosen != Items.AIR && view.order().item() == chosen && view.order().count() == count;
	}

	private void ask(Act act) {
		if (ClientPlayNetworking.canSend(ShopPayloads.Wish.TYPE)) ClientPlayNetworking.send(new ShopPayloads.Wish(view.shop(), act.ordinal(), chosen, count));
	}

	public void press() {
		ask(view.work().isBusy() ? Act.STOP : Act.MAKE);
	}

	// ------------------------------------------------------------------------------------------------ what is there

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private Key key;

	@Override
	protected void init() {
		int x = left() + 8, y = top() + TOP;
		field = new EditBox(font, x + 5, y + 4, LIST - 10, 10, Component.translatable("screen.mcu.workshop.seek"));
		field.setBordered(false);
		field.setMaxLength(40);
		field.setHint(Component.translatable("screen.mcu.workshop.seek"));
		field.setValue(sought);
		field.setResponder(this::sift);
		addRenderableWidget(field);
		setInitialFocus(field);
		list.place(x, y + FIELD + 2, LIST, TALL);
		needs.place(left() + RIGHT, top() + ROWS_Y, WIDE, FOOT - ROWS_Y - 4);
		int[] steps = {-16, -1, 1, 16};
		int at = left() + RIGHT;
		for (int step : steps) {
			Key one = new Key(step * step == 1 ? 20 : 27, 14, Component.literal(step > 0 ? "+" + step : "" + step), () -> count(step == 16 && count == 1 ? 16 : count + step));
			if (step == 1) at += 30;
			one.place(at, top() + TOP + 20);
			at += one.getWidth() + 2;
			addRenderableWidget(one);
		}
		key = new Key(66, 18, Component.empty(), this::press);
		key.place(left() + WIDTH - 8 - 66, top() + HEIGHT - 26);
		addRenderableWidget(key);
		sift(field.getValue());
	}

	private void sift(String text) {
		sought = text;
		String[] words = plain(text).trim().split("\\s+");
		found = all.stream().filter(made -> {
			for (String word : words) if (!made.plain.contains(word)) return false;
			return true;
		}).toList();
		list.content(found.size() * ROW);
		list.top();
	}

	@Override
	public void tick() {
		if (minecraft.player == null || minecraft.level == null || !(minecraft.level.getBlockEntity(view.shop()) instanceof WorkshopBlockEntity)
				|| Vec3.atCenterOf(view.shop()).distanceTo(minecraft.player.position()) > AWAY || ++silent > SILENCE) {
			onClose();
			return;
		}
		if (++age % LOOK == 0) ask(Act.LOOK);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (list.contains(event.x(), event.y())) {
			int at = ((int) event.y() - list.screen(0)) / ROW;
			if (at >= 0 && at < found.size()) choose(found.get(at).stack.getItem());
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		(needs.contains(mouseX, mouseY) ? needs : list).by(-dy * 3 * ROW);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		Sheet.title(g, font, title, x + 10, y + 6, WIDTH - 30, CYAN);
		g.fill(x + 1, y + 26, x + WIDTH - 1, y + 27, CYAN);
		g.fill(x + 8, y + TOP, x + 8 + LIST, y + TOP + FIELD, Sheet.WELL);
		g.outline(x + 8, y + TOP, LIST, FIELD, field.isFocused() ? CYAN : Sheet.EDGE);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Work work = view.work();
		key.setMessage(Component.translatable(work.isBusy() ? "screen.mcu.line.stop" : "screen.mcu.line.make"));
		key.color = !work.isBusy() && isKnown() && view.order().isPossible() && work.chest() && work.current() ? CYAN : 0;
		key.ink = work.isBusy() ? 0 : Sheet.SOFT;
		super.extractRenderState(g, mouseX, mouseY, delta);
		long now = Util.getMillis();
		list.step(now);
		needs.step(now);
		things(g, mouseX, mouseY);
		wanted(g, mouseX, mouseY);
		foot(g, mouseX, mouseY);
	}

	private void things(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (found.isEmpty()) Sheet.paragraph(g, font, Component.translatable("screen.mcu.workshop.nothing"), list.x() + 4, list.y() + 6, LIST - 8, 40, Sheet.SOFT);
		g.enableScissor(list.x(), list.y(), list.x() + LIST, list.y() + TALL);
		boolean inside = list.contains(mouseX, mouseY);
		for (int i = Math.max(0, (list.y() - list.screen(0)) / ROW); i < found.size(); i++) {
			int x = list.x(), y = list.screen(i * ROW);
			if (y > list.y() + TALL) break;
			Made made = found.get(i);
			boolean on = made.stack.is(chosen), lit = inside && mouseY >= y && mouseY < y + ROW;
			if (on || lit) g.fill(x, y, x + LIST, y + ROW - 1, Sheet.HOVER);
			if (on) g.fill(x, y, x + 2, y + ROW - 1, CYAN);
			g.fill(x, y + ROW - 1, x + LIST, y + ROW, Sheet.FAINT);
			g.fakeItem(made.stack, x + 3, y - 1);
			words(g, Component.literal(made.name), x + 22, y + 4, LIST - 24, on || lit ? Sheet.WHITE : Sheet.INK, mouseX, mouseY);
		}
		g.disableScissor();
		mark(g, list);
	}

	private static void mark(GuiGraphicsExtractor g, Pane pane) {
		if (pane.most() == 0) return;
		int[] mark = pane.mark();
		g.fill(pane.x() + pane.width() + 1, pane.y() + mark[1], pane.x() + pane.width() + 3, pane.y() + mark[1] + mark[0], Sheet.SOFT);
	}

	/** Cut to that width, whole when pointed at. */
	private void words(GuiGraphicsExtractor g, Component text, int x, int y, int wide, int color, int mouseX, int mouseY) {
		String whole = text.getString(), cut = DeviceRows.cut(whole, wide, font::width);
		g.text(font, cut, x, y, color, false);
		if (!cut.equals(whole) && mouseX >= x && mouseX < x + wide && mouseY >= y - 4 && mouseY < y + 12 && g.containsPointInScissor(mouseX, mouseY)) g.setComponentTooltipForNextFrame(font, List.of(text), mouseX, mouseY);
	}

	private void wanted(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = left() + RIGHT, y = top() + TOP;
		String number = Integer.toString(count);
		g.text(font, number, x + 51 + 14 - font.width(number) / 2, y + 23, Sheet.WHITE, false);
		if (chosen == Items.AIR) {
			Sheet.paragraph(g, font, Component.translatable("screen.mcu.workshop.choose"), x, top() + ROWS_Y + 4, WIDE, 60, Sheet.SOFT);
			return;
		}
		ItemStack stack = new ItemStack(chosen);
		g.fakeItem(stack, x, y);
		words(g, stack.getHoverName(), x + 21, y + 4, WIDE - 22, Sheet.WHITE, mouseX, mouseY);
		if (!isKnown()) return;
		List<Row> rows = view.order().rows();
		needs.content(rows.size() * ROW);
		g.enableScissor(needs.x(), needs.y(), needs.x() + WIDE, needs.y() + needs.height());
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			int at = needs.screen(i * ROW), color = row.lacks() ? Sheet.REFUSED : Sheet.INK;
			String many = (row.lacks() ? "-" : "×") + row.count();
			g.fakeItem(new ItemStack(row.item()), x, at - 1);
			g.text(font, many, x + WIDE - font.width(many) - 4, at + 4, color, false);
			words(g, new ItemStack(row.item()).getHoverName(), x + 20, at + 4, WIDE - 28 - font.width(many), color, mouseX, mouseY);
		}
		g.disableScissor();
		mark(g, needs);
	}

	private void foot(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Work work = view.work();
		Order order = view.order();
		int x = left() + RIGHT, y = top() + FOOT;
		if (work.isBusy()) {
			g.fill(x, y + 12, x + WIDE, y + 16, Sheet.WELL);
			g.fill(x, y + 12, x + WIDE * work.made() / Math.max(1, work.total()), y + 16, work.held() == Held.NOTHING.ordinal() ? CYAN : AMBER);
			words(g, Component.translatable("message.mcu.workshop.making", new ItemStack(work.item()).getHoverName(), work.made(), work.total()), x, y, WIDE, Sheet.WHITE, mouseX, mouseY);
		}
		Component said = null;
		boolean wrong = true;
		if (work.held() != Held.NOTHING.ordinal() && work.isBusy()) said = Component.translatable("message.mcu.workshop.held_" + Held.values()[work.held()].name().toLowerCase(Locale.ROOT));
		else if (!work.chest()) said = Component.translatable("message.mcu.workshop.no_chest");
		else if (!work.current()) said = Component.translatable("message.mcu.no_current");
		else if (view.answer().isPresent()) said = view.answer().get();
		else if (!work.isBusy() && isKnown()) {
			wrong = !order.isPossible();
			said = wrong ? order.most() > 0 ? Component.translatable("screen.mcu.workshop.most", order.most()) : Component.translatable("screen.mcu.workshop.missing") : Component.translatable("screen.mcu.workshop.takes", order.seconds());
		}
		if (said != null) Sheet.paragraph(g, font, said, x, top() + HEIGHT - 26, WIDE - 72, 22, wrong ? AMBER : Sheet.SOFT);
	}
}
