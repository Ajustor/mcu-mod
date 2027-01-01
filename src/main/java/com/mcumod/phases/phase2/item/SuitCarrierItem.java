package com.mcumod.phases.phase2.item;

import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase3.ability.StonePouch;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.station.PodCalls;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.ward.Wards;
import com.mcumod.phases.stark.ward.Gifts;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * What a suit is kept in: the Mark V suitcase, the Mark VII bracelets, the beacon of the Hulkbuster. It holds the real pieces, with their wear and
 * enchantments. Using it puts the suit on; using it again (or empty, with the pieces around) stores them back.
 */
public class SuitCarrierItem extends Item {

	private static final int COOLDOWN = 40;

	private int cooldown() {
		return switch (suit.equipMode()) {
			case SUITCASE -> CaseSequence.LENGTH;
			case POD -> PodSequence.LENGTH;
			default -> COOLDOWN;
		};
	}

	private final SuitDefinition suit;

	public SuitCarrierItem(Properties properties, SuitDefinition suit) {
		super(properties);
		this.suit = suit;
	}

	public SuitDefinition suit() {
		return suit;
	}

	public static boolean isLoaded(ItemStack carrier) {
		return carrier.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isPresent();
	}

	public static List<ItemStack> contents(ItemStack carrier) {
		return new ArrayList<>(carrier.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList());
	}

	/** Wherever it is carried. */
	public static void setContents(ServerPlayer player, ItemStack carrier, List<ItemStack> pieces) {
		ItemStack before = carrier.copy();
		boolean isWorn = !player.getInventory().contains(s -> s == carrier);
		carrier.set(DataComponents.CONTAINER, pieces.isEmpty() ? ItemContainerContents.EMPTY : ItemContainerContents.fromItems(pieces));
		if (isWorn) Gear.replace(player, before, carrier);
	}

	/** First carrier like that: in the hands, worn, then anywhere in the inventory. */
	public static ItemStack find(Player player, Predicate<ItemStack> which) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack held = player.getItemInHand(hand);
			if (held.getItem() instanceof SuitCarrierItem && which.test(held)) return held;
		}
		ItemStack worn = Gear.find(player, s -> s.getItem() instanceof SuitCarrierItem && which.test(s));
		if (!worn.isEmpty()) return worn;
		return player.getInventory().getNonEquipmentItems().stream()
				.filter(s -> s.getItem() instanceof SuitCarrierItem && which.test(s)).findFirst().orElse(ItemStack.EMPTY);
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack mine, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess hand) {
		return StonePouch.click(mine, held, slot, click, player, hand);
	}

	@Override
	public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
		return StonePouch.image(stack);
	}

	/** What is left in the suit folded in there would be forgotten otherwise. */
	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		GauntletStones inside = StonePouch.stones(stack);
		if (inside == null) return;
		lines.accept(Component.translatable("tooltip.mcu.suit_stones", Integer.bitCount(inside.set()), GauntletStones.STONES).withStyle(ChatFormatting.GOLD));
		StonePouch.describe(stack, lines);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer server) toggle(server, player.getItemInHand(hand));
		return suit.equipMode() == SuitEquipMode.SUITCASE ? InteractionResult.CONSUME : InteractionResult.SUCCESS; // that arm has a movement of its own
	}

	/** Puts the suit on or stores it. False, with a word to the player, when neither can be done. */
	public static boolean toggle(ServerPlayer player, ItemStack carrier) {
		if (!(carrier.getItem() instanceof SuitCarrierItem item) || player.getCooldowns().isOnCooldown(carrier)) return false;
		if (Wards.of(player) != null) return refuse(player, "message.mcu.suit_ward.lent"); // in it, or about to be
		// Nanites take a moment to flow back: NanoSuit stores them at the end.
		if (item.suit.equipMode() == SuitEquipMode.NANOTECH && !isLoaded(carrier) && NanoSuit.fold(player, item.suit)) return true;
		return item.move(player, carrier);
	}

	/** Puts it on or stores it, at once. */
	private boolean move(ServerPlayer player, ItemStack carrier) {
		if (SuitCarrier.isPlaying(player)) return false; // one at a time around the same body
		ItemStack before = carrier.copy();
		boolean isWorn = !player.getInventory().contains(s -> s == carrier);
		boolean done = isLoaded(carrier) ? deploy(player, carrier) : store(player, carrier);
		if (done && isWorn) Gear.replace(player, before, carrier);
		if (done) player.getCooldowns().addCooldown(carrier, cooldown());
		return done;
	}

	/** The empty carrier of that suit takes it back now. */
	public static boolean storeNow(ServerPlayer player, SuitDefinition suit) {
		ItemStack carrier = find(player, s -> ((SuitCarrierItem) s.getItem()).suit == suit && !isLoaded(s));
		return !carrier.isEmpty() && ((SuitCarrierItem) carrier.getItem()).move(player, carrier);
	}

	private boolean deploy(ServerPlayer player, ItemStack carrier) {
		boolean given = Gifts.isFor(contents(carrier), player);
		ArcReactor own = contents(carrier).stream().map(SuitReactor::get).filter(Objects::nonNull).findFirst().orElse(null);
		if (!HeroPowers.has(player, IronManAbilities.PATH) && !HeroPowers.opens(player, own) && !given) return refuse(player, "message.mcu.carrier_reactor");
		// Its frame hides the reactor of the suit underneath, and has none.
		if (suit == Phase2Suits.HULKBUSTER && ArcReactor.inChest(player) == null) return refuse(player, "message.mcu.no_reactor");
		for (SuitPiece piece : SuitPiece.values()) {
			if (MarkSuitPieceItem.isStationOnly(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))) return refuse(player, "message.mcu.carrier_busy");
		}
		boolean nano = suit.equipMode() == SuitEquipMode.NANOTECH;
		if (nano ? !NanoSuit.fits(player, suit) : UnderSuit.isFull(player)) return refuse(player, "message.mcu.carrier_layers");
		if (suit == Phase2Suits.HULKBUSTER && !Hulkbuster.wearsAll(player, Phase2Suits.MARK_43)) return refuse(player, "message.mcu.carrier_mark43");
		if (nano && !given && ArcReactor.inChest(player) != ArcReactor.NANOTECH) return refuse(player, "message.mcu.nano_reactor");
		List<ItemStack> pieces = carrier.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
		carrier.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		if (nano) NanoSuit.form(player, pieces);
		else SuitCarrier.deliver(player.level(), player, suit, pieces);
		return true;
	}

	private boolean store(ServerPlayer player, ItemStack carrier) {
		// Half a suit in the carrier and the other half landing on what was underneath: no.
		if (SuitCarrier.isDelivering(player)) return refuse(player, "message.mcu.carrier_coming");
		if (suit == PodStationBlockEntity.SUIT && PodCalls.fetch(player)) return true; // to its ramp, if it has one
		List<ItemStack> pieces = new ArrayList<>(), off = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			if (!suit.pieces().contains(piece)) continue;
			Item wanted = Phase1Items.piece(suit, piece);
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			if (player.getItemBySlot(slot).is(wanted)) {
				ItemStack worn = player.getItemBySlot(slot).copy();
				NanoSuit.lift(worn);
				pieces.add(worn);
				off.add(worn);
				player.setItemSlot(slot, ItemStack.EMPTY);
				continue;
			}
			player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(wanted)).findFirst().ifPresent(s -> {
				NanoSuit.lift(s);
				pieces.add(s.split(1));
			});
		}
		SuitSentry standing = pieces.isEmpty() ? SuitSentry.left(player, suit) : null;
		if (standing != null && PodCalls.fetch(player.level(), standing)) return true;
		if (standing != null && (suit == Phase2Suits.HULKBUSTER || !standing.isBusy())) {
			List<ItemStack> apart = standing.takeApart();
			SuitCarrier.takeAway(player.level(), player, suit, standing, apart);
			carrier.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(apart));
			return true;
		}
		if (pieces.isEmpty() && suit == PodStationBlockEntity.SUIT && PodCalls.call(player) instanceof Boolean comes) return comes;
		if (pieces.isEmpty()) return refuse(player, "message.mcu.carrier_empty");
		carrier.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
		UnderSuit.update(player);
		if (suit == Phase2Suits.HULKBUSTER) wearAgain(player, Phase2Suits.MARK_43);
		if (suit.equipMode() == SuitEquipMode.SUITCASE || suit.equipMode() == SuitEquipMode.POD) SuitCarrier.fold(player.level(), player, suit, off);
		else if (suit.equipMode() != SuitEquipMode.NANOTECH) SuitCarrier.takeAway(player.level(), player, suit);
		return true;
	}

	/** For a Hulkbuster put on with an older version, which sent the suit underneath to the inventory. */
	private static void wearAgain(ServerPlayer player, SuitDefinition under) {
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			if (!player.getItemBySlot(slot).isEmpty()) continue;
			player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Phase1Items.piece(under, piece))).findFirst()
					.ifPresent(s -> player.setItemSlot(slot, s.split(1)));
		}
	}

	private static boolean refuse(ServerPlayer player, String message) {
		player.sendOverlayMessage(Component.translatable(message));
		return false;
	}
}
