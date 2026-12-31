package com.mcumod.client.gui;

import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.client.input.ShortKey;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.network.RenounceRefusedPayload;
import com.mcumod.core.network.SkillActionPayload;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillMap;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import java.util.List;
import java.util.Map;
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
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Skill trees and key assignment. One tab per path the player has: nothing is shown of the other heroes, and someone
 * without any power is told they are an ordinary human. The skill pointed at, or else the last one clicked, is explained on
 * the right, with the button that learns it. The tree is a map ({@link SkillMap}): drag its background, or turn the wheel; a mark
 * on its edge leads to a skill that could be learnt further away. To put an ability on a key: drag it there,
 * click it then the slot (in any order), or point at it and press the key. That goes for the slots too, and for what has no key, after them
 * behind a rule, then out on the right when there is a lot of it. Right-click a slot to free it. An ordinary human who holds or wears something
 * that does more than there are keys has those alone. Under the map, on the left, a power can be given up: see {@link RenounceQuestion}.
 * Everything shown comes from synced attachments; clicks are only requests to the server.
 */
public class SkillScreen extends Screen {

	private static final int NODE = SkillMap.NODE;
	/** Of the title, above the map. */
	private static final int HEADER = 47;
	/** Of the keys, under it. */
	private static final int FOOTER = 44;
	/** A press that moves less than this is a click. */
	private static final double STILL = 2;
	private static final int TAB = 24;
	private static final int SLOT = 24;
	/** Between the keys and what has none, the rule in the middle. */
	private static final int ASIDE = 9;
	/** Between two of these. */
	private static final int BESIDE = 4;

	private static String lastPath;
	/** Skill last clicked, and where the map was left, by path. As long as the game runs. */
	private static final Map<String, String> LOOKED_AT = new HashMap<>();
	private static final Map<String, double[]> PLACES = new HashMap<>();

	private String path;
	/** Made for the open path and the size of the window: see {@link #map()}. */
	private SkillMap map;
	private String mapped;
	private Serum mappedFor;
	/** Mouse button holding the background of the map, or -1; and where it was last. */
	private int holding = -1;
	private double heldX, heldY;
	private boolean sliding;
	/** Ability picked up, waiting for a slot. */
	private AbilityId picked;
	/** Slot it was taken from, if any. */
	private ActionSlot pickedFrom;
	/** What has no key, looked for once a frame. */
	private List<AbilityId> spare;
	/** Empty slot clicked first, waiting for an ability. */
	private ActionSlot waiting;
	/** Whether to give the power of this tab up, asked over everything else; or null. */
	private RenounceQuestion question;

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

	/** Which of two trees a super-soldier has. */
	private Serum serum() {
		return minecraft.player == null ? Serum.ERSKINE : HeroPowers.serum(minecraft.player);
	}

	private List<SkillNode> tree(String of) {
		return minecraft.player == null ? List.of() : HeroPowers.progress(minecraft.player).tree(of);
	}

	/** Paths come and go (reactor taken off): never stay on one the player no longer has. Null for an ordinary human. */
	private void keepOwnedPath() {
		List<HeroPath> paths = paths();
		if (path == null && paths.isEmpty()) return; // whoever has none may be dragging what they hold
		if (paths.stream().noneMatch(p -> p.id().equals(path))) {
			path = paths.isEmpty() ? null : paths.getFirst().id();
			question = null;
			letGo();
		}
	}

	public void select(String newPath) {
		path = newPath;
		question = null;
		lastPath = newPath;
		letGo();
	}

	/** The server says why that power stays for now. */
	public void refused(RenounceRefusedPayload answer) {
		if (question != null && answer.path().equals(path)) question.refuse(answer.why());
	}

	private void letGo() {
		picked = null;
		pickedFrom = null;
		waiting = null;
	}

	// ------------------------------------------------------------------------------------------------ layout

	/** Room is left on both sides for the tabs and the tags. */
	private int panelWidth() {
		return path == null ? Math.min(width - 60, 280) : Math.min(width - 60, 520);
	}

	private int panelHeight() {
		return path != null ? Math.clamp(height - 14, 226, 300) : hasSlots() ? 102 : 54;
	}

	/** An ordinary human has keys only for what they hold or wear. */
	private boolean hasSlots() {
		LocalPlayer player = minecraft.player;
		return path != null || player != null && !McuCore.INPUT_ROUTER.offers(new PlayerCaster(player)).isEmpty();
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return Math.max(4, (height - panelHeight()) / 2);
	}

	private int stepX() {
		return panelWidth() < 320 ? 33 : 42;
	}

	private int mapX() {
		return left() + 1;
	}

	private int mapY() {
		return top() + HEADER;
	}

	private int mapBottom() {
		return top() + panelHeight() - FOOTER;
	}

	/** Of the open path. Another size of the window keeps the place one looks at; opening it shows the skill last looked at. */
	private SkillMap map() {
		int w = foldX() - mapX(), h = mapBottom() - mapY();
		boolean opened = map == null || !path.equals(mapped) || serum() != mappedFor;
		if (!opened && map.width == w && map.height == h && map.stepX == stepX()) return map;
		boolean seen = opened || map.shows(shown());
		map = new SkillMap(tree(path), stepX(), w, h);
		mapped = path;
		mappedFor = serum();
		if (PLACES.containsKey(path)) map.place(PLACES.get(path));
		if (seen) map.reveal(shown());
		if (opened) moved();
		return map;
	}

	private void moved() {
		PLACES.put(path, map.place());
	}

	/** Skill last clicked in this path, or its first one. */
	private SkillNode shown() {
		SkillNode last = SkillTree.get(LOOKED_AT.getOrDefault(path, ""));
		return last != null && last.isFor(serum()) ? last : first(path);
	}

	/** The sign of a hero: for whoever has the flawed serum, not what he shares with the other. */
	private SkillNode first(String of) {
		List<SkillNode> tree = tree(of);
		return tree.stream().filter(node -> node.serum() == Serum.FLAWED).findFirst().orElse(tree.getFirst());
	}

	/** What a skill does, for this hero: the same one is not always the same thing for both serums. */
	private Component about(String skill) {
		String own = "skill.mcu." + skill + "." + HeroPath.RED_SKULL.id();
		return Component.translatable(serum() == Serum.FLAWED && Language.getInstance().has(own) ? own : "skill.mcu." + skill + ".desc");
	}

	private void show(SkillNode node) {
		LOOKED_AT.put(path, node.id());
	}

	private int nodeX(SkillNode node) {
		return mapX() + map().x(node);
	}

	private int nodeY(SkillNode node) {
		return mapY() + map().y(node);
	}

	/** Of the line between the map and what is said of a skill. */
	private int foldX() {
		return left() + Math.round(panelWidth() * 0.57f);
	}

	private int textWidth() {
		return left() + panelWidth() - 8 - foldX() - 8;
	}

	private int slotX(ActionSlot slot) {
		return keysX(Math.min(spare().size(), beside())) + slot.ordinal() * (SLOT + slotGap());
	}

	private int slotGap() {
		return Math.min(11, (panelWidth() - 200) / 12);
	}

	private int keysWidth() {
		return ActionSlot.keys().size() * (SLOT + slotGap()) - slotGap();
	}

	/** The keys, and what is beside them, in the middle, or as near to it as the button on their left lets them. */
	private int keysX(int beside) {
		int total = keysWidth() + (beside == 0 ? 0 : 2 * ASIDE + beside * (NODE + BESIDE) - BESIDE);
		return Math.max(left() + footerX(), (width - total) / 2);
	}

	/** Where the keys may begin, from the edge of the sheet. */
	private int footerX() {
		return path == null ? 8 : 10 + font.width(renounceLabel()) + 8;
	}

	/** How many of those without a key there is room for beside the keys: none where what is written under them has none. */
	private int beside() {
		int room = panelWidth() - 8 - footerX() - keysWidth() - 2 * ASIDE;
		return room + ASIDE < 5 + font.width(Component.translatable("screen.mcu.without_key")) ? 0 : Math.min(6, (room + BESIDE) / (NODE + BESIDE));
	}

	private int slotY() {
		return top() + panelHeight() - 38;
	}

	private int tabY(int index) {
		return top() + 13 + index * Math.min(TAB + 3, (panelHeight() - 26) / paths().size());
	}

	private int tabAt(double mx, double my) {
		for (int i = paths().size() - 1; i >= 0; i--) if (inside(mx, my, left() - TAB, tabY(i), TAB, TAB)) return i;
		return -1;
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private SkillNode nodeAt(double mx, double my) {
		return path == null || arrowAt(mx, my) != null ? null : map().at(mx - mapX(), my - mapY());
	}

	private boolean onMap(double mx, double my) {
		return path != null && map().contains(mx - mapX(), my - mapY());
	}

	/** Towards the skills one could learn now, but does not see. */
	private List<SkillMap.Arrow> arrows() {
		LocalPlayer player = minecraft.player;
		if (player == null || path == null) return List.of();
		HeroProgress progress = HeroPowers.progress(player);
		return map().arrows(tree(path).stream().filter(progress::canBuy).toList());
	}

	private SkillMap.Arrow arrowAt(double mx, double my) {
		return arrows().stream().filter(a -> a.contains(mx - mapX(), my - mapY())).findFirst().orElse(null);
	}

	private ActionSlot slotAt(double mx, double my) {
		if (!hasSlots()) return null;
		for (ActionSlot slot : ActionSlot.keys()) {
			if (inside(mx, my, slotX(slot), slotY(), SLOT, SLOT)) return slot;
		}
		return null;
	}

	/** Middle of a skill of the open tab, on the screen. Brings it into view first. */
	public int[] centre(String skill) {
		SkillNode node = SkillTree.get(skill);
		map().reveal(node);
		moved();
		return new int[]{nodeX(node) + NODE / 2, nodeY(node) + NODE / 2};
	}

	/** The map as it is now, and its corner on the screen. */
	public SkillMap view() {
		return map();
	}

	public int[] corner() {
		return new int[]{mapX(), mapY()};
	}

	public int[] centre(ActionSlot slot) {
		return new int[]{slotX(slot) + SLOT / 2, slotY() + SLOT / 2};
	}

	public int[] centreOfRespec() {
		return new int[]{left() + panelWidth() - font.width(respecLabel()) / 2 - 16, top() + 16};
	}

	public int[] centreOfLearn() {
		return new int[]{foldX() + 8 + textWidth() / 2, learnY() + 8};
	}

	/** On no key: there are not enough of them, or the player's choices pushed it aside. First what is in no skill tree to be taken from. */
	private List<AbilityId> spare() {
		if (spare == null) spare = findSpare();
		return spare;
	}

	private List<AbilityId> findSpare() {
		LocalPlayer player = minecraft.player;
		if (player == null || !hasSlots()) return List.of();
		PlayerCaster caster = new PlayerCaster(player);
		Set<AbilityId> spare = McuCore.INPUT_ROUTER.withoutKey(caster);
		for (AbilityId offered : McuCore.INPUT_ROUTER.offers(caster)) if (SkillTree.forAbility(offered) == null) spare.add(offered);
		for (ActionSlot slot : ActionSlot.keys()) {
			carried(player, slot).ifPresent(spare::remove);
			now(player, slot).ifPresent(spare::remove); // on that key until what was put there wakes up
		}
		int out = Math.max(0, (panelHeight() - 53) / (NODE + 5));
		return spare.stream().sorted(Comparator.comparing(ability -> SkillTree.forAbility(ability) != null)).limit(beside() + out).toList();
	}

	private int spareX(int index) {
		int beside = beside();
		return index >= beside ? left() + panelWidth() + 3 : keysX(Math.min(spare().size(), beside)) + keysWidth() + 2 * ASIDE + index * (NODE + BESIDE);
	}

	private int spareY(int index) {
		int beside = beside();
		return index >= beside ? top() + 53 + (index - beside) * (NODE + 5) : slotY() + (SLOT - NODE) / 2;
	}

	/** Middle of what is offered and on no key, on the screen; null if it is not there. */
	public int[] centreOfSpare(String ability) {
		List<AbilityId> spare = spare();
		for (int i = 0; i < spare.size(); i++) if (spare.get(i).path().equals(ability)) return new int[]{spareX(i) + NODE / 2, spareY(i) + NODE / 2};
		return null;
	}

	private AbilityId spareAt(double mx, double my) {
		List<AbilityId> spare = spare();
		for (int i = 0; i < spare.size(); i++) if (inside(mx, my, spareX(i), spareY(i), NODE, NODE)) return spare.get(i);
		return null;
	}

	/** The ability under the pointer that could go on a key: a learned skill, a slot, or something without a key. */
	private AbilityId abilityAt(double mx, double my) {
		SkillNode node = nodeAt(mx, my);
		if (node != null) return canAssign(node) ? SkillTree.onKey(node) : null;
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

	private Component renounceLabel() {
		return Component.translatable("screen.mcu.renounce");
	}

	private int renounceY() {
		return slotY() + 8;
	}

	private boolean onRenounce(double mx, double my) {
		return path != null && inside(mx, my, left() + 8, renounceY() - 3, font.width(renounceLabel()) + 4, 15);
	}

	/** Middle of the button that asks whether to give this power up; of those that answer, once it is asked. */
	public int[] centreOfRenounce() {
		return new int[]{left() + 10 + font.width(renounceLabel()) / 2, renounceY() + 4};
	}

	public int[] centreOfCancel() {
		return question.centreOfCancel();
	}

	public int[] centreOfConfirm() {
		return question.centreOfConfirm();
	}

	/** The power that is about to be given up, or null. */
	public String asked() {
		return question == null ? null : path;
	}

	/** Whether a yes would be heard. */
	public boolean isAnswerable() {
		return question != null && question.isReady();
	}

	/** Why the server would not, or null. */
	public Component refusal() {
		return question == null ? null : question.refused();
	}

	private int learnY() {
		return slotY() - 31;
	}

	/** Middle of the button that learns the skill shown. */
	public int[] learnButton() {
		return new int[]{foldX() + 8 + textWidth() / 2, learnY() + 8};
	}

	private boolean onLearn(double mx, double my) {
		return minecraft.player != null && HeroPowers.progress(minecraft.player).canBuy(shown())
				&& inside(mx, my, foldX() + 8, learnY(), textWidth(), 17);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		keepOwnedPath();
		if (question == null) sheet(g, player, mouseX, mouseY);
		else {
			sheet(g, player, -1, -1); // nothing of it is pointed at through the question
			question.draw(g, font, left(), top(), panelWidth(), panelHeight(), mouseX, mouseY);
		}
	}

	private void sheet(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		spare = findSpare();
		if (path == null) {
			human(g);
			if (hasSlots()) {
				slots(g, player, mouseX, mouseY);
				over(g, player, mouseX, mouseY);
			}
			return;
		}
		HeroProgress progress = HeroPowers.progress(player);
		HeroPath current = HeroPath.byId(path).as(progress.serum());

		SkillNode hovered = sliding ? null : nodeAt(mouseX, mouseY);
		SkillNode told = hovered != null && picked == null ? hovered : shown();
		Sheet.sheet(g, left(), top(), panelWidth(), panelHeight());
		tabs(g, mouseX, mouseY);
		header(g, progress, current, mouseX, mouseY);
		g.fill(left() + 1, mapY() - 1, left() + panelWidth() - 1, mapY(), Sheet.EDGE);
		g.fill(left() + 1, mapBottom(), left() + panelWidth() - 1, mapBottom() + 1, Sheet.EDGE);
		g.fill(foldX(), mapY(), foldX() + 1, mapBottom(), Sheet.EDGE);
		g.enableScissor(mapX(), mapY(), foldX(), mapBottom());
		links(g, player, current.color());
		branches(g, progress, current.color());
		int called = callOut(g, told);
		for (SkillNode node : tree(path)) if (map().shows(node)) node(g, player, progress, node, current.color(), node == told);
		SkillMap.Arrow pointed = arrowAt(mouseX, mouseY);
		for (SkillMap.Arrow arrow : arrows()) {
			Sheet.arrow(g, mapX() + arrow.x(), mapY() + arrow.y(), arrow.width(), arrow.height(), arrow.dx(), arrow.dy(), current.color(), arrow.equals(pointed) && !sliding);
		}
		g.disableScissor();
		if (called >= 0) g.fill(foldX() - 1, called - 1, foldX() + 2, called + 2, Sheet.INK);
		explain(g, player, progress, told, current, mouseX, mouseY);
		renounce(g, mouseX, mouseY);
		slots(g, player, mouseX, mouseY);
		over(g, player, mouseX, mouseY);
	}

	private void renounce(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		boolean pointed = onRenounce(mouseX, mouseY) && picked == null;
		int x = left() + 10, y = renounceY();
		g.text(font, renounceLabel(), x, y, pointed ? Sheet.REFUSED : Sheet.SOFT);
		g.fill(x, y + 10, x + font.width(renounceLabel()) - 1, y + 11, pointed ? Sheet.REFUSED : Sheet.EDGE);
		if (pointed) tooltip(g, List.of(Component.translatable("screen.mcu.renounce_tip")), mouseX, mouseY);
	}

	/** What has no key, what is carried, and what is said of what is pointed at. */
	private void over(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		List<AbilityId> spare = spare();
		for (int i = 0; i < spare.size(); i++) {
			int x = spareX(i), y = spareY(i);
			boolean pointed = spare.get(i).equals(spareAt(mouseX, mouseY));
			Sheet.plate(g, x, y, NODE, NODE, Sheet.WELL, 4, 0);
			dashes(g, x, y, NODE, pointed ? Sheet.WHITE : Sheet.SOFT);
			HeroHud.icon(g, spare.get(i), x + 4, y + 4, pointed ? 0xFFFFFFFF : 0xFFB0B0B0);
		}
		int beside = Math.min(spare.size(), beside());
		if (beside > 0) {
			int rule = spareX(0) - ASIDE, last = spareX(beside - 1) + NODE;
			g.fill(rule, slotY() - 1, rule + 1, slotY() + SLOT + 11, Sheet.EDGE);
			Component none = Component.translatable("screen.mcu.without_key");
			int centre = Math.min((spareX(0) + last) / 2, left() + panelWidth() - 8 - font.width(none) / 2);
			g.centeredText(font, none, Math.max(centre, rule + 5 + font.width(none) / 2), slotY() + SLOT + 3, Sheet.SOFT);
		}
		AbilityId loose = spareAt(mouseX, mouseY);
		if (loose != null && picked == null) {
			tooltip(g, List.of(Component.translatable("skill.mcu." + loose.path()),
					Component.translatable("screen.mcu.no_key").withStyle(ChatFormatting.GOLD)), mouseX, mouseY);
		}

		if (picked != null) HeroHud.icon(g, picked, mouseX - 8, mouseY - 8, 0xFFFFFFFF);
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0 && picked == null) g.setTooltipForNextFrame(font, HeroPowers.pathName(player, paths().get(tab).id()), mouseX, mouseY);
		ActionSlot slot = slotAt(mouseX, mouseY);
		if (slot != null && picked == null) {
			List<Component> lines = new ArrayList<>();
			Optional<AbilityId> carried = carried(player, slot);
			carried.ifPresent(ability -> {
				lines.add(Component.translatable("skill.mcu." + ability.path()));
				lines.add(about(ability.path()).copy().withStyle(ChatFormatting.GRAY));
			});
			McuCore.INPUT_ROUTER.crouching(new PlayerCaster(player), slot).ifPresent(grant -> lines.add(Component.translatable("screen.mcu.slot_crouching",
					Component.translatable("skill.mcu." + grant.ability().path())).withStyle(ChatFormatting.GRAY)));
			if (new PlayerCaster(player).assigned(slot).isEmpty()) {
				lines.add(Component.translatable("screen.mcu.slot_auto").withStyle(ChatFormatting.DARK_GRAY));
			} else if (sleeps(player, slot)) {
				lines.add(Component.translatable("screen.mcu.slot_sleeps").withStyle(ChatFormatting.RED));
				now(player, slot).ifPresent(ability -> lines.add(Component.translatable("screen.mcu.slot_meanwhile",
						Component.translatable("skill.mcu." + ability.path())).withStyle(ChatFormatting.GRAY)));
			}
			tooltip(g, lines, mouseX, mouseY);
		}
	}

	/** On as many lines as it takes to stay in a small window, and above the keys: that is where things go. */
	private void tooltip(GuiGraphicsExtractor g, List<Component> lines, int x, int y) {
		var split = lines.stream().flatMap(line -> font.split(line, Math.min(240, width / 2)).stream()).toList();
		g.setTooltipForNextFrame(font, split, x, y < slotY() ? y : slotY() + 10 - 10 * split.size());
	}

	/** A frame with holes in it: nothing presses this. */
	private static void dashes(GuiGraphicsExtractor g, int x, int y, int size, int color) {
		for (int i = 1; i < size - 1; i += 4) {
			int end = Math.min(i + 2, size);
			if (i + 2 < size - 4) g.fill(x + i, y, x + end, y + 1, color);
			g.fill(x + i, y + size - 1, x + end, y + size, color);
			g.fill(x, y + i, x + 1, y + end, color);
			if (i > 4) g.fill(x + size - 1, y + i, x + size, y + end, color);
		}
	}

	private void human(GuiGraphicsExtractor g) {
		int y = top();
		Sheet.sheet(g, left(), y, panelWidth(), panelHeight());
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
			g.fill(x, y, x + (open ? 2 : 1), y + TAB, open ? tab.as(serum()).color() : Sheet.EDGE);
			HeroHud.icon(g, first(tab.id()).id(), x + (open ? 5 : 3), y + 4, open || i == hovered ? 0xFFFFFFFF : 0xFF707070);
		}
	}

	private void header(GuiGraphicsExtractor g, HeroProgress progress, HeroPath current, int mouseX, int mouseY) {
		int x = left() + 12, y = top();
		Component respec = respecLabel();
		int rx = left() + panelWidth() - font.width(respec) - 16;
		Sheet.title(g, font, HeroPowers.pathName(current.id()), x, y + 8, rx - x - 10, current.color());
		g.fill(x, y + 27, x + 150, y + 28, Sheet.EDGE);
		g.fill(x, y + 27, x + Math.round(150 * progress.levelProgress(path)), y + 29, current.color());
		Component level = Component.translatable("screen.mcu.level", progress.level(path));
		g.text(font, level, x, y + 33, Sheet.INK);
		int points = progress.points(path);
		int written = x + font.width(level) + 10;
		if (points > 0) {
			Component left = Component.translatable(points == 1 ? "screen.mcu.point" : "screen.mcu.points", points);
			g.text(font, left, written, y + 33, Sheet.SOFT);
			written += font.width(left) + 6;
		}
		int faster = Math.round(100 * Mastery.cooldown(path, progress.level(path)));
		if (faster > 0) {
			Component mastery = Component.translatable("screen.mcu.mastery", faster);
			if (left() + panelWidth() - font.width(mastery) - 16 < written) mastery = Component.literal("-" + faster + " %"); // the smallest window
			g.text(font, mastery, left() + panelWidth() - font.width(mastery) - 16, y + 33, current.color());
		}
		boolean fighting = HeroExperience.isFighting(minecraft.player);
		if (onRespec(mouseX, mouseY)) tooltip(g, List.of(Component.translatable(fighting ? "screen.mcu.respec_fight" : "screen.mcu.respec_tip")), mouseX, mouseY);
		int color = fighting ? Sheet.FAINT : onRespec(mouseX, mouseY) ? Sheet.REFUSED : Sheet.SOFT;
		g.text(font, respec, rx, y + 11, color);
		g.fill(rx, y + 21, rx + font.width(respec) - 1, y + 22, color == Sheet.SOFT ? Sheet.EDGE : color);
	}

	/** A rule between the trunk and the branches, and a bar beside each: in the colour of the hero once it is theirs, faint once it is closed. */
	private void branches(GuiGraphicsExtractor g, HeroProgress progress, int color) {
		String taken = progress.branch(path);
		boolean first = true;
		for (SkillNode node : tree(path)) {
			if (node.branch() == null || !node.requires().isEmpty()) continue;
			int x = nodeX(node), y = nodeY(node);
			if (first) for (int dash = x - 4; dash < foldX() - 4; dash += 6) g.fill(dash, y - 9, dash + 3, y - 8, Sheet.EDGE);
			first = false;
			g.fill(x - 5, y, x - 3, y + NODE, taken == null ? Sheet.EDGE : taken.equals(node.branch()) ? color : Sheet.FAINT);
		}
	}

	/** Name of the other way of this path, for a skill of a branch. */
	private Component otherWay(SkillNode node) {
		return tree(path).stream().filter(n -> n.branch() != null && !n.branch().equals(node.branch())).findFirst()
				.<Component>map(n -> Component.translatable("skill.mcu." + n.branch())).orElse(Component.empty());
	}

	/** Those of the skills one has over the others, where they share a way. */
	private void links(GuiGraphicsExtractor g, LocalPlayer player, int color) {
		for (int pass = 0; pass < 3; pass++) for (SkillNode node : tree(path)) {
			for (String parentId : node.requires()) {
				SkillNode parent = SkillTree.get(parentId);
				if (!parent.path().equals(path)) continue;
				int state = HeroPowers.rank(player, node.id()) > 0 ? 2 : HeroPowers.rank(player, parentId) > 0 ? 1 : 0;
				if (state != pass) continue;
				int tone = state == 0 ? Sheet.FAINT : state == 1 ? Sheet.EDGE : Sheet.dim(color);
				List<int[]> way = map().link(parent, node);
				for (int i = 1; i < way.size(); i++) {
					int x0 = mapX() + map().x(way.get(i - 1)[0]), y0 = mapY() + map().y(way.get(i - 1)[1]);
					int x1 = mapX() + map().x(way.get(i)[0]), y1 = mapY() + map().y(way.get(i)[1]);
					g.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, tone);
				}
			}
		}
	}

	/**
	 * The line from a skill to what is said of it, as on a drawing: from its upper corner, or the lower one when that is cut by
	 * the frame, or straight from its side against the fold. Returns where it meets the fold, -1 when the skill is out of the frame.
	 */
	private int callOut(GuiGraphicsExtractor g, SkillNode node) {
		if (!map().shows(node)) return -1;
		int x = nodeX(node) + NODE, y = nodeY(node), fold = foldX();
		if (x + 10 > fold) {
			int middle = (Math.max(y, mapY()) + Math.min(y + NODE, mapBottom())) / 2;
			g.fill(x, middle, fold, middle + 1, Sheet.SOFT);
			return middle;
		}
		boolean up = y - 4 > mapY() + 1;
		int from = up ? y + 2 : y + NODE - 2, bend = up ? 6 : 8, way = up ? -1 : 1;
		for (int i = 0; i < bend; i++) g.fill(x + i, from + way * i, x + i + 1, from + way * i + 1, Sheet.SOFT);
		g.fill(x + bend, from + way * bend, fold, from + way * bend + 1, Sheet.SOFT);
		return from + way * bend;
	}

	private void node(GuiGraphicsExtractor g, LocalPlayer player, HeroProgress progress, SkillNode node, int color, boolean told) {
		int x = nodeX(node), y = nodeY(node);
		int rank = HeroPowers.rank(player, node.id());
		boolean buyable = progress.canBuy(node);
		Sheet.plate(g, x, y, NODE, NODE, rank > 0 ? Sheet.HOVER : Sheet.WELL, 4, 0);
		Sheet.frame(g, x, y, NODE, NODE, told ? Sheet.WHITE : rank > 0 ? color : buyable ? Sheet.SOFT : Sheet.FAINT, 4, 0);
		HeroHud.icon(g, node.id(), x + 4, y + 4, rank > 0 ? 0xFFFFFFFF : buyable ? 0xFFC0C0C0 : progress.isClosed(node) ? 0xFF303336 : 0xFF4C5054);
		if (node.isTaught() && !progress.knows(node.knowledge())) Sheet.padlock(g, x + NODE - 10, y + NODE - 11, Sheet.INK, Sheet.WELL);
		if (node.maxRank() == 1) return;
		int from = x + (NODE - node.maxRank() * 5 + 1) / 2;
		for (int i = 0; i < node.maxRank(); i++) g.fill(from + i * 5, y + NODE + 3, from + i * 5 + 4, y + NODE + 5, i < rank ? color : Sheet.FAINT);
	}

	/** On the right: what a skill does, and how to get it or put it on a key. */
	private void explain(GuiGraphicsExtractor g, LocalPlayer player, HeroProgress progress, SkillNode node, HeroPath current, int mouseX, int mouseY) {
		int x = foldX() + 8, w = textWidth();
		Sheet.plan(g, current.id(), left() + panelWidth() - 100, slotY() - 89);

		int y = mapY() + 8;
		for (var line : font.split(Component.translatable("skill.mcu." + node.id()), w)) {
			g.text(font, line, x, y, Sheet.WHITE);
			y += 10;
		}
		int rank = HeroPowers.rank(player, node.id());
		boolean ready = progress.canBuy(node), buyable = ready && node == shown(); // the button is for the one clicked
		List<Component> lacks = new ArrayList<>();
		if (node.isTaught() && rank < node.maxRank()) {
			if (!progress.knows(node.knowledge())) lacks.add(Component.translatable("knowledge.mcu." + node.knowledge()));
			if (progress.level(path) < progress.nextRankLevel(node)) lacks.add(Component.translatable("screen.mcu.comes_at", progress.nextRankLevel(node)));
		} else if (progress.isClosed(node)) {
			lacks.add(Component.translatable("screen.mcu.branch_closed", otherWay(node)));
		} else if (rank < node.maxRank() && !buyable) {
			for (String parent : node.requires()) {
				if (HeroPowers.rank(player, parent) == 0) lacks.add(Component.translatable("screen.mcu.requires", Component.translatable("skill.mcu." + parent)));
			}
			lacks.add(Component.translatable("screen.mcu.cost", node.cost(), progress.nextRankLevel(node)));
		}
		if (node.branch() != null && progress.branch(path) == null && !otherWay(node).getString().isEmpty()) lacks.addFirst(Component.translatable("screen.mcu.branch_choice", otherWay(node)));
		int bottom = learnY() - 4;
		int foot = buyable ? learnY() : slotY() - 12;
		boolean had = rank > 0 && SkillTree.onKey(node) != null;
		int tone = ready || had || rank > 0 && node.isTaught() ? Sheet.SOFT : Sheet.REFUSED;
		if (had) lacks.add(Component.translatable("screen.mcu.assign_tip"));
		Component what = about(node.id());
		int under = lacks.stream().mapToInt(lack -> Sheet.height(font, lack, w, false)).sum() + (node.maxRank() > 1 ? 12 : 0);
		boolean tight = Sheet.height(font, what, w, true) > foot - under - y - 6; // then both are smaller, rather than one tiny
		for (Component lack : lacks) foot -= Sheet.height(font, lack, w, tight);
		if (node.maxRank() > 1) g.text(font, Component.translatable("screen.mcu.rank", rank, node.maxRank()), x, buyable ? bottom - 8 : foot - 12, Sheet.SOFT);
		int room = (node.maxRank() > 1 ? (buyable ? bottom - 8 : foot - 12) : foot) - y - 6;
		Sheet.paragraph(g, font, what, x, y + 2, w, room, Sheet.INK);
		for (Component lack : lacks) foot += Sheet.paragraph(g, font, lack, x, foot, w, Sheet.height(font, lack, w, tight), tone);
		if (buyable) {
			Sheet.key(g, font, Component.translatable(rank > 0 ? "screen.mcu.improve" : "screen.mcu.learn", node.cost()), x, learnY(), w, 17,
					current.color(), onLearn(mouseX, mouseY));
		}
	}

	private void slots(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		ActionSlot hovered = slotAt(mouseX, mouseY);
		for (ActionSlot slot : ActionSlot.keys()) {
			int x = slotX(slot), y = slotY();
			Optional<AbilityId> carried = carried(player, slot);
			boolean sleeps = sleeps(player, slot);
			Sheet.well(g, x, y, SLOT, slot == waiting || slot == hovered ? Sheet.WHITE : Sheet.EDGE,
					slot == waiting ? Sheet.WHITE : sleeps ? Sheet.REFUSED : carried.map(Sheet::color).orElse(Sheet.EDGE));
			boolean chosen = new PlayerCaster(player).assigned(slot).isPresent();
			carried.ifPresent(ability -> HeroHud.icon(g, ability, x + 4, y + 3, sleeps ? 0xFF6A5050 : chosen ? 0xFFFFFFFF : 0xFFC8C8C8));
			String key = ShortKey.of(McuKeyMappings.key(slot).getTranslatedKeyMessage().getString());
			g.centeredText(font, font.plainSubstrByWidth(key, SLOT + 8), x + SLOT / 2, y + SLOT + 3, carried.isPresent() ? Sheet.INK : Sheet.SOFT);
		}
	}

	/** The player's choice, or else whatever the worn suit or held item puts there. */
	private static Optional<AbilityId> carried(LocalPlayer player, ActionSlot slot) {
		return McuCore.INPUT_ROUTER.chosen(new PlayerCaster(player), slot).or(() -> now(player, slot));
	}

	/** What the key does right now. */
	private static Optional<AbilityId> now(LocalPlayer player, ActionSlot slot) {
		return McuCore.INPUT_ROUTER.standing(new PlayerCaster(player), slot).map(AbilityProvider.Grant::ability);
	}

	/** The player's choice needs gear they do not have on. */
	private static boolean sleeps(LocalPlayer player, ActionSlot slot) {
		Optional<AbilityId> chosen = McuCore.INPUT_ROUTER.chosen(new PlayerCaster(player), slot);
		return chosen.isPresent() && !chosen.equals(now(player, slot));
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x(), my = event.y();
		if (question != null) {
			answer(event);
			return true;
		}
		if (!hasSlots()) return super.mouseClicked(event, doubled);
		int tab = tabAt(mx, my);
		if (tab >= 0) {
			select(paths().get(tab).id());
			click(1f);
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT && event.button() != InputConstants.MOUSE_BUTTON_RIGHT) { // a key can be a mouse button
			AbilityId pointed = picked != null ? picked : abilityAt(mx, my);
			for (ActionSlot slot : ActionSlot.keys()) {
				if (pointed == null || !McuKeyMappings.key(slot).matchesMouse(event)) continue;
				assign(slot, pointed.toString());
				return true;
			}
			if (event.button() == InputConstants.MOUSE_BUTTON_MIDDLE && onMap(mx, my) && nodeAt(mx, my) == null) {
				hold(event);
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
		if (path == null) {
			letGo();
			return super.mouseClicked(event, doubled);
		}
		SkillMap.Arrow arrow = arrowAt(mx, my);
		if (arrow != null) {
			show(arrow.node());
			map().look(arrow.node());
			moved();
			click(1f);
			return true;
		}
		SkillNode node = nodeAt(mx, my);
		if (node != null && minecraft.player != null) {
			show(node);
			if (canAssign(node)) take(SkillTree.onKey(node));
			else click(1f);
			return true;
		}
		if (onLearn(mx, my)) {
			send(SkillActionPayload.BUY, shown().id(), 0);
			click(1.4f);
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && onMap(mx, my)) {
			hold(event);
			return true;
		}
		letGo();
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && onRenounce(mx, my)) {
			question = new RenounceQuestion(HeroPath.byId(path).as(serum()), HeroPowers.pathName(minecraft.player, path));
			click(0.8f);
			return true;
		}
		if (onRespec(mx, my)) {
			if (HeroExperience.isFighting(minecraft.player)) return true;
			send(SkillActionPayload.RESPEC, path, 0);
			click(0.7f);
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	private void answer(MouseButtonEvent event) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return;
		if (question.onCancel(event.x(), event.y())) {
			question = null;
			click(1f);
		} else if (question.confirms(event.x(), event.y())) {
			send(SkillActionPayload.RENOUNCE, path, 0);
			click(0.6f);
		}
	}

	/** The background of the map: what is held stays held, unless this turns out to be a mere click. */
	private void hold(MouseButtonEvent event) {
		holding = event.button();
		heldX = event.x();
		heldY = event.y();
		sliding = false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (path == null || holding != event.button()) return super.mouseDragged(event, dx, dy);
		if (!sliding && Math.hypot(event.x() - heldX, event.y() - heldY) < STILL) return true;
		sliding = true;
		slide(event.x() - heldX, event.y() - heldY);
		heldX = event.x();
		heldY = event.y();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sideways, double up) {
		if (question != null || !onMap(mx, my)) return super.mouseScrolled(mx, my, sideways, up);
		boolean shift = minecraft.hasShiftDown();
		slide((shift ? sideways + up : sideways) * NODE, shift ? 0 : up * NODE);
		return true;
	}

	private void slide(double dx, double dy) {
		map().drag(dx, dy);
		moved();
	}

	/** Dropped on a slot. */
	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (holding == event.button()) {
			if (!sliding && holding == InputConstants.MOUSE_BUTTON_LEFT) letGo();
			holding = -1;
			sliding = false;
			return true;
		}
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
		if (question != null) { // whichever it is, nothing is given up by a key
			if (event.isEscape() || event.isConfirmation()) {
				question = null;
				click(1f);
			}
			return true;
		}
		AbilityId pointed = picked != null ? picked : abilityAt(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
				minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
		if (pointed != null) {
			for (ActionSlot slot : ActionSlot.keys()) {
				if (!McuKeyMappings.key(slot).matches(event)) continue;
				assign(slot, pointed.toString());
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private boolean canAssign(SkillNode node) {
		return SkillTree.onKey(node) != null && minecraft.player != null && HeroPowers.rank(minecraft.player, node.id()) > 0;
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
