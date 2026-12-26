package com.mcumod.client.gui;

import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.network.SkillActionPayload;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Skill trees and key assignment. One tab per path the player has: nothing is shown of the other heroes, and someone
 * without any power is told they are an ordinary human. The skill pointed at, or else the last one clicked, is explained on
 * the right, with the button that learns it. To put an ability on a key: drag it there,
 * click it then the slot (in any order), or point at it and press the key. That goes for the slots too, and for what the
 * equipment offers without a key (tags out on the right). Right-click a slot to free it.
 * Everything shown comes from synced attachments; clicks are only requests to the server.
 */
public class SkillScreen extends Screen {

	private static final int NODE = 24;
	private static final int STEP_Y = 42;
	private static final int HEIGHT = 226;
	private static final int TAB = 24;
	private static final int SLOT = 24;

	private static String lastPath;

	private String path;
	/** Skill last clicked. */
	private SkillNode shown;
	/** Ability picked up, waiting for a slot. */
	private AbilityId picked;
	/** Slot it was taken from, if any. */
	private ActionSlot pickedFrom;
	/** Empty slot clicked first, waiting for an ability. */
	private ActionSlot waiting;

	public SkillScreen() {
		super(Component.translatable("screen.mcu.skills"));
	}

	@Override
	protected void init() {
		if (path == null) path = lastPath;
		keepOwnedPath();
	}

	/** Tabs of the screen, in order. */
	public List<HeroPath> paths() {
		LocalPlayer player = minecraft.player;
		return player == null ? List.of() : HeroPath.all().stream().filter(p -> HeroPowers.has(player, p.id())).toList();
	}

	/** Paths come and go (reactor taken off): never stay on one the player no longer has. Null for an ordinary human. */
	private void keepOwnedPath() {
		List<HeroPath> paths = paths();
		if (paths.stream().noneMatch(p -> p.id().equals(path))) {
			path = paths.isEmpty() ? null : paths.getFirst().id();
			shown = null;
			letGo();
		}
	}

	public void select(String newPath) {
		path = newPath;
		shown = null;
		lastPath = newPath;
		letGo();
	}

	private void letGo() {
		picked = null;
		pickedFrom = null;
		waiting = null;
	}

	// ------------------------------------------------------------------------------------------------ layout

	/** Room is left on both sides for the tabs and the tags. */
	private int panelWidth() {
		return Math.min(width - 60, 340);
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int stepX() {
		return panelWidth() < 320 ? 33 : 42;
	}

	private int nodeX(SkillNode node) {
		return left() + 14 + node.column() * stepX();
	}

	private int nodeY(SkillNode node) {
		return top() + 53 + node.row() * STEP_Y;
	}

	/** Of the line between the skills and what is said of one. */
	private int foldX() {
		return left() + 14 + 3 * stepX() + NODE + 28;
	}

	private int textWidth() {
		return left() + panelWidth() - 8 - foldX() - 8;
	}

	private int slotX(ActionSlot slot) {
		int gap = Math.min(11, (panelWidth() - 24 - 8 * SLOT) / 7);
		int total = ActionSlot.values().length * (SLOT + gap) - gap;
		return (width - total) / 2 + slot.ordinal() * (SLOT + gap);
	}

	private int slotY() {
		return top() + 188;
	}

	private int tabY(int index) {
		return top() + 13 + index * Math.min(TAB + 3, (HEIGHT - 26) / paths().size());
	}

	private int tabAt(double mx, double my) {
		for (int i = paths().size() - 1; i >= 0; i--) if (inside(mx, my, left() - TAB, tabY(i), TAB, TAB)) return i;
		return -1;
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private SkillNode nodeAt(double mx, double my) {
		if (path == null) return null;
		for (SkillNode node : SkillTree.ofPath(path)) {
			if (inside(mx, my, nodeX(node), nodeY(node), NODE, NODE)) return node;
		}
		return null;
	}

	private ActionSlot slotAt(double mx, double my) {
		if (path == null) return null;
		for (ActionSlot slot : ActionSlot.values()) {
			if (inside(mx, my, slotX(slot), slotY(), SLOT, SLOT)) return slot;
		}
		return null;
	}

	/** Middle of a skill of the open tab, on the screen. */
	public int[] centre(String skill) {
		SkillNode node = SkillTree.get(skill);
		return new int[]{nodeX(node) + NODE / 2, nodeY(node) + NODE / 2};
	}

	public int[] centre(ActionSlot slot) {
		return new int[]{slotX(slot) + SLOT / 2, slotY() + SLOT / 2};
	}

	/** On no key: what the player's choices pushed aside, and what is in no skill tree to be taken from. */
	private List<AbilityId> spare() {
		LocalPlayer player = minecraft.player;
		if (player == null) return List.of();
		PlayerCaster caster = new PlayerCaster(player);
		Set<AbilityId> spare = McuCore.INPUT_ROUTER.withoutKey(caster);
		for (AbilityId offered : McuCore.INPUT_ROUTER.offers(caster)) if (SkillTree.forAbility(offered) == null) spare.add(offered);
		for (ActionSlot slot : ActionSlot.values()) carried(player, slot).ifPresent(spare::remove);
		return spare.stream().limit(5).toList();
	}

	private int spareX() {
		return left() + panelWidth() + 3;
	}

	private int spareY(int index) {
		return top() + 53 + index * (NODE + 5);
	}

	private AbilityId spareAt(double mx, double my) {
		List<AbilityId> spare = spare();
		for (int i = 0; i < spare.size(); i++) if (inside(mx, my, spareX(), spareY(i), NODE, NODE)) return spare.get(i);
		return null;
	}

	/** The ability under the pointer that could go on a key: a learned skill, a slot, or something without a key. */
	private AbilityId abilityAt(double mx, double my) {
		SkillNode node = nodeAt(mx, my);
		if (node != null) return canAssign(node) ? node.ability() : null;
		ActionSlot slot = slotAt(mx, my);
		if (slot != null) return carried(minecraft.player, slot).orElse(null);
		return spareAt(mx, my);
	}

	private Component respecLabel() {
		return Component.translatable("screen.mcu.respec");
	}

	private boolean onRespec(double mx, double my) {
		int w = font.width(respecLabel());
		return inside(mx, my, left() + panelWidth() - w - 18, top() + 9, w + 4, 14);
	}

	private int learnY() {
		return top() + 151;
	}

	/** Middle of the button that learns the skill shown. */
	public int[] learnButton() {
		return new int[]{foldX() + 8 + textWidth() / 2, learnY() + 8};
	}

	private boolean onLearn(double mx, double my) {
		return shown != null && minecraft.player != null && HeroPowers.progress(minecraft.player).canBuy(shown)
				&& inside(mx, my, foldX() + 8, learnY(), textWidth(), 17);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		keepOwnedPath();
		if (path == null) {
			human(g);
			return;
		}
		HeroProgress progress = HeroPowers.progress(player);
		HeroPath current = HeroPath.byId(path);

		SkillNode hovered = nodeAt(mouseX, mouseY);
		if (shown == null) shown = SkillTree.ofPath(path).iterator().next();
		SkillNode told = hovered != null && picked == null ? hovered : shown;
		Sheet.sheet(g, left(), top(), panelWidth(), HEIGHT);
		tabs(g, mouseX, mouseY);
		header(g, progress, current, mouseX, mouseY);
		links(g, player, current.color());
		for (SkillNode node : SkillTree.ofPath(path)) node(g, player, progress, node, current.color(), node == told);
		explain(g, player, progress, told, current, mouseX, mouseY);
		g.fill(left() + 1, slotY() - 6, left() + panelWidth() - 1, slotY() - 5, Sheet.EDGE);
		slots(g, player, mouseX, mouseY);

		List<AbilityId> spare = spare();
		for (int i = 0; i < spare.size(); i++) {
			Sheet.well(g, spareX(), spareY(i), NODE, Sheet.EDGE, spare.get(i).equals(spareAt(mouseX, mouseY)) ? Sheet.WHITE : Sheet.color(spare.get(i)));
			HeroHud.icon(g, spare.get(i), spareX() + 4, spareY(i) + 4, 0xFFFFFFFF);
		}
		AbilityId loose = spareAt(mouseX, mouseY);
		if (loose != null && picked == null) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("skill.mcu." + loose.path()),
					Component.translatable("screen.mcu.no_key").withStyle(ChatFormatting.GOLD)), mouseX, mouseY);
		}

		if (picked != null) HeroHud.icon(g, picked, mouseX - 8, mouseY - 8, 0xFFFFFFFF);
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0 && picked == null) g.setTooltipForNextFrame(font, HeroPowers.pathName(paths().get(tab).id()), mouseX, mouseY);
		ActionSlot slot = slotAt(mouseX, mouseY);
		if (slot != null && picked == null) {
			List<Component> lines = new ArrayList<>();
			Optional<AbilityId> carried = carried(player, slot);
			carried.ifPresent(ability -> {
				lines.add(Component.translatable("skill.mcu." + ability.path()));
				lines.add(Component.translatable("skill.mcu." + ability.path() + ".desc").withStyle(ChatFormatting.GRAY));
			});
			if (new PlayerCaster(player).assigned(slot).isEmpty()) {
				lines.add(Component.translatable("screen.mcu.slot_auto").withStyle(ChatFormatting.DARK_GRAY));
			} else if (sleeps(player, slot)) {
				lines.add(Component.translatable("screen.mcu.slot_sleeps").withStyle(ChatFormatting.RED));
				now(player, slot).ifPresent(ability -> lines.add(Component.translatable("screen.mcu.slot_meanwhile",
						Component.translatable("skill.mcu." + ability.path())).withStyle(ChatFormatting.GRAY)));
			}
			g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
		}
	}

	private void human(GuiGraphicsExtractor g) {
		int w = 220, h = 54, x = (width - w) / 2, y = (height - h) / 2;
		Sheet.sheet(g, x, y, w, h);
		g.centeredText(font, Component.translatable("screen.mcu.human"), width / 2, y + 14, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("screen.mcu.human_hint"), width / 2, y + 30, Sheet.SOFT);
	}

	/** Dividers on the left, each with the first skill of the hero. */
	private void tabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int hovered = tabAt(mouseX, mouseY);
		for (int i = 0; i < paths().size(); i++) {
			HeroPath tab = paths().get(i);
			boolean open = tab.id().equals(path);
			int x = left() - (open ? TAB : TAB - 4), y = tabY(i);
			g.fill(x, y, left() + (open ? 1 : 0), y + TAB, open ? Sheet.PAPER : i == hovered ? Sheet.HOVER : Sheet.WELL);
			g.fill(x, y, left(), y + 1, Sheet.EDGE);
			g.fill(x, y + TAB - 1, left(), y + TAB, Sheet.EDGE);
			g.fill(x, y, x + (open ? 2 : 1), y + TAB, open ? tab.color() : Sheet.EDGE);
			HeroHud.icon(g, SkillTree.ofPath(tab.id()).iterator().next().id(), x + (open ? 5 : 3), y + 4, open || i == hovered ? 0xFFFFFFFF : 0xFF707070);
		}
	}

	private void header(GuiGraphicsExtractor g, HeroProgress progress, HeroPath current, int mouseX, int mouseY) {
		int x = left() + 12, y = top();
		Component respec = respecLabel();
		int rx = left() + panelWidth() - font.width(respec) - 16;
		Sheet.title(g, font, HeroPowers.pathName(path), x, y + 8, rx - x - 10, current.color());
		g.fill(x, y + 27, x + 150, y + 28, Sheet.EDGE);
		g.fill(x, y + 27, x + Math.round(150 * progress.levelProgress(path)), y + 29, current.color());
		Component level = Component.translatable("screen.mcu.level", progress.level(path));
		g.text(font, level, x, y + 33, Sheet.INK);
		int points = progress.points(path);
		if (points > 0) g.text(font, Component.translatable(points == 1 ? "screen.mcu.point" : "screen.mcu.points", points), x + font.width(level) + 10, y + 33, Sheet.SOFT);
		int faster = Math.round(100 * Mastery.cooldown(path, progress.level(path)));
		if (faster > 0) {
			Component mastery = Component.translatable("screen.mcu.mastery", faster);
			g.text(font, mastery, left() + panelWidth() - font.width(mastery) - 16, y + 33, current.color());
		}
		int color = onRespec(mouseX, mouseY) ? Sheet.REFUSED : Sheet.SOFT;
		g.text(font, respec, rx, y + 11, color);
		g.fill(rx, y + 21, rx + font.width(respec) - 1, y + 22, color == Sheet.SOFT ? Sheet.EDGE : color);
	}

	private void links(GuiGraphicsExtractor g, LocalPlayer player, int color) {
		for (SkillNode node : SkillTree.ofPath(path)) {
			for (String parentId : node.requires()) {
				SkillNode parent = SkillTree.get(parentId);
				if (!parent.path().equals(path)) continue;
				boolean open = HeroPowers.rank(player, parentId) > 0;
				int tone = !open ? Sheet.FAINT : HeroPowers.rank(player, node.id()) > 0 ? color & 0xFFFFFF | 0x80000000 : Sheet.EDGE;
				int x0 = nodeX(parent) + NODE, y0 = nodeY(parent) + NODE / 2;
				int x1 = nodeX(node), y1 = nodeY(node) + NODE / 2;
				if (y0 == y1) {
					g.fill(x0, y0, x1, y0 + 1, tone);
					continue;
				}
				int mid = (x0 + x1) / 2;
				g.fill(x0, y0, mid, y0 + 1, tone);
				g.fill(mid, Math.min(y0, y1), mid + 1, Math.max(y0, y1) + 1, tone);
				g.fill(mid + 1, y1, x1, y1 + 1, tone);
			}
		}
	}

	private void node(GuiGraphicsExtractor g, LocalPlayer player, HeroProgress progress, SkillNode node, int color, boolean told) {
		int x = nodeX(node), y = nodeY(node);
		int rank = HeroPowers.rank(player, node.id());
		boolean buyable = progress.canBuy(node);
		Sheet.plate(g, x, y, NODE, NODE, rank > 0 ? Sheet.HOVER : Sheet.WELL, 4, 0);
		Sheet.frame(g, x, y, NODE, NODE, told ? Sheet.WHITE : rank > 0 ? color : buyable ? Sheet.SOFT : Sheet.FAINT, 4, 0);
		HeroHud.icon(g, node.id(), x + 4, y + 4, rank > 0 ? 0xFFFFFFFF : buyable ? 0xFFC0C0C0 : 0xFF4C5054);
		if (node.maxRank() == 1) return;
		int from = x + (NODE - node.maxRank() * 5 + 1) / 2;
		for (int i = 0; i < node.maxRank(); i++) g.fill(from + i * 5, y + NODE + 3, from + i * 5 + 4, y + NODE + 5, i < rank ? color : Sheet.FAINT);
	}

	/** On the right, called out from the skill as on a drawing: what it does, and how to get it or put it on a key. */
	private void explain(GuiGraphicsExtractor g, LocalPlayer player, HeroProgress progress, SkillNode node, HeroPath current, int mouseX, int mouseY) {
		int fold = foldX(), x = fold + 8, w = textWidth();
		Sheet.plan(g, path, left() + panelWidth() - 100, top() + 99);
		g.fill(fold, top() + 55, fold + 1, top() + 172, Sheet.EDGE);
		int cx = nodeX(node) + NODE, cy = nodeY(node) + 2;
		for (int i = 0; i < 6; i++) g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, Sheet.SOFT);
		g.fill(cx + 6, cy - 6, fold - 4, cy - 5, Sheet.SOFT);
		g.fill(fold - 6, cy - 7, fold - 3, cy - 4, Sheet.INK);

		int y = top() + 55;
		for (var line : font.split(Component.translatable("skill.mcu." + node.id()), w)) {
			g.text(font, line, x, y, Sheet.WHITE);
			y += 10;
		}
		int rank = HeroPowers.rank(player, node.id());
		boolean ready = progress.canBuy(node), buyable = ready && node == shown; // the button is for the one clicked
		List<Component> lacks = new ArrayList<>();
		if (rank < node.maxRank() && !buyable) {
			for (String parent : node.requires()) {
				if (HeroPowers.rank(player, parent) == 0) lacks.add(Component.translatable("screen.mcu.requires", Component.translatable("skill.mcu." + parent)));
			}
			lacks.add(Component.translatable("screen.mcu.cost", node.cost(), progress.nextRankLevel(node)));
		}
		int bottom = learnY() - 4;
		int foot = buyable ? learnY() : top() + 172;
		for (int i = lacks.size() - 1; i >= 0; i--) foot -= font.split(lacks.get(i), w).size() * 10;
		boolean tip = rank > 0 && node.ability() != null;
		Component how = Component.translatable("screen.mcu.assign_tip");
		if (tip) foot -= font.split(how, w).size() * 10;
		if (node.maxRank() > 1) g.text(font, Component.translatable("screen.mcu.rank", rank, node.maxRank()), x, buyable ? bottom - 8 : foot - 12, Sheet.SOFT);
		int room = (node.maxRank() > 1 ? (buyable ? bottom - 8 : foot - 12) : foot) - y - 6;
		Sheet.paragraph(g, font, Component.translatable("skill.mcu." + node.id() + ".desc"), x, y + 2, w, room, Sheet.INK);
		for (Component lack : lacks) foot += Sheet.paragraph(g, font, lack, x, foot, w, 100, ready ? Sheet.SOFT : Sheet.REFUSED);
		if (tip) Sheet.paragraph(g, font, how, x, foot, w, 100, Sheet.SOFT);
		if (buyable) {
			Sheet.key(g, font, Component.translatable(rank > 0 ? "screen.mcu.improve" : "screen.mcu.learn", node.cost()), x, learnY(), w, 17,
					current.color(), onLearn(mouseX, mouseY));
		}
	}

	private void slots(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		ActionSlot hovered = slotAt(mouseX, mouseY);
		for (ActionSlot slot : ActionSlot.values()) {
			int x = slotX(slot), y = slotY();
			Optional<AbilityId> carried = carried(player, slot);
			boolean sleeps = sleeps(player, slot);
			Sheet.well(g, x, y, SLOT, slot == waiting || slot == hovered ? Sheet.WHITE : Sheet.EDGE,
					slot == waiting ? Sheet.WHITE : sleeps ? Sheet.REFUSED : carried.map(Sheet::color).orElse(Sheet.EDGE));
			boolean chosen = new PlayerCaster(player).assigned(slot).isPresent();
			carried.ifPresent(ability -> HeroHud.icon(g, ability, x + 4, y + 3, sleeps ? 0xFF6A5050 : chosen ? 0xFFFFFFFF : 0xFFC8C8C8));
			String key = McuKeyMappings.key(slot).getTranslatedKeyMessage().getString();
			g.centeredText(font, font.plainSubstrByWidth(key, SLOT + 8), x + SLOT / 2, y + SLOT + 3, carried.isPresent() ? Sheet.INK : Sheet.SOFT);
		}
	}

	/** The player's choice, or else whatever the worn suit or held item puts there. */
	private static Optional<AbilityId> carried(LocalPlayer player, ActionSlot slot) {
		return new PlayerCaster(player).assigned(slot).or(() -> now(player, slot));
	}

	/** What the key does right now. */
	private static Optional<AbilityId> now(LocalPlayer player, ActionSlot slot) {
		return McuCore.INPUT_ROUTER.resolve(new PlayerCaster(player), slot).map(AbilityProvider.Grant::ability);
	}

	/** The player's choice needs gear they do not have on. */
	private static boolean sleeps(LocalPlayer player, ActionSlot slot) {
		Optional<AbilityId> chosen = new PlayerCaster(player).assigned(slot);
		return chosen.isPresent() && !chosen.equals(now(player, slot));
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x(), my = event.y();
		if (path == null) return super.mouseClicked(event, doubled);
		int tab = tabAt(mx, my);
		if (tab >= 0) {
			select(paths().get(tab).id());
			click(1f);
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT && event.button() != InputConstants.MOUSE_BUTTON_RIGHT) { // a key can be a mouse button
			AbilityId pointed = picked != null ? picked : abilityAt(mx, my);
			for (ActionSlot slot : ActionSlot.values()) {
				if (pointed == null || !McuKeyMappings.key(slot).matchesMouse(event)) continue;
				assign(slot, pointed.toString());
				return true;
			}
			return super.mouseClicked(event, doubled);
		}
		ActionSlot slot = slotAt(mx, my);
		if (slot != null) {
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
				assign(slot, "");
			} else if (picked != null) {
				if (slot == pickedFrom) letGo();
				else assign(slot, picked.toString());
			} else {
				ActionSlot before = waiting;
				letGo();
				Optional<AbilityId> there = carried(minecraft.player, slot);
				if (there.isPresent()) pick(there.get(), slot);
				else if (before != slot) waiting = slot;
			}
			return true;
		}
		AbilityId spare = spareAt(mx, my);
		if (spare != null) {
			take(spare);
			return true;
		}
		SkillNode node = nodeAt(mx, my);
		if (node != null && minecraft.player != null) {
			shown = node;
			if (canAssign(node)) take(node.ability());
			else click(1f);
			return true;
		}
		if (onLearn(mx, my)) {
			send(SkillActionPayload.BUY, shown.id(), 0);
			click(1.4f);
			return true;
		}
		letGo();
		if (onRespec(mx, my)) {
			send(SkillActionPayload.RESPEC, path, 0);
			click(0.7f);
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	/** Dropped on a slot. */
	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		ActionSlot slot = slotAt(event.x(), event.y());
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && picked != null && slot != null && slot != pickedFrom) {
			assign(slot, picked.toString());
			return true;
		}
		return super.mouseReleased(event);
	}

	/** An ability was clicked: for the slot that waits for one, or to be carried to a slot. */
	private void take(AbilityId ability) {
		if (waiting != null) assign(waiting, ability.toString());
		else pick(ability, null);
	}

	private void pick(AbilityId ability, ActionSlot from) {
		letGo();
		picked = ability;
		pickedFrom = from;
		click(1.2f);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (McuKeyMappings.skillsKey().matches(event)) {
			onClose();
			return true;
		}
		AbilityId pointed = picked != null ? picked : abilityAt(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
				minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
		if (pointed != null) {
			for (ActionSlot slot : ActionSlot.values()) {
				if (!McuKeyMappings.key(slot).matches(event)) continue;
				assign(slot, pointed.toString());
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private boolean canAssign(SkillNode node) {
		return node.ability() != null && minecraft.player != null && HeroPowers.rank(minecraft.player, node.id()) > 0;
	}

	private void assign(ActionSlot slot, String ability) {
		send(SkillActionPayload.ASSIGN, ability, slot.ordinal());
		letGo();
		click(1f);
	}

	private static void send(int action, String id, int slot) {
		ClientPlayNetworking.send(new SkillActionPayload(action, id, slot));
	}

	private void click(float pitch) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
