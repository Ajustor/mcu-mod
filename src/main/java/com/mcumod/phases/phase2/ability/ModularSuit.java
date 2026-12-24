package com.mcumod.phases.phase2.ability;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The Mark 42: every part flies to its owner, or off them, on its own. The questions can be asked on both sides. */
public final class ModularSuit {

	private static final SuitDefinition SUIT = Phase2Suits.MARK_42;
	static final double RANGE = 48;
	private static final float COST = 8f;

	private ModularSuit() {
	}

	public static Set<SuitPart> worn(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) if (SuitParts.holds(player.getItemBySlot(slot(part)), SUIT, part)) parts.add(part);
		return parts;
	}

	/** On their way to that player. */
	public static Set<SuitPart> coming(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (FlyingSuitPiece flying : player.level().getEntitiesOfClass(FlyingSuitPiece.class, player.getBoundingBox().inflate(RANGE * 2),
				f -> f.wearerId() == player.getId())) {
			for (SuitPart part : SuitParts.of(flying.getItem())) if (SuitParts.holds(flying.getItem(), SUIT, part)) parts.add(part);
		}
		return parts;
	}

	/** Parts that would answer: in the inventory or on an armour stand around, for a slot no other suit holds. */
	public static Set<SuitPart> near(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		for (SuitPart part : SuitPart.values()) {
			if (!isTaken(player, part) && (!stored(player, part).isEmpty() || stand(player, part) != null)) parts.add(part);
		}
		return parts;
	}

	private static EquipmentSlot slot(SuitPart part) {
		return ArmorGantryBlockEntity.slotOf(part.piece());
	}

	/** Another suit is there: bolted on, or waiting to go back whole to its case, its pod or its post. */
	private static boolean isTaken(Player player, SuitPart part) {
		return player.getItemBySlot(slot(part)).getItem() instanceof MarkSuitPieceItem worn && worn.suit() != SUIT && worn.equipMode() != SuitEquipMode.MANUAL;
	}

	private static ItemStack stored(Player player, SuitPart part) {
		return player.getInventory().getNonEquipmentItems().stream().filter(s -> SuitParts.holds(s, SUIT, part)).findFirst().orElse(ItemStack.EMPTY);
	}

	private static ArmorStand stand(Player player, SuitPart part) {
		return player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(RANGE),
				s -> SuitParts.holds(s.getItemBySlot(slot(part)), SUIT, part)).stream().findFirst().orElse(null);
	}

	/** Everything that is not on yet. */
	static boolean callAll(ServerPlayer player) {
		Set<SuitPart> have = worn(player);
		have.addAll(coming(player));
		int delay = 0;
		boolean any = false;
		for (SuitPart part : SuitPart.values()) {
			if (have.contains(part) || !call(player, part, delay)) continue;
			delay += 4;
			any = true;
		}
		return any;
	}

	private static boolean call(ServerPlayer player, SuitPart part, int delay) {
		if (isTaken(player, part)) return false;
		ServerLevel level = player.level();
		ItemStack stack = stored(player, part);
		if (!stack.isEmpty()) {
			Vec3 from = player.position().add(scatter(level).scale(5)).add(0, 1.5, 0);
			FlyingSuitPiece.launch(level, player, SuitParts.take(stack, part), from, Vec3.ZERO, delay, true);
			return true;
		}
		ArmorStand stand = stand(player, part);
		if (stand == null) return false;
		ItemStack left = stand.getItemBySlot(slot(part)).copy();
		ItemStack taken = SuitParts.take(left, part);
		stand.setItemSlot(slot(part), left);
		FlyingSuitPiece.launch(level, player, taken, stand.position().add(0, 0.2 + part.piece().ordinal() * 0.45, 0), new Vec3(0, 0.3, 0), delay + 5, true);
		return true;
	}

	/** Off it goes, into the inventory. */
	private static void sendOff(ServerPlayer player, SuitPart part) {
		ItemStack left = player.getItemBySlot(slot(part)).copy();
		ItemStack taken = SuitParts.take(left, part);
		player.setItemSlot(slot(part), left);
		FlyingSuitPiece.launch(player.level(), player, taken, part.place(player), scatter(player.level()).scale(0.5), 14, false);
	}

	static void sendAllOff(ServerPlayer player) {
		for (SuitPart part : worn(player)) sendOff(player, part);
	}

	/** One part was picked on the panel: the server trusts nothing but the wish. */
	public static void toggle(ServerPlayer player, int index) {
		if (index < 0 || index >= SuitPart.values().length || !player.isAlive() || player.isSpectator()) return;
		if (!HeroPowers.has(player, IronManAbilities.PATH) || HeroPowers.rank(player, SuitCall.ID.path()) == 0) return;
		SuitPart part = SuitPart.values()[index];
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!pool.canAfford(ResourceType.ARC_ENERGY, COST / ArcReactor.of(player).output)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
			return;
		}
		if (worn(player).contains(part)) {
			sendOff(player, part);
		} else if (coming(player).contains(part)) {
			return;
		} else if (!call(player, part, 0)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.no_part", SuitParts.name(part)));
			return;
		}
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, -COST / ArcReactor.of(player).output));
	}

	private static Vec3 scatter(ServerLevel level) {
		double angle = level.getRandom().nextDouble() * Math.PI * 2;
		return new Vec3(Math.cos(angle), 0.5, Math.sin(angle));
	}
}
