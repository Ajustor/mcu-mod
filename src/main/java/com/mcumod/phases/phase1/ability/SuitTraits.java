package com.mcumod.phases.phase1.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.component.DataComponents;
import java.util.WeakHashMap;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What sets one suit apart from the next besides its weapons. One table, read from the piece that does the job: the
 * boots for flight, the chestplate for the rest.
 *
 * @param flySpeed vanilla creative flight is 0.05
 * @param drain    share of the usual energy a tick of flight costs
 * @param steady   thrusters of its own keep it still: firing in the air does not push it back
 * @param walk     bonus to walking speed
 * @param ices     freezes up at high altitude (Mark II)
 * @param aquatic  made to walk and work in deep water (Mark VI)
 * @param openBack hits from behind hurt more (Mark I)
 */
public record SuitTraits(float flySpeed, float drain, boolean steady, double walk, boolean ices, boolean aquatic, boolean openBack) {

	public static final float WALK_IN_THE_AIR = 0.05f;
	private static final SuitTraits PLAIN = flight(WALK_IN_THE_AIR, 1f, false, 0);
	private static final Map<String, SuitTraits> TABLE = new HashMap<>();
	private static final Identifier FRAME = McuMod.id("suit_frame");
	private static final Identifier OPEN_HELMET = McuMod.id("open_helmet");
	/** The helmet each player opened. */
	private static final Map<ServerPlayer, Item> OPENED = new WeakHashMap<>();
	private static final float FROM_BEHIND = 1.5f;
	/** Those of Iron Man that water still gets into: the Mark VI is the first to keep it out. */
	private static final Set<String> LEAKS = Set.of("mark1", "mark2", "mark3", "mark4", "mark5");

	static {
		add("mark1", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, false, false, true));
		add("mark2", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, true, false, false));
		add("mark4", flight(WALK_IN_THE_AIR, 1f, false, 0.12));
		add("mark6", new SuitTraits(WALK_IN_THE_AIR, 1f, false, 0, false, true, false));
		add("mark7", flight(0.055f, 0.6f, true, 0));
		add("mark8", flight(0.065f, 0.6f, true, 0.12));
		add("mark9", flight(0.07f, 0.6f, true, 0.12));
		add("mark10", flight(0.12f, 0.6f, true, 0.12));
	}

	public static void add(String suit, SuitTraits traits) {
		TABLE.put(suit, traits);
	}

	public static SuitTraits flight(float speed, float drain, boolean steady, double walk) {
		return new SuitTraits(speed, drain, steady, walk, false, false, false);
	}

	/** Traits of whatever suit that piece belongs to. */
	public static SuitTraits of(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn
				? TABLE.getOrDefault(worn.suit().id(), PLAIN) : PLAIN;
	}

	public static void update(ServerPlayer player) {
		SuitTraits suit = of(player, SuitPiece.CHEST);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, FRAME, suit.walk > 0, suit.walk, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, FRAME, suit.aquatic, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SUBMERGED_MINING_SPEED, FRAME, suit.aquatic, 0.8, Operation.ADD_VALUE);
		helmet(player);
		// Short: water comes in soon after the helmet opens.
		if (isWatertight(player)) player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 25, 0, true, false, false));
		if (player.isUsingItem() && isSwallowed(player.getUseItem()) && isFaceShut(player)) player.stopUsingItem();
	}

	/** Behind the closed helmet of a suit of Iron Man: nothing gets to the mouth. */
	public static boolean isFaceShut(Player player) {
		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		return helmet.getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered() && !SuitParts.isShare(helmet)
				&& !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
	}

	/** Eaten or drunk. */
	public static boolean isSwallowed(ItemStack stack) {
		Consumable how = stack.get(DataComponents.CONSUMABLE);
		return how != null && (how.animation() == ItemUseAnimation.EAT || how.animation() == ItemUseAnimation.DRINK);
	}

	/** Said by the server alone. */
	public static void askToOpen(Player player) {
		if (player instanceof ServerPlayer one) one.sendOverlayMessage(Component.translatable("message.mcu.helmet_eat",
				com.mcumod.phases.symbiote.Symbiote.lives(player) && !com.mcumod.phases.symbiote.Symbiote.isArmoured(player) ? Component.keybind("key.sneak").append(" + ").append(Component.keybind("key.mcu.helmet")) : Component.keybind("key.mcu.helmet")));
	}

	/** One breathes under water in it: whole and closed, from the Mark VI on, or airtight. */
	public static boolean isWatertight(Player player) {
		return Vacuum.airtight(player) || isFaceShut(player) && player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem worn && !LEAKS.contains(worn.suit().id())
				&& Oxygen.complete(player, worn.suit()) && player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) == 0;
	}

	/** Opens or closes the helmet, whatever the suit or costume; it stays worn. False without one. */
	public static boolean toggleHelmet(ServerPlayer player) {
		Item helmet = player.getItemBySlot(EquipmentSlot.HEAD).getItem();
		if (!(helmet instanceof MarkSuitPieceItem)) return false;
		boolean open = !player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		OPENED.remove(player); // who came back from death is equal to who died: the key kept would be the dead one, soon forgotten
		if (open) OPENED.put(player, helmet);
		player.setAttached(McuAttachments.HELMET_OPEN, open);
		helmet(player);
		return true;
	}

	/** An open helmet protects nothing. Another one always comes closed. */
	private static void helmet(ServerPlayer player) {
		boolean open = player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false);
		ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
		if (open && !worn.is(OPENED.getOrDefault(player, Items.AIR))) {
			player.setAttached(McuAttachments.HELMET_OPEN, false);
			open = false;
		}
		double armor = open ? worn.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(Attributes.ARMOR, 0, EquipmentSlot.HEAD) : 0;
		HeroStats.set(player, Attributes.ARMOR, OPEN_HELMET, armor > 0, -armor, Operation.ADD_VALUE);
	}

	/** Damage once the weak spots of the suit are taken into account. */
	public static float exposed(Player player, DamageSource source, float damage) {
		Vec3 from = source.getSourcePosition();
		if (from == null || !of(player, SuitPiece.CHEST).openBack) return damage;
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1).normalize();
		return to.dot(Vec3.directionFromRotation(0f, player.getYRot())) < -0.3 ? damage * FROM_BEHIND : damage;
	}
}
