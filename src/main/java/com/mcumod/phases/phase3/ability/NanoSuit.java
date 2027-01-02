package com.mcumod.phases.phase3.ability;

import com.mcumod.phases.phase2.entity.Restraint;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.phases.ultron.SelfRepair;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;

/**
 * The suits of nanites. They flow out of the reactor and back, one part at a time if one likes, and mend themselves: that much
 * the Mark 50 and the Mark 85 have in common. The nanites of the Mark 50 also make a weapon out of the right arm, all of it out
 * of one store, so one has to choose; the Mark 85 has {@link Mark85Weapons}.
 */
public final class NanoSuit {

	/** What is left to build with. Kept while the suit is away. */
	public static final ResourceType NANITES = ResourceType.register(new ResourceType("nanites", 100f, 0.07f, true, false));

	/** In the order the key goes through them, which is also what is sent: new ones at the end. */
	public enum Weapon {
		BLADE, SHIELD, CANNON, HAMMER, CLAMPS, SENTRIES;

		public final AbilityId id = AbilityId.mcu("nano_" + name().toLowerCase(java.util.Locale.ROOT));
		private static final Weapon[] ALL = values();

		public static Weapon of(Player player) {
			return ALL[Math.floorMod(player.getAttachedOrElse(McuAttachments.NANO_WEAPON, 0), ALL.length)];
		}
	}

	public static final AbilityId SWITCH = AbilityId.mcu("nano_switch");
	public static final AbilityId REPAIR = AbilityId.mcu("nano_repair");
	/** The big thrusters on the back. They also come out on their own when it flies fast. */
	public static final AbilityId BOOST = AbilityId.mcu("nano_boost");

	/** Ticks it takes to cover the body, and to leave it. */
	public static final int FORM = 28, FOLD = 22;
	public static final double BLADE_RANGE = 4, BLADE_ANGLE = 60, CANNON_RANGE = 40, HAMMER_RADIUS = 5, CLAMP_RANGE = 20, SENTRY_RANGE = 32, SENTRY_ANGLE = 35;
	/** The floating cannons: how many, when the first one fires and the time between two. */
	public static final int SENTRIES = 4, SENTRY_AIM = 7, SENTRY_RHYTHM = 3;
	private static final int CLAMPED = 100, BOOSTED = 12;
	/** When each volley began, and until when each one rams what is in their way. Server only. */
	private static final Map<ServerPlayer, Integer> VOLLEYS = new WeakHashMap<>(), RAMS = new WeakHashMap<>();
	private static final float PER_DAMAGE = 1.2f, GUARD_COS = 0.35f;

	/** Ticks one part takes on its own, both ways. */
	public static final int PART = 14;
	private static final int ALL_PARTS = (1 << SuitPart.values().length) - 1;
	private static final float PART_COST = 8f;
	/** Nanites a part is made of: they are in the store again once it is put away. */
	public static final float PART_NANITES = 4f;
	/** What it covers, on each of its pieces: seen where the suit is not, and still some protection there. */
	private static final DataComponentType<ItemContainerContents> OVER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("worn_over"),
			DataComponentType.<ItemContainerContents>builder().persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());
	/** When each part on its way back will be in the housing. */
	private static final Map<ServerPlayer, int[]> LEAVING = new WeakHashMap<>();

	/** When those taking it off will be out of it. */
	private static final Map<ServerPlayer, Integer> FOLDING = new WeakHashMap<>();

	private NanoSuit() {
	}

	static void register(AbilityRegistry registry) {
		HeroHealth.add("mark50", 12);
		SuitTraits.add("mark50", SuitTraits.flight(0.085f, 0.45f, true, 0.1));
		registry.register(new Blade());
		registry.register(new Shield());
		registry.register(new Cannon());
		registry.register(new Hammer());
		registry.register(new Clamps());
		registry.register(new Sentries());
		registry.register(new Boost());
		registry.register(new Switch());
		registry.register(new Repair());
		NanoMatter.register();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !guards(player, source, amount));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(FOLDING.keySet())) folding(player);
			for (ServerPlayer player : List.copyOf(LEAVING.keySet())) leaving(player);
			for (ServerPlayer player : List.copyOf(VOLLEYS.keySet())) volley(player);
			for (ServerPlayer player : List.copyOf(RAMS.keySet())) ram(player);
		});
	}

	private static final SuitPiece[] FROM_THE_CHEST = {SuitPiece.CHEST, SuitPiece.HELMET, SuitPiece.LEGS, SuitPiece.BOOTS};

	/** Which one they wear, be it a single part of it; null for none. Never two at once: the chest is asked first. */
	public static SuitDefinition suit(Player player) {
		for (SuitPiece piece : FROM_THE_CHEST) {
			if (player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn && isNano(worn.suit())) return worn.suit();
		}
		return null;
	}

	public static boolean isNano(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.NANOTECH;
	}

	/** The one the panel is about: worn, or the first that would come out of its housing. Null for none. */
	public static SuitDefinition called(Player player) {
		SuitDefinition worn = suit(player);
		if (worn != null) return worn;
		ItemStack housing = SuitCarrierItem.find(player, s -> isNano(((SuitCarrierItem) s.getItem()).suit()) && SuitCarrierItem.isLoaded(s));
		return housing.isEmpty() ? null : ((SuitCarrierItem) housing.getItem()).suit();
	}

	/** That piece of the suit they wear. */
	public static boolean wears(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit(player);
	}

	/** That very suit, with all of these parts of it, and none of them on its way back. */
	public static boolean has(Player player, SuitDefinition suit, SuitPart... parts) {
		if (suit(player) != suit) return false;
		for (SuitPart part : parts) if (isLeaving(player, part) || !SuitParts.holds(player.getItemBySlot(slot(part)), suit, part)) return false;
		return true;
	}

	/** Parts, as bits, that the key of a chestplate is made out of: a whole arm for some. 0 when the usual rule holds. */
	public static int madeOf(SuitDefinition suit, ActionSlot slot) {
		int right = SuitPart.RIGHT_ARM.bit() | SuitPart.RIGHT_GLOVE.bit(), left = SuitPart.LEFT_ARM.bit() | SuitPart.LEFT_GLOVE.bit();
		if (suit == Phase3Suits.MARK_50) return slot == ActionSlot.SLOT_6 ? right : 0;
		if (suit == Phase3Suits.MARK_85) return slot == ActionSlot.SECONDARY ? right : slot == ActionSlot.SLOT_6 ? left : 0;
		return 0;
	}

	private static EquipmentSlot slot(SuitPart part) {
		return ArmorGantryBlockEntity.slotOf(part.piece());
	}

	public static Set<SuitPart> worn(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		SuitDefinition suit = suit(player);
		if (suit == null) return parts;
		for (SuitPart part : SuitPart.values()) if (SuitParts.holds(player.getItemBySlot(slot(part)), suit, part)) parts.add(part);
		return parts;
	}

	public static boolean isLeaving(Player player, SuitPart part) {
		return (player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) & 1 << part.ordinal()) != 0;
	}

	/** Some of it is on, but not all. */
	public static boolean isMissing(Player player) {
		int on = worn(player).size();
		return on > 0 && on < SuitPart.values().length;
	}

	private static ItemStack housing(Player player, SuitDefinition suit, Predicate<ItemStack> which) {
		return SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && which.test(s));
	}

	private static ItemStack housingOf(Player player, SuitDefinition suit, SuitPart part) {
		return housing(player, suit, s -> SuitCarrierItem.contents(s).stream().anyMatch(piece -> SuitParts.holds(piece, suit, part)));
	}

	/** Parts that would come. */
	public static Set<SuitPart> near(Player player) {
		EnumSet<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
		SuitDefinition suit = ArcReactor.inChest(player) == ArcReactor.NANOTECH ? called(player) : null;
		if (suit == null) return parts;
		for (SuitPart part : SuitPart.values()) if (!isBolted(player, part) && !housingOf(player, suit, part).isEmpty()) parts.add(part);
		return parts;
	}

	private static boolean isBolted(Player player, SuitPart part) {
		return MarkSuitPieceItem.isStationOnly(player.getItemBySlot(slot(part)));
	}

	/** One layer underneath and no more. */
	private static boolean fits(ServerPlayer player, SuitPiece piece) {
		return wears(player, piece) || player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).isEmpty() || UnderSuit.get(player, piece).isEmpty();
	}

	/** All of that suit, and not over another one of nanites. */
	public static boolean fits(ServerPlayer player, SuitDefinition suit) {
		SuitDefinition worn = suit(player);
		if (worn != null && worn != suit) return false;
		for (SuitPiece piece : SuitPiece.values()) if (!fits(player, piece)) return false;
		return true;
	}

	/** What is worn under that piece, or an empty stack. */
	public static ItemStack below(ItemStack piece) {
		ItemContainerContents over = piece.get(OVER);
		return over == null ? ItemStack.EMPTY : over.nonEmptyItemCopyStream().findFirst().orElse(ItemStack.EMPTY);
	}

	/** Off the body it is itself again. */
	public static void lift(ItemStack piece) {
		if (piece.remove(OVER) != null && SuitParts.isShare(piece)) SuitParts.refresh(piece);
	}

	/** Right after its parts have changed: where there are none, one is protected by what is underneath. */
	private static void cover(ServerPlayer player, SuitPiece piece) {
		ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), under = UnderSuit.get(player, piece);
		if (!wears(player, piece)) return;
		if (under.isEmpty()) {
			worn.remove(OVER);
			return;
		}
		worn.set(OVER, ItemContainerContents.fromItems(List.of(under)));
		if (!SuitParts.isShare(worn)) return;
		double bare = 1 - SuitParts.share(worn);
		List<ItemAttributeModifiers.Entry> all = new ArrayList<>(worn.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers());
		for (ItemAttributeModifiers.Entry below : under.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			double amount = below.modifier().amount() * bare;
			for (ItemAttributeModifiers.Entry same : List.copyOf(all)) {
				if (!same.modifier().id().equals(below.modifier().id()) || !same.attribute().equals(below.attribute()) || same.modifier().operation() != below.modifier().operation()) continue;
				amount += same.modifier().amount();
				all.remove(same);
			}
			all.add(new ItemAttributeModifiers.Entry(below.attribute(), new AttributeModifier(below.modifier().id(), amount, below.modifier().operation()), below.slot(), below.display()));
		}
		worn.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(all));
	}

	/** The weapons of the Mark 50 answer: they are made out of the whole right arm. */
	public static boolean armed(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) && has(player, Phase3Suits.MARK_50, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);
	}

	// ------------------------------------------------------------------------------------------------ on and off

	/** All of these at once, over whatever is worn. Clients see it spread. */
	public static void form(ServerPlayer player, List<ItemStack> pieces) {
		int parts = 0;
		for (ItemStack stack : pieces) {
			if (!(stack.getItem() instanceof MarkSuitPieceItem item)) continue;
			lift(stack);
			parts += SuitParts.of(stack).size();
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(item.piece());
			ItemStack before = player.getItemBySlot(slot).copy();
			if (wears(player, item.piece())) { // the rest of the chestplate
				lift(before);
				ItemStack whole = SuitParts.join(before, stack);
				if (whole.isEmpty()) give(player, stack.copy());
				else player.setItemSlot(slot, whole);
				cover(player, item.piece());
				continue;
			}
			player.setItemSlot(slot, stack.copy());
			if (!before.isEmpty() && !UnderSuit.keep(player, item.piece(), before)) give(player, before);
			cover(player, item.piece());
		}
		spend(player, parts * PART_NANITES);
		if (ReactorTaps.call(player, parts)) return; // heard as they come out, after the taps
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.9f);
	}

	/** Negative: they come back. */
	static void spend(ServerPlayer player, float nanites) {
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).add(NANITES, -nanites));
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.drop(stack, true, Prediction.SERVER_ONLY);
	}

	/** One part was picked on the panel: the server trusts nothing but the wish. */
	public static void toggle(ServerPlayer player, int index) {
		if (index < 0 || index >= SuitPart.values().length || !player.isAlive() || player.isSpectator() || FOLDING.containsKey(player)) return;
		if (!HeroPowers.has(player, IronManAbilities.PATH) || HeroPowers.rank(player, SuitCall.ID.path()) == 0) return;
		SuitPart part = SuitPart.values()[index];
		if (isLeaving(player, part)) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float cost = PART_COST / ArcReactor.worth(player);
		String refused = !pool.canAfford(ResourceType.ARC_ENERGY, cost) ? "message.mcu.cast.not_enough_resource" : worn(player).contains(part) ? withdraw(player, part) : call(player, part);
		if (refused != null) {
			player.sendOverlayMessage(Component.translatable(refused, SuitParts.name(part)));
			return;
		}
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.ARC_ENERGY, -cost));
	}

	/** Out of the housing. Null, or why not. */
	private static String call(ServerPlayer player, SuitPart part) {
		if (ArcReactor.inChest(player) != ArcReactor.NANOTECH) return "message.mcu.nano_reactor";
		if (player.getAttachedOrCreate(McuAttachments.RESOURCES).get(NANITES) < PART_NANITES) return "message.mcu.cast.not_enough_resource";
		if (isBolted(player, part)) return "message.mcu.carrier_busy";
		if (!fits(player, part.piece())) return "message.mcu.carrier_layers";
		SuitDefinition suit = called(player);
		ItemStack housing = suit == null ? ItemStack.EMPTY : housingOf(player, suit, part);
		if (housing.isEmpty()) return "message.mcu.no_part";
		List<ItemStack> pieces = SuitCarrierItem.contents(housing);
		ItemStack from = pieces.stream().filter(s -> SuitParts.holds(s, suit, part)).findFirst().orElseThrow();
		ItemStack taken = SuitParts.take(from, part);
		pieces.removeIf(ItemStack::isEmpty);
		SuitCarrierItem.setContents(player, housing, pieces);
		form(player, List.of(taken));
		return null;
	}

	/** It starts flowing back. */
	private static String withdraw(ServerPlayer player, SuitPart part) {
		if (housing(player, suit(player), s -> true).isEmpty()) return "message.mcu.no_carrier";
		LEAVING.computeIfAbsent(player, p -> new int[SuitPart.values().length])[part.ordinal()] = player.level().getServer().getTickCount() + PART;
		player.setAttached(McuAttachments.NANO_FOLDING, player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) | 1 << part.ordinal());
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.4f, 2f);
		return null;
	}

	private static void leaving(ServerPlayer player) {
		int[] due = LEAVING.get(player);
		int now = player.level().getServer().getTickCount(), left = 0;
		boolean gone = player.isRemoved() || !player.isAlive() || FOLDING.containsKey(player);
		for (SuitPart part : SuitPart.values()) {
			int at = due[part.ordinal()];
			if (at == 0) continue;
			if (now == at && !gone) putAway(player, part);
			// The word that it is over comes after the news that it is no longer there: no flash of a finished part.
			if (gone || now >= at + 3) due[part.ordinal()] = 0;
			else left |= 1 << part.ordinal();
		}
		if (left == 0) LEAVING.remove(player);
		if (!FOLDING.containsKey(player) && player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) != left) player.setAttached(McuAttachments.NANO_FOLDING, left);
	}

	private static void putAway(ServerPlayer player, SuitPart part) {
		SuitDefinition suit = suit(player);
		ItemStack housing = housing(player, suit, s -> SuitCarrierItem.contents(s).stream().noneMatch(piece -> SuitParts.holds(piece, suit, part)));
		if (housing.isEmpty() || !worn(player).contains(part)) return; // it stays on
		EquipmentSlot slot = slot(part);
		ItemStack rest = player.getItemBySlot(slot).copy();
		lift(rest);
		ItemStack taken = SuitParts.take(rest, part);
		List<ItemStack> pieces = SuitCarrierItem.contents(housing);
		ItemStack other = pieces.stream().filter(s -> !SuitParts.join(s, taken).isEmpty()).findFirst().orElse(ItemStack.EMPTY);
		if (other.isEmpty()) pieces.add(taken);
		else pieces.set(pieces.indexOf(other), SuitParts.join(other, taken));
		SuitCarrierItem.setContents(player, housing, pieces);
		player.setItemSlot(slot, rest);
		spend(player, -PART_NANITES);
		if (rest.isEmpty()) UnderSuit.update(player);
		else cover(player, part.piece());
	}

	/** Starts taking it off. False when nothing of that suit is worn. */
	public static boolean fold(ServerPlayer player, SuitDefinition suit) {
		if (suit(player) != suit) return false;
		if (FOLDING.putIfAbsent(player, player.level().getServer().getTickCount() + FOLD) == null) {
			player.setAttached(McuAttachments.NANO_FOLDING, ALL_PARTS);
			player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7f, 1.9f);
		}
		return true;
	}

	private static void folding(ServerPlayer player) {
		boolean gone = player.isRemoved() || !player.isAlive();
		if (!gone && player.level().getServer().getTickCount() < FOLDING.get(player)) return;
		FOLDING.remove(player);
		// Without its housing it stays on.
		int parts = worn(player).size();
		if (!gone && parts > 0 && SuitCarrierItem.storeNow(player, suit(player))) spend(player, -parts * PART_NANITES);
		player.setAttached(McuAttachments.NANO_FOLDING, 0);
	}

	/** Ticks between two mends in the housing, the wear each takes away, and how much more with what the core of Ultron taught. */
	private static final int HOUSED = 100, MENDS = 20, TAUGHT = 3;

	/** Made of nanites: never mends itself while it is worn. */
	public static boolean isNanites(SuitDefinition suit) {
		return suit.equipMode() == SuitEquipMode.NANOTECH || suit == Phase3Suits.IRON_SPIDER;
	}

	/** Batched every period. */
	public static void update(ServerPlayer player) {
		int parts = worn(player).size();
		boolean on = parts > 0 && HeroPowers.has(player, IronManAbilities.PATH);
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(NANITES) != on) player.setAttached(McuAttachments.RESOURCES, pool = pool.setEnabled(NANITES, on));
		// What does not cover the body is there for the rest: up to twice as fast.
		if (on && parts < SuitPart.values().length) player.setAttached(McuAttachments.RESOURCES, pool = pool.add(NANITES, (SuitPart.values().length - parts) * 0.1f));
		if (player.tickCount % HOUSED < Phase1SuitRules.PERIOD) mendHoused(player);
	}

	/** Out on the body they have better to do: what was torn only closes once they are back in the housing, the most worn piece first. */
	private static void mendHoused(ServerPlayer player) {
		ItemStack housing = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit().equipMode() == SuitEquipMode.NANOTECH
				&& SuitCarrierItem.contents(s).stream().anyMatch(ItemStack::isDamaged));
		if (housing.isEmpty()) return;
		List<ItemStack> inside = SuitCarrierItem.contents(housing);
		ItemStack worst = inside.stream().max(java.util.Comparator.comparingInt(ItemStack::getDamageValue)).orElseThrow();
		worst.setDamageValue(Math.max(0, worst.getDamageValue() - (SelfRepair.has(player) ? MENDS * TAUGHT : MENDS)));
		SuitCarrierItem.setContents(player, housing, inside);
	}

	/** The most worn piece of the suit; empty when it is as new. */
	private static ItemStack worst(Player player) {
		ItemStack worst = ItemStack.EMPTY;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			if (wears(player, piece) && worn.getDamageValue() > (worst.isEmpty() ? 0 : worst.getDamageValue())) worst = worn;
		}
		return worst;
	}

	private static AbilityCost nanites(float amount, float heat, int cooldown) {
		return new AbilityCost(NANITES, amount, heat, cooldown);
	}

	// ------------------------------------------------------------------------------------------------ weapons

	private abstract static class Made extends PlayerAbility {
		private final Weapon weapon;

		Made(Weapon weapon, AbilityCost cost) {
			super(weapon.id, IronManAbilities.PATH, cost);
			this.weapon = weapon;
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player) && Weapon.of(player) == weapon;
		}
	}

	private static final class Blade extends Made {
		Blade() {
			super(Weapon.BLADE, nanites(4f, 0f, 9));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, BLADE_RANGE, BLADE_ANGLE)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 11f, 0.55f));
				Combat.knock(e, player.getLookAngle(), 0.25, 0.08);
			}
			return true;
		}
	}

	/** Held up, it stops everything from the front and pays for it in nanites. */
	private static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(Weapon.SHIELD.id, IronManAbilities.PATH, nanites(3f, 0f, 15), nanites(0.2f, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player) && Weapon.of(player) == Weapon.SHIELD;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player); // lowered when the weapon changes or the suit leaves
		}
	}

	/** The shield takes that blow. One it cannot pay for goes through, and there is no shield left. */
	private static boolean guards(ServerPlayer player, DamageSource source, float damage) {
		ChannelState held = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		Vec3 from = source.getSourcePosition();
		if (!held.ability().equals(Weapon.SHIELD.id.toString()) || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
		Vec3 to = from.subtract(player.position()).multiply(1, 0, 1).normalize();
		if (to.dot(Vec3.directionFromRotation(0f, player.getYRot())) < GUARD_COS) return false;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float price = damage * PER_DAMAGE;
		player.setAttached(McuAttachments.RESOURCES, pool.add(NANITES, -price));
		boolean enough = pool.get(NANITES) >= price;
		player.level().playSound(null, player.blockPosition(), enough ? SoundEvents.SHIELD_BLOCK.value() : SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 1.3f);
		return enough;
	}

	private static final class Cannon extends Made {
		Cannon() {
			super(Weapon.CANNON, nanites(14f, 12f, 35));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.alongBeam(player, Combat.lookEnd(player, CANNON_RANGE), 0.8)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 18f, 0.38f));
				Combat.knock(e, player.getLookAngle(), 1.1, 0.25);
			}
			IronManAbilities.recoil(player, 0.3);
			return true;
		}
	}

	private static final class Hammer extends Made {
		Hammer() {
			super(Weapon.HAMMER, nanites(12f, 4f, 45));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inRadius(player, hammerFalls(player), HAMMER_RADIUS)) {
				e.hurtServer(level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 14f, 0.55f));
				Combat.knock(e, e.position().subtract(player.position()), 0.7, 0.55);
			}
			return true;
		}
	}

	public static Vec3 hammerFalls(Player player) {
		return player.position().add(Vec3.directionFromRotation(0f, player.getYRot()).scale(1.8));
	}

	/** Pincers close on the feet of whoever is ahead, and hold them there. */
	private static final class Clamps extends Made {
		Clamps() {
			super(Weapon.CLAMPS, nanites(16f, 3f, 140));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = Restraint.aimed(player, CLAMP_RANGE);
			if (target == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			target.hurtServer(level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, 4f, 0.5f));
			if (target.isAlive()) Restraint.hold(level, target, false, CLAMPED);
			return true;
		}
	}

	/** Four small cannons leave the shoulders and fire one after another, each at another enemy as long as there are enough. */
	private static final class Sentries extends Made {
		Sentries() {
			super(Weapon.SENTRIES, nanites(18f, 10f, 90));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			VOLLEYS.put(player, level.getServer().getTickCount());
			return true;
		}
	}

	private static void volley(ServerPlayer player) {
		int since = player.level().getServer().getTickCount() - VOLLEYS.get(player) - SENTRY_AIM, shot = since / SENTRY_RHYTHM;
		if (shot >= SENTRIES || !player.isAlive() || player.isRemoved() || !armed(player)) {
			VOLLEYS.remove(player);
			return;
		}
		if (since < 0 || since % SENTRY_RHYTHM != 0) return;
		List<LivingEntity> targets = Combat.inCone(player, SENTRY_RANGE, SENTRY_ANGLE);
		if (targets.isEmpty()) return;
		LivingEntity target = targets.get(shot % targets.size());
		Combat.burn(target, player.level(), player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, 7f, 0.4f));
		Combat.knock(target, player.getLookAngle(), 0.3, 0.05);
	}

	/** One burst of the thrusters on the back: whoever is in the way is thrown aside. */
	private static final class Boost extends PlayerAbility {
		Boost() {
			super(BOOST, IronManAbilities.PATH, nanites(10f, 8f, 60));
		}

		@Override
		protected boolean canUse(Player player) {
			return thrusts(player) && !player.isInWater();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			IronManAbilities.launch(player, player.getLookAngle().scale(player.getAbilities().flying ? 3 : 1.8).add(0, player.onGround() ? 0.35 : 0, 0));
			FallGuard.protect(player, 100);
			RAMS.put(player, level.getServer().getTickCount() + BOOSTED);
			return true;
		}
	}

	/** Made of nanites, with enough of them on the feet and on the back to change shape, see {@code FlightBoost}. */
	public static boolean reshapes(Player player) {
		SuitDefinition suit = suit(player);
		return suit != null && isNano(suit) && has(player, suit, SuitPart.TORSO, SuitPart.BOOTS);
	}

	/** Has something on the back to make them from. */
	public static boolean thrusts(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH) && has(player, Phase3Suits.MARK_50, SuitPart.TORSO);
	}

	private static void ram(ServerPlayer player) {
		if (player.level().getServer().getTickCount() >= RAMS.get(player) || !player.isAlive() || player.isRemoved()) {
			RAMS.remove(player);
			return;
		}
		for (LivingEntity e : Combat.around(player, player.getBoundingBox().inflate(0.9))) {
			if (e.hurtServer(player.level(), player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 9f, 0.5f)))
				Combat.knock(e, player.getLookAngle(), 1.2, 0.4);
		}
	}

	/** Next weapon; the one before when crouching. */
	private static final class Switch extends PlayerAbility {
		Switch() {
			super(SWITCH, IronManAbilities.PATH, AbilityCost.free(4));
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int next = Math.floorMod(Weapon.of(player).ordinal() + (player.isShiftKeyDown() ? -1 : 1), Weapon.ALL.length);
			player.setAttached(McuAttachments.NANO_WEAPON, next);
			player.sendOverlayMessage(Component.translatable("skill.mcu." + Weapon.ALL[next].id.path()));
			return true;
		}
	}

	private static final class Repair extends PlayerAbility {
		Repair() {
			super(REPAIR, IronManAbilities.PATH, nanites(45f, 0f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, IronManAbilities.PATH) && !worn(player).isEmpty() && player.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) != ALL_PARTS;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (worst(player).isEmpty() && player.getHealth() >= player.getMaxHealth()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.nothing_to_repair"));
				return false;
			}
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				if (wears(player, piece)) worn.setDamageValue(Math.max(0, worn.getDamageValue() - Math.round(worn.getMaxDamage() * 0.3f)));
			}
			player.heal(8f);
			return true;
		}
	}
}
