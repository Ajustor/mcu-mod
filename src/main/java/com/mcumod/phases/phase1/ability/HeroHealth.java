package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Health lent by a suit, or by the powers of Thor: the better of the two. The bar keeps its proportion when it grows or
 * shrinks, so that putting a suit on and off neither heals nor kills.
 */
public final class HeroHealth {

	private static final Identifier SUIT = McuMod.id("suit_health");
	private static final Identifier THOR = McuMod.id("thor_health");
	private static final int ASGARDIAN = 20;
	/** Points of the whole suit. */
	private static final Map<String, Integer> SUITS = new HashMap<>();
	/** Players already met since they joined or came back to life. */
	private static final Set<ServerPlayer> MET = Collections.newSetFromMap(new WeakHashMap<>());

	static {
		add("prototype_rig", 4);
		add("mark1", 10);
		add("mark2", 12);
		add("mark3", 14);
		add("mark4", 14);
		add("mark5", 8);
		add("mark6", 16);
		add("mark7", 18);
		add("mark8", 18);
		add("mark9", 18);
		add("mark10", 20);
		com.mcumod.phases.phase1.item.Costumes.registerHealth();
	}

	private HeroHealth() {
	}

	public static void add(String suit, int points) {
		SUITS.put(suit, points);
	}

	/** What the pieces worn right now give. */
	private static int ofSuit(ServerPlayer player) {
		double points = 0;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (!(stack.getItem() instanceof MarkSuitPieceItem worn)) continue;
			points += SUITS.getOrDefault(worn.suit().id(), 0) * share(piece, worn.suit().pieces().size()) * SuitParts.share(stack);
		}
		return (int) Math.round(points);
	}

	private static double share(SuitPiece piece, int pieces) {
		if (pieces <= 2) return 0.5; // the prototype: chest and boots
		double all = pieces == 3 ? 0.8 : 1; // no helmet
		return switch (piece) {
			case CHEST -> 0.4 / all;
			case LEGS -> 0.25 / all;
			case HELMET -> 0.2;
			case BOOTS -> 0.15 / all;
		};
	}

	/** @param others the other changes to the body, so that all of them keep the proportion */
	public static void update(ServerPlayer player, Runnable others) {
		float health = player.getHealth(), before = player.getMaxHealth();
		others.run();
		int suit = ofSuit(player);
		int thor = HeroPowers.has(player, ThorAbilities.PATH) && !HulkAbilities.isHulk(player) ? Math.max(0, ASGARDIAN - suit) : 0;
		HeroStats.set(player, Attributes.MAX_HEALTH, SUIT, suit > 0, suit, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MAX_HEALTH, THOR, thor > 0, thor, Operation.ADD_VALUE);
		if (!player.isAlive()) return;
		float after = player.getMaxHealth();
		Float saved = player.getAttached(McuAttachments.HEALTH);
		if (MET.add(player) && saved != null) {
			// The game reads health before these bonuses are back, and cuts it to the ordinary bar.
			player.setHealth(Math.min(after, health < before ? health : Math.max(health, saved)));
		} else if (after != before) {
			player.setHealth(health * after / before);
		}
		if (saved == null || saved != player.getHealth()) player.setAttached(McuAttachments.HEALTH, player.getHealth());
	}
}
