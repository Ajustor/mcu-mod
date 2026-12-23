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
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import java.util.ArrayList;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import java.util.List;
import java.util.Optional;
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
 * without any power is told they are an ordinary human. Click a node to learn it. To put an ability on a key: hover
 * it and press the key, or click it then click one of the eight slots. Right-click a slot to free it.
 * Everything shown comes from synced attachments; clicks are only requests to the server.
 */
public class SkillScreen extends Screen {

	private static final int NODE = 24;
	private static final int STEP_X = 62;
	private static final int STEP_Y = 44;
	private static final int TAB_H = 18;
	private static final int SLOT = 24;

	private static String lastPath;

	private String path;
	/** Ability picked up with a click, waiting for a slot. */
	private AbilityId picked;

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
			picked = null;
		}
	}

	public void select(String newPath) {
		path = newPath;
		lastPath = newPath;
		picked = null;
	}

	// ------------------------------------------------------------------------------------------------ layout

	private int panelWidth() {
		return Math.min(width - 16, 340);
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return Math.max(8, (height - 226) / 2);
	}

	private int nodeX(SkillNode node) {
		int columns = SkillTree.ofPath(path).stream().mapToInt(SkillNode::column).max().orElse(0);
		return left() + (panelWidth() - columns * STEP_X - NODE) / 2 + node.column() * STEP_X;
	}

	private int nodeY(SkillNode node) {
		return top() + TAB_H + 30 + node.row() * STEP_Y;
	}

	private int slotX(ActionSlot slot) {
		int gap = 6;
		int total = ActionSlot.values().length * (SLOT + gap) - gap;
		return (width - total) / 2 + slot.ordinal() * (SLOT + gap);
	}

	private int slotY() {
		return top() + 226 - SLOT - 12;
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

	private int tabWidth() {
		return Math.min(110, panelWidth() / Math.max(1, paths().size()));
	}

	private String respecLabel() {
		return Component.translatable("screen.mcu.respec").getString();
	}

	private boolean onRespec(double mx, double my) {
		int w = font.width(respecLabel()) + 8;
		return inside(mx, my, left() + panelWidth() - w - 6, top() + TAB_H + 7, w, 13);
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

		g.fill(left(), top(), left() + panelWidth(), top() + 226, 0xE0121519);
		g.outline(left(), top(), panelWidth(), 226, current.color());
		tabs(g, mouseX, mouseY);
		header(g, progress, current, mouseX, mouseY);
		links(g, player);
		for (SkillNode node : SkillTree.ofPath(path)) node(g, player, progress, node, current.color());
		slots(g, player, mouseX, mouseY);

		if (picked != null) HeroHud.icon(g, picked, mouseX - 8, mouseY - 8, 0xFFFFFFFF);
		SkillNode hovered = nodeAt(mouseX, mouseY);
		if (hovered != null && picked == null) g.setComponentTooltipForNextFrame(font, tooltip(player, progress, hovered), mouseX, mouseY);
		ActionSlot slot = slotAt(mouseX, mouseY);
		if (slot != null && picked == null) {
			List<Component> lines = new ArrayList<>();
			lines.add(new PlayerCaster(player).assigned(slot)
					.map(ability -> Component.translatable("skill.mcu." + ability.path()))
					.orElseGet(() -> Component.translatable("screen.mcu.slot_auto").withStyle(ChatFormatting.GRAY)));
			carried(player, slot).ifPresent(ability -> lines.add(Component.translatable("skill.mcu." + ability.path() + ".desc").withStyle(ChatFormatting.GRAY)));
			g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
		}
	}

	private void human(GuiGraphicsExtractor g) {
		int w = 220, h = 54, x = (width - w) / 2, y = (height - h) / 2;
		g.fill(x, y, x + w, y + h, 0xE0121519);
		g.outline(x, y, w, h, 0xFF6A6F75);
		g.centeredText(font, Component.translatable("screen.mcu.human"), width / 2, y + 14, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("screen.mcu.human_hint").withStyle(ChatFormatting.GRAY), width / 2, y + 30, 0xFFB0B0B0);
	}

	private void tabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = left();
		for (HeroPath tab : paths()) {
			boolean selected = tab.id().equals(path);
			boolean hover = inside(mouseX, mouseY, x, top(), tabWidth(), TAB_H);
			g.fill(x + 1, top() + 1, x + tabWidth() - 1, top() + TAB_H, selected ? 0xFF2A3036 : hover ? 0xFF20252A : 0xFF171B1F);
			if (selected) g.fill(x + 1, top() + TAB_H - 2, x + tabWidth() - 1, top() + TAB_H, tab.color());
			Component name = HeroPowers.pathName(tab.id());
			float fit = Math.min(1f, (tabWidth() - 6f) / font.width(name)); // long names shrink rather than being cut
			g.pose().pushMatrix();
			g.pose().translate(x + tabWidth() / 2f, top() + 9 - 4 * fit);
			g.pose().scale(fit);
			g.centeredText(font, name, 0, 0, tab.color());
			g.pose().popMatrix();
			x += tabWidth();
		}
	}

	private void header(GuiGraphicsExtractor g, HeroProgress progress, HeroPath current, int mouseX, int mouseY) {
		int x = left() + 8;
		int y = top() + TAB_H + 6;
		int level = progress.level(path);
		g.text(font, Component.translatable("screen.mcu.level", level, progress.points(path)), x, y, 0xFFFFFFFF);
		int barY = y + 11;
		g.fill(x, barY, x + 150, barY + 3, 0xFF2A3036);
		g.fill(x, barY, x + Math.round(150 * progress.levelProgress(path)), barY + 3, current.color());
		String respec = respecLabel();
		int w = font.width(respec) + 8;
		int rx = left() + panelWidth() - w - 6;
		g.fill(rx, y + 1, rx + w, y + 14, onRespec(mouseX, mouseY) ? 0xFF5A2A2A : 0xFF2A3036);
		g.text(font, respec, rx + 4, y + 4, 0xFFE0E0E0);
	}

	private void links(GuiGraphicsExtractor g, LocalPlayer player) {
		for (SkillNode node : SkillTree.ofPath(path)) {
			for (String parentId : node.requires()) {
				SkillNode parent = SkillTree.get(parentId);
				if (!parent.path().equals(path)) continue;
				int color = HeroPowers.rank(player, parentId) > 0 ? 0xFFB0B8C0 : 0xFF3A4046;
				int x0 = nodeX(parent) + NODE, y0 = nodeY(parent) + NODE / 2;
				int x1 = nodeX(node), y1 = nodeY(node) + NODE / 2;
				int mid = (x0 + x1) / 2;
				g.horizontalLine(x0, mid, y0, color);
				g.verticalLine(mid, Math.min(y0, y1), Math.max(y0, y1), color);
				g.horizontalLine(mid, x1, y1, color);
			}
		}
	}

	private void node(GuiGraphicsExtractor g, LocalPlayer player, HeroProgress progress, SkillNode node, int color) {
		int x = nodeX(node), y = nodeY(node);
		int rank = HeroPowers.rank(player, node.id());
		boolean buyable = progress.canBuy(node);
		g.fill(x, y, x + NODE, y + NODE, rank > 0 ? 0xFF2A3036 : 0xFF171B1F);
		g.outline(x, y, NODE, NODE, rank > 0 ? color : buyable ? 0xFFFFFFFF : 0xFF3A4046);
		HeroHud.icon(g, node.id(), x + 4, y + 4, rank > 0 ? 0xFFFFFFFF : buyable ? 0xFFB0B0B0 : 0xFF505050);
		if (node.maxRank() > 1) {
			g.centeredText(font, rank + "/" + node.maxRank(), x + NODE / 2, y + NODE + 2, rank > 0 ? 0xFFFFFFFF : 0xFF8A8A8A);
		}
	}

	private void slots(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		g.centeredText(font, Component.translatable("screen.mcu.assign_hint").withStyle(ChatFormatting.GRAY),
				width / 2, slotY() - 12, 0xFFB0B0B0);
		for (ActionSlot slot : ActionSlot.values()) {
			int x = slotX(slot), y = slotY();
			g.fill(x, y, x + SLOT, y + SLOT, 0xFF171B1F);
			g.outline(x, y, SLOT, SLOT, slotAt(mouseX, mouseY) == slot ? 0xFFFFFFFF : 0xFF4A5056);
			boolean chosen = new PlayerCaster(player).assigned(slot).isPresent();
			carried(player, slot).ifPresent(ability -> HeroHud.icon(g, ability, x + 4, y + 4, chosen ? 0xFFFFFFFF : 0xFF8A8A8A));
			String key = McuKeyMappings.key(slot).getTranslatedKeyMessage().getString();
			g.centeredText(font, font.plainSubstrByWidth(key, SLOT + 4), x + SLOT / 2, y + SLOT + 2, 0xFFE0E0E0);
		}
	}

	/** What the key does right now: the player's choice, or else whatever the worn suit or held item puts there. */
	private static Optional<AbilityId> carried(LocalPlayer player, ActionSlot slot) {
		PlayerCaster caster = new PlayerCaster(player);
		return caster.assigned(slot).or(() -> McuCore.INPUT_ROUTER.resolve(caster, slot).map(AbilityProvider.Grant::ability));
	}

	private List<Component> tooltip(LocalPlayer player, HeroProgress progress, SkillNode node) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("skill.mcu." + node.id()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
		lines.add(Component.translatable("skill.mcu." + node.id() + ".desc").withStyle(ChatFormatting.GRAY));
		int rank = HeroPowers.rank(player, node.id());
		if (rank < node.maxRank()) {
			int level = progress.nextRankLevel(node);
			lines.add(Component.translatable("screen.mcu.cost", node.cost(), level)
					.withStyle(progress.canBuy(node) ? ChatFormatting.GREEN : ChatFormatting.RED));
			for (String parent : node.requires()) {
				if (HeroPowers.rank(player, parent) == 0) {
					lines.add(Component.translatable("screen.mcu.requires", Component.translatable("skill.mcu." + parent))
							.withStyle(ChatFormatting.RED));
				}
			}
		} else if (node.ability() != null) {
			lines.add(Component.translatable("screen.mcu.assign_tip").withStyle(ChatFormatting.AQUA));
		}
		return lines;
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x(), my = event.y();
		if (path == null) return super.mouseClicked(event, doubled);
		int tab = (int) ((mx - left()) / tabWidth());
		if (inside(mx, my, left(), top(), panelWidth(), TAB_H) && tab < paths().size()) {
			select(paths().get(tab).id());
			click(1f);
			return true;
		}
		ActionSlot slot = slotAt(mx, my);
		if (slot != null) {
			if (event.button() == 1) assign(slot, "");
			else if (picked != null) assign(slot, picked.toString());
			picked = null;
			return true;
		}
		SkillNode node = nodeAt(mx, my);
		if (node != null && minecraft.player != null) {
			if (HeroPowers.progress(minecraft.player).canBuy(node)) {
				send(SkillActionPayload.BUY, node.id(), 0);
				click(1.4f);
			} else if (canAssign(node)) {
				picked = node.ability();
				click(1.2f);
			}
			return true;
		}
		picked = null;
		if (onRespec(mx, my)) {
			send(SkillActionPayload.RESPEC, path, 0);
			click(0.7f);
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (McuKeyMappings.skillsKey().matches(event)) {
			onClose();
			return true;
		}
		SkillNode hovered = nodeAt(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
				minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
		if (hovered != null && canAssign(hovered)) {
			for (ActionSlot slot : ActionSlot.values()) {
				if (!McuKeyMappings.key(slot).matches(event)) continue;
				assign(slot, hovered.ability().toString());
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
