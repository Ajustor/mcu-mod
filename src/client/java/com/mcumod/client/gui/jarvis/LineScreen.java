package com.mcumod.client.gui.jarvis;

import com.mcumod.assistant.Suits;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineSequence;
import com.mcumod.core.suit.LineSequence.Phase;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.line.LineNeeds.Row;
import com.mcumod.phases.stark.line.LinePayloads;
import com.mcumod.phases.stark.line.LinePayloads.Act;
import com.mcumod.phases.stark.line.LinePayloads.View;
import com.mcumod.phases.stark.line.LinePayloads.Wish;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Held;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The production line of suits: which one, what it takes and what the chests have of it, how far it is. What the machine is doing is read on the
 * machine itself; all the rest is what the server said last, and it is asked for everything.
 */
public class LineScreen extends Screen {

	public static final int WIDTH = 304, HEIGHT = 232;
	private static final int CYAN = JarvisServerScreen.CYAN, AMBER = JarvisServerScreen.AMBER;
	private static final int HEADER = 26, TOP = HEADER + 6, TALL = 158, FOOT = TOP + TALL + 6, SAID = HEIGHT - 14;
	/** The list, the suit, what it takes; a row of either list; the key. */
	private static final int LIST = 74, MIDDLE = 90, NEEDS = WIDTH - 16 - LIST - 8 - MIDDLE - 6, ROW = 16, KEY = 78;
	/** Ticks between two questions, those an answer stays, those the server may say nothing, and blocks one may go away. */
	private static final int LOOK = 10, STAY = 60, SILENCE = 60, AWAY = 9;
	/** How high each piece ends, out of the height of a suit, from the feet. */
	private static final float[] ENDS = {0f, 0.17f, 0.42f, 0.78f, 1f};
	/** The one that was looked at last, whatever the machine. */
	private static String last = "";

	private final Pane list = new Pane(), needs = new Pane();
	private final Map<String, Key> rows = new java.util.LinkedHashMap<>();
	private final Key key = new Key(KEY, 18, Component.empty(), this::press);
	private View view;
	private String chosen;
	private Map<SuitPiece, ItemStack> pieces = Map.of();
	private ArmorStand dummy;
	private Component said;
	private int saidFor, age, silent;

	public LineScreen(View view) {
		super(Component.translatable("block.mcu.production_line"));
		this.view = view;
		choose(!isMaking() && view.suits().contains(last) ? last : view.suit());
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(View.TYPE, (view, context) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.gui.screen() instanceof LineScreen screen && screen.view.line().equals(view.line())) screen.told(view);
			else if (view.open()) mc.setScreenAndShow(new LineScreen(view));
		});
	}

	// ------------------------------------------------------------------------------------------------ what is known

	private void told(View now) {
		view = now;
		silent = 0;
		now.answer().ifPresent(words -> {
			said = words;
			saidFor = STAY;
		});
		arrange();
	}

	public View view() {
		return view;
	}

	public String chosen() {
		return chosen;
	}

	/** What is on the bottom line now; null for nothing. */
	public Component said() {
		return saidFor > 0 ? said : null;
	}

	/** Null once it is gone. */
	private ProductionLineBlockEntity line() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getBlockEntity(view.line()) instanceof ProductionLineBlockEntity line ? line : null;
	}

	private boolean isMaking() {
		return line() instanceof ProductionLineBlockEntity line && line.sequence().phase() == Phase.MAKING;
	}

	/** The suit that is made is the one that is shown. */
	private boolean isItsOwn() {
		return isMaking() && line().suit().equals(chosen);
	}

	/** Of the suit that is shown, as far as the server has said. */
	private List<Row> needed() {
		return view.suit().equals(chosen) ? view.rows() : List.of();
	}

	private int lacking() {
		return (int) needed().stream().filter(row -> row.lacks() > 0).count();
	}

	private String state(ProductionLineBlockEntity line) {
		if (line == null || !line.sequence().isRunning()) return "ready";
		return line.sequence().phase() == Phase.RETREATING || line.held() == Held.PARTS ? "stopped" : line.held() == Held.CURRENT ? "no_current" : "running";
	}

	private void ask(Act act) {
		if (ClientPlayNetworking.canSend(Wish.TYPE)) ClientPlayNetworking.send(new LinePayloads.Wish(view.line(), act, chosen));
	}

	private void press() {
		ask(isMaking() ? Act.STOP : Act.MAKE);
	}

	/** Shows that one. */
	public void choose(String suit) {
		chosen = suit;
		last = suit;
		needs.top();
		pieces = new EnumMap<>(SuitPiece.class);
		for (Item item : BuiltInRegistries.ITEM) if (item instanceof MarkSuitPieceItem one && one.suit().id().equals(suit)) pieces.put(one.piece(), new ItemStack(item));
		dummy = null;
		if (!view.suit().equals(suit)) ask(Act.LOOK);
	}

	// ------------------------------------------------------------------------------------------------ what is there

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	@Override
	protected void init() {
		arrange();
		int at = view.suits().indexOf(chosen);
		if (at >= 0) list.reveal(Math.max(0, at * ROW - ROW), 3 * ROW);
	}

	@Override
	protected void repositionElements() {
		arrange();
	}

	/** Whatever is still there keeps the keyboard. */
	private void arrange() {
		clearWidgets();
		int x = left() + 8, y = top() + TOP;
		rows.keySet().retainAll(view.suits());
		for (String suit : view.suits()) rows.computeIfAbsent(suit, id -> new Key(LIST, ROW, Suits.name(id), () -> choose(id)).in(list).look((g, one, lit) -> suit(g, one, id, lit)));
		list.place(x, y, LIST, TALL);
		list.content(rows.size() * ROW);
		needs.place(x + WIDTH - 16 - NEEDS, y + 9, NEEDS, TALL - 9);
		needs.content(needed().size() * ROW + 1);
		rows.values().forEach(this::addWidget);
		key.place(left() + WIDTH - 8 - KEY, top() + FOOT + 3);
		addWidget(key);
		if (getFocused() != null && !children().contains(getFocused())) setFocused(null);
	}

	@Override
	public void tick() {
		ProductionLineBlockEntity line = line();
		if (line == null || minecraft.player == null || line.middle().distanceTo(minecraft.player.position()) > AWAY || ++silent > SILENCE) {
			onClose();
			return;
		}
		if (saidFor > 0) saidFor--;
		if (++age % LOOK == 0) ask(Act.LOOK);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		(needs.contains(mouseX, mouseY) ? needs : list).by(-dy * 2 * ROW);
		return true;
	}

	@Override
	protected void changeFocus(ComponentPath path) {
		super.changeFocus(path);
		int at = new ArrayList<>(rows.values()).indexOf(getFocused());
		if (at >= 0) list.reveal(at * ROW, ROW);
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		String state = state(line());
		int accent = state.equals("no_current") || state.equals("stopped") ? AMBER : CYAN;
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		disc(g, x + 17, y + 13, 7, accent);
		disc(g, x + 17, y + 13, 5, Sheet.WELL);
		disc(g, x + 17, y + 13, 2, state.equals("running") ? Sheet.WHITE : accent);
		Component words = Component.translatable("screen.mcu.line." + state);
		int chip = font.width(words) + 14, from = x + WIDTH - 10 - chip;
		Sheet.plate(g, from, y + 6, chip, 14, Sheet.WELL, 4, 0);
		Sheet.frame(g, from, y + 6, chip, 14, accent, 4, 0);
		g.text(font, words, from + 7, y + 9, accent, false);
		Sheet.title(g, font, Component.translatable("screen.mcu.line.title"), x + 30, y + 6, from - x - 40, accent);
		g.fill(x + 1, y + HEADER, x + WIDTH - 1, y + HEADER + 1, accent);
	}

	private static void disc(GuiGraphicsExtractor g, int x, int y, int radius, int color) {
		for (int row = -radius; row < radius; row++) {
			int half = (int) Math.round(Math.sqrt(radius * radius - (row + 0.5) * (row + 0.5)));
			g.fill(x - half, y + row, x + half, y + row + 1, color);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		long now = Util.getMillis();
		list.step(now);
		needs.step(now);
		suits(g, mouseX, mouseY, delta);
		portrait(g, delta);
		needs(g, mouseX, mouseY);
		foot(g, mouseX, mouseY, delta);
		if (said() == null) return;
		g.nextStratum();
		int x = left() + 8, y = top() + SAID;
		Sheet.plate(g, x, y - 4, WIDTH - 16, 15, Sheet.dim(Sheet.REFUSED), 0, 4);
		words(g, said, x + 8, y, WIDTH - 32, Sheet.WHITE, mouseX, mouseY);
	}

	/** Cut to that width, whole when pointed at. */
	private void words(GuiGraphicsExtractor g, Component text, int x, int y, int wide, int color, int mouseX, int mouseY) {
		String whole = text.getString(), cut = DeviceRows.cut(whole, wide, font::width);
		g.text(font, cut, x, y, color, false);
		if (!cut.equals(whole) && mouseX >= x && mouseX < x + wide && mouseY >= y - 4 && mouseY < y + 12 && g.containsPointInScissor(mouseX, mouseY)) g.setComponentTooltipForNextFrame(font, List.of(text), mouseX, mouseY);
	}

	private void suits(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.enableScissor(list.x(), list.y(), list.x() + LIST, list.y() + TALL);
		int down = 0;
		for (Key row : rows.values()) {
			row.place(list.x(), list.screen(down));
			down += ROW;
			if (row.getY() + ROW > list.y() && row.getY() < list.y() + TALL) row.extractRenderState(g, mouseX, mouseY, delta);
		}
		g.disableScissor();
		mark(g, list);
	}

	private static void mark(GuiGraphicsExtractor g, Pane pane) {
		if (pane.most() == 0) return;
		int[] mark = pane.mark();
		g.fill(pane.x() + pane.width() + 1, pane.y() + mark[1], pane.x() + pane.width() + 3, pane.y() + mark[1] + mark[0], Sheet.SOFT);
	}

	private void suit(GuiGraphicsExtractor g, Key row, String id, boolean lit) {
		int x = row.getX(), y = row.getY();
		boolean on = id.equals(chosen);
		if (on || lit) g.fill(x, y, x + LIST, y + ROW - 1, Sheet.HOVER);
		if (on) g.fill(x, y, x + 2, y + ROW - 1, CYAN);
		g.fill(x, y + ROW - 1, x + LIST, y + ROW, Sheet.FAINT);
		small(g, helmet(id), x + 4, y + 1, 14f / 16f);
		String whole = row.getMessage().getString(), cut = DeviceRows.cut(whole, LIST - 24, font::width);
		g.text(font, cut, x + 21, y + 4, on || lit ? Sheet.WHITE : isMaking() ? Sheet.SOFT : Sheet.INK, false);
		if (row.isHovered() && !cut.equals(whole)) g.setComponentTooltipForNextFrame(font, List.of(row.getMessage()), x + 4, y);
	}

	private static void small(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float scale) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale);
		g.fakeItem(stack, 0, 0);
		g.pose().popMatrix();
	}

	private final Map<String, ItemStack> helmets = new java.util.HashMap<>();

	private ItemStack helmet(String suit) {
		return helmets.computeIfAbsent(suit, id -> {
			for (Item item : BuiltInRegistries.ITEM) if (item instanceof MarkSuitPieceItem one && one.piece() == SuitPiece.HELMET && one.suit().id().equals(id)) return new ItemStack(item);
			return ItemStack.EMPTY;
		});
	}

	/** The suit, which turns slowly; what is not made of it yet is only a shadow. */
	private void portrait(GuiGraphicsExtractor g, float delta) {
		int x = list.x() + LIST + 8, y = list.y();
		Sheet.plate(g, x, y, MIDDLE, TALL, Sheet.WELL, 4, 4);
		Sheet.frame(g, x, y, MIDDLE, TALL, Sheet.EDGE, 4, 4);
		int from = y + 6, to = y + TALL - 16;
		if (stand() instanceof ArmorStand shown) {
			float turn = Util.getMillis() % 12000 / 12000f * (float) Math.PI * 2;
			EntityRenderState state = minecraft.getEntityRenderDispatcher().extractEntity(shown, 1f);
			state.lightCoords = net.minecraft.util.LightCoordsUtil.FULL_BRIGHT;
			state.shadowPieces.clear();
			state.outlineColor = 0;
			float tall = LineRig.Size.WIDE == com.mcumod.client.render.ProductionLineRenderer.size(chosen) ? 2.35f : 2.02f, scale = (to - from) / tall;
			g.entity(state, scale, new Vector3f(0f, tall / 2f - 0.02f, 0f), new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.12f).rotateY(turn), null, x + 1, from, x + MIDDLE - 1, to);
			if (isItsOwn()) {
				// The piece it is at comes out of the shadow as it is made.
				LineSequence sequence = line().sequence();
				int at = sequence.piece().ordinal();
				float done = ENDS[at] + (ENDS[at + 1] - ENDS[at]) * sequence.ticks() / LineSequence.TICKS;
				g.nextStratum();
				g.fill(x + 1, from, x + MIDDLE - 1, to - 2 - Math.round((to - from - 4) * done), 0xC40B1219);
			}
		}
		String name = DeviceRows.cut(Suits.name(chosen).getString(), MIDDLE - 8, font::width);
		g.text(font, name, x + (MIDDLE - font.width(name)) / 2, y + TALL - 12, Sheet.WHITE, false);
	}

	/** Nobody, with that suit on. */
	private ArmorStand stand() {
		if (dummy != null && dummy.level() == minecraft.level || minecraft.level == null || pieces.isEmpty()) return dummy;
		dummy = new ArmorStand(minecraft.level, 0, 0, 0);
		dummy.setId(-1); // it is in no world, and nothing is drawn without one
		dummy.setInvisible(true);
		Rotations straight = new Rotations(0f, 0f, 0f);
		dummy.setLeftArmPose(straight);
		dummy.setRightArmPose(straight);
		dummy.setLeftLegPose(straight);
		dummy.setRightLegPose(straight);
		pieces.forEach((piece, stack) -> dummy.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), stack));
		return dummy;
	}

	private void needs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		List<Row> all = needed();
		boolean own = isItsOwn();
		int x = needs.x();
		if (!own || !all.isEmpty()) g.text(font, Component.translatable(own ? "screen.mcu.line.left" : "screen.mcu.line.needs"), x, list.y(), Sheet.SOFT, false);
		else Sheet.paragraph(g, font, Component.translatable("screen.mcu.line.nothing_left"), x, list.y(), NEEDS, TALL, Sheet.SOFT);
		g.enableScissor(x, needs.y(), x + NEEDS, needs.y() + needs.height());
		for (int i = 0; i < all.size(); i++) {
			Row row = all.get(i);
			int y = needs.screen(1 + i * ROW);
			if (y > needs.y() + needs.height() || y + ROW < needs.y()) continue;
			int color = row.lacks() > 0 ? AMBER : Sheet.INK;
			g.fill(x, y + ROW - 1, x + NEEDS, y + ROW, Sheet.FAINT);
			g.fakeItem(row.example(), x, y - 1);
			String number = own && row.lacks() == 0 ? "×" + row.needs() : row.has() + "/" + row.needs();
			g.text(font, number, x + NEEDS - font.width(number), y + 4, color, false);
			words(g, row.example().getItemName(), x + 19, y + 4, NEEDS - 24 - font.width(number), color, mouseX, mouseY);
		}
		g.disableScissor();
		mark(g, needs);
	}

	private void foot(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		ProductionLineBlockEntity line = line();
		boolean making = isMaking();
		int x = left() + 8, y = top() + FOOT, one = (WIDTH - 16 - KEY - 6 - 12) / 4;
		for (SuitPiece piece : SuitPiece.values()) {
			int at = x + piece.ordinal() * (one + 4);
			boolean now = making && piece == line.sequence().piece();
			float part = line == null ? 0f : !line.piece(piece).isEmpty() ? 1f : now ? line.time(delta) / LineSequence.TICKS : 0f;
			String name = DeviceRows.cut(Component.translatable("screen.mcu.line." + piece.name().toLowerCase(java.util.Locale.ROOT)).getString(), one, font::width);
			g.text(font, name, at, y, now ? Sheet.WHITE : part > 0f ? Sheet.INK : Sheet.SOFT, false);
			g.fill(at, y + 11, at + one, y + 15, Sheet.WELL);
			g.fill(at, y + 14, at + one, y + 15, Sheet.EDGE);
			g.fill(at, y + 11, at + Math.round(one * part), y + 15, line != null && line.held() != Held.NO && now ? AMBER : CYAN);
		}
		int lacking = lacking();
		boolean waits = making && line.held() == Held.PARTS, taken = line != null && !line.isEmpty(), known = view.suit().equals(chosen);
		Component words = making ? waits ? Component.translatable("screen.mcu.line.waits") : Component.translatable("screen.mcu.line.seconds", line.seconds())
				: taken ? Component.translatable("screen.mcu.line.take") : !known ? Component.empty() : view.closed() ? Component.translatable("screen.mcu.line.closed") : !view.chest() ? Component.translatable("screen.mcu.line.no_chest")
				: lacking > 1 ? Component.translatable("screen.mcu.line.lack", lacking) : lacking == 1 ? Component.translatable("screen.mcu.line.lack_one") : Component.translatable("screen.mcu.line.time");
		boolean may = !making && !taken && known && !view.closed() && lacking == 0;
		words(g, words, x, y + 19, WIDTH - 16 - KEY - 8, making && !waits || may || taken ? Sheet.SOFT : AMBER, mouseX, mouseY);
		key.setMessage(Component.translatable(making ? "screen.mcu.line.stop" : "screen.mcu.line.make"));
		key.color = may ? CYAN : 0;
		key.ink = making ? 0 : Sheet.SOFT;
		key.extractRenderState(g, mouseX, mouseY, delta);
	}
}
