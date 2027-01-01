package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.client.input.ShortKey;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.Ability;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ChanneledAbility;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.hud.HudSpace;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.stark.ward.Lent;
import com.mcumod.phases.symbiote.SymbioteAttachments;
import com.mcumod.phases.symbiote.SymbioteRules;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Hero HUD: gauges left of the hotbar (only the relevant ones), and the ability bar on the right edge showing what
 * each key does right now, with cooldowns. Reads synced attachments only; the same router as the server decides.
 */
public final class HeroHud {

	private static final int WIDTH = 60;
	private static final int CELL = 20;
	/** Room for the name of the key, left of its cell. */
	private static final int KEYS = 16;

	/** A gauge and when to show it. Drawn bottom to top in registration order. */
	public record Gauge(ResourceType type, int color, int alertColor, float alertBelow, BiPredicate<LocalPlayer, ResourcePool> visible) {
	}

	private static final List<Gauge> GAUGES = new ArrayList<>();

	private HeroHud() {
	}

	public static void gauge(Gauge gauge) {
		GAUGES.add(gauge);
	}

	public static void register() {
		gauge(new Gauge(ResourceType.OVERHEAT, 0xFFFFB347, 0xFFFFB347, 0f, (p, pool) -> readsReactor(p)));
		gauge(new Gauge(ResourceType.ARC_ENERGY, 0xFF5FE6FF, 0xFFFF6A3D, 0.15f, (p, pool) -> readsReactor(p)));
		gauge(new Gauge(ResourceType.STAMINA, 0xFF7BE36A, 0xFFFF6A3D, 0.2f, (p, pool) -> pool.ratio(ResourceType.STAMINA) < 1f
				|| p.isHolding(Phase1Items.VIBRANIUM_SHIELD) || p.isHolding(ThorWeaponItem::is)));
		gauge(new Gauge(HulkAbilities.RAGE, 0xFFD4FF3A, 0xFF7A8A2A, 0.5f, (p, pool) -> true));
		HudElementRegistry.addLast(McuMod.id("hero_hud"), HeroHud::extract);
	}

	private static boolean ironMan(LocalPlayer player) {
		return HeroPowers.has(player, HeroProfile.IRON_MAN) || Lent.wears(player);
	}

	/** Read by a helmet or glasses, unless they show it themselves; or felt, with a suit that has nothing to read it with. */
	private static boolean readsReactor(LocalPlayer player) {
		if (!ironMan(player) || HelmetHud.on()) return false;
		return Assistants.shows(player) || player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem worn && worn.suit().crude();
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.isSpectator()) return;
		ResourcePool pool = PlayerCaster.resources(player);
		int x = g.guiWidth() / 2 - 91 - WIDTH - 8;
		int y = g.guiHeight() - 14;
		if (!player.getOffhandItem().isEmpty()) x -= 29; // the off hand slot sits left of the hotbar
		for (Gauge gauge : GAUGES) {
			if (!pool.isEnabled(gauge.type()) || !gauge.visible().test(player, pool)) continue;
			float ratio = pool.ratio(gauge.type());
			int color = gauge.type() == ResourceType.OVERHEAT && ratio > 0.8f ? 0xFFFF4A3D
					: ratio < gauge.alertBelow() ? gauge.alertColor() : gauge.color();
			bar(g, x, y, ratio, color);
			y -= 6;
		}
		if (player.getAttached(SymbioteAttachments.FOOD) instanceof Integer food) bar(g, x, y, food / SymbioteRules.FULL, food < SymbioteRules.STARVING ? 0xFFFF4A3D : food < SymbioteRules.HUNGRY ? 0xFFFFB347 : 0xFFB9C2D6);
		abilityBar(g, mc.font, player);
	}

	/** What each key does now, or would. */
	public static Map<ActionSlot, AbilityId> shown(Player player) {
		PlayerCaster caster = new PlayerCaster(player);
		Map<ActionSlot, AbilityId> all = new EnumMap<>(ActionSlot.class);
		for (ActionSlot slot : ActionSlot.keys()) {
			McuCore.INPUT_ROUTER.resolve(caster, slot).map(AbilityProvider.Grant::ability)
					.or(() -> McuCore.INPUT_ROUTER.isTaken(caster) ? java.util.Optional.empty() : McuCore.INPUT_ROUTER.chosen(caster, slot))
					.filter(ability -> McuCore.ABILITIES.get(ability).isPresent()).ifPresent(ability -> all.put(slot, ability));
		}
		return all;
	}

	private static void abilityBar(GuiGraphicsExtractor g, Font font, LocalPlayer player) {
		PlayerCaster caster = new PlayerCaster(player);
		Map<ActionSlot, AbilityId> shown = shown(player);
		if (shown.isEmpty()) return;
		List<ActionSlot> slots = List.copyOf(shown.keySet());
		List<AbilityId> abilities = List.copyOf(shown.values());
		HudSpace.Spot spot = HudSpace.column(g.guiWidth(), g.guiHeight(), CELL + 4 + KEYS, slots.size() * (CELL + 2), MinimapBridge.covered());
		int x = spot.x() + KEYS;
		int y = spot.y();
		ChannelState channel = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		for (int i = 0; i < slots.size(); i++) {
			Ability ability = McuCore.ABILITIES.get(abilities.get(i)).orElseThrow();
			cell(g, font, caster, slots.get(i), ability, channel, x, y);
			y += CELL + 2;
		}
	}

	private static void cell(GuiGraphicsExtractor g, Font font, PlayerCaster caster, ActionSlot slot, Ability ability,
			ChannelState channel, int x, int y) {
		AbilityContext ctx = new AbilityContext(caster, slot, AbilitySource.INNATE, 1);
		AbilityCost cost = caster.adjustCost(ability, ability.cost());
		boolean usable = caster.isUnlocked(ability.id()) && ability.checkPrerequisites(ctx)
				&& (cost.resource() == null || caster.resources().canAfford(cost.resource(), cost.amount()));
		boolean active = channel.ability().equals(ability.id().toString())
				|| ability.id().equals(AgentAbilities.STEALTH) && AgentAbilities.isHidden(Minecraft.getInstance().player)
				|| ability.id().equals(com.mcumod.phases.loki.LokiPath.VANISH) && com.mcumod.phases.loki.Vanish.is(Minecraft.getInstance().player);
		boolean visor = HelmetHud.on(); // of light, like the rest of what is in there
		Sheet.plate(g, x, y, CELL, CELL, visor ? 0x50081824 : 0xD0111B26, 3, 0);
		Sheet.frame(g, x, y, CELL, CELL, active ? Sheet.WHITE : usable ? visor ? 0xC05FE6FF : Sheet.EDGE : visor ? 0x405FE6FF : Sheet.FAINT, 3, 0);
		icon(g, ability.id(), x + 2, y + 2, usable ? 0xFFFFFFFF : 0xFF5A5A5A);

		if (usable) g.fill(x, y + CELL - 1, x + CELL, y + CELL, active ? Sheet.WHITE : Sheet.color(ability.id()));
		long remaining = caster.cooldowns().remaining(ability.id().toString(), caster.gameTime());
		if (remaining > 0 && !active) {
			int h = Math.round((CELL - 2) * Math.min(1f, remaining / (float) Math.max(1, cost.cooldownTicks())));
			g.fill(x + 1, y + CELL - 1 - h, x + CELL - 1, y + CELL - 1, 0xB0000000);
		}
		if (active && ability instanceof ChanneledAbility held && held.chargeTicks() > 0) {
			float charge = Math.min(1f, (caster.gameTime() - channel.start()) / (float) held.chargeTicks());
			g.fill(x + 1, y + CELL - 3, x + 1 + Math.round((CELL - 2) * charge), y + CELL - 1, 0xFFFFFFFF);
		}
		String key = ShortKey.of(McuKeyMappings.key(slot).getTranslatedKeyMessage().getString());
		g.text(font, key, x - font.width(key) - 3, y + 6, usable ? Sheet.WHITE : Sheet.SOFT);
	}

	/** 16×16 ability icon: {@code textures/gui/ability/<id>.png}. */
	public static void icon(GuiGraphicsExtractor g, AbilityId ability, int x, int y, int tint) {
		icon(g, ability.path(), x, y, tint);
	}

	public static void icon(GuiGraphicsExtractor g, String name, int x, int y, int tint) {
		LocalPlayer player = Minecraft.getInstance().player;
		// One skill of both serums: nobody of the flawed one runs behind the shield of Captain America.
		if (name.equals(SoldierAbilities.CHARGE.path()) && player != null && HeroPowers.has(player, Serum.FLAWED)) name = "skull_charge";
		else if (name.equals(SoldierAbilities.CHARGE.path()) && player != null && HeroPowers.has(player, Serum.WINTER)) name = "winter_charge";
		Identifier texture = McuMod.id("textures/gui/ability/" + name + ".png");
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, 16, 16, 32, 32, 32, 32, tint);
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, float ratio, int color) {
		g.fill(x - 1, y - 1, x + WIDTH + 1, y + 4, 0xD0111B26);
		g.fill(x, y, x + Math.round(WIDTH * Math.clamp(ratio, 0f, 1f)), y + 3, color);
	}
}
