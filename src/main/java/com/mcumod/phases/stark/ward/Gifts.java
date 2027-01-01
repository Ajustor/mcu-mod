package com.mcumod.phases.stark.ward;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.core.Leaving;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A suit given for good, unlike one that is {@link Lent}. Each piece says who it was given to: on them it works without the
 * path of Iron Man, as it is, with neither its skills nor its experience. On anybody else it is a suit like any other.
 */
public final class Gifts {

	private static final DataComponentType<UUID> TO = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("suit_gift"),
			DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());

	private record Offer(UUID from, String suit, int until) {
	}

	/** By whom it was made to. */
	private static final Map<UUID, Offer> OFFERS = new HashMap<>();

	private Gifts() {
	}

	/** While registries are open. */
	static void register() {
		HeroPowers.given = player -> isFor(player.getItemBySlot(EquipmentSlot.CHEST), player) && !HulkAbilities.isHulk(player);
		Leaving.listen(player -> {
			OFFERS.remove(player.getUUID());
			OFFERS.values().removeIf(offer -> offer.from.equals(player.getUUID()));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> OFFERS.clear());
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu").then(Commands.literal("gift")
				.then(Commands.literal("accept").executes(c -> answer(c.getSource().getPlayerOrException(), true) ? 1 : 0))
				.then(Commands.literal("refuse").executes(c -> answer(c.getSource().getPlayerOrException(), false) ? 1 : 0)))));
	}

	/** That piece was given to that player. */
	public static boolean isFor(ItemStack piece, Player player) {
		return player.getUUID().equals(piece.get(TO));
	}

	public static boolean isFor(List<ItemStack> pieces, Player player) {
		return pieces.stream().anyMatch(piece -> isFor(piece, player));
	}

	// ------------------------------------------------------------------------------------------------ who

	/** Whom they would give something to: the nearest they look at. Null for nobody. Both sides. */
	public static Player facing(Player player) {
		return player.level().players().stream().filter(one -> one != player && one.isAlive() && !one.isSpectator() && !one.isInvisibleTo(player)
				&& GiftRules.faces(player.getEyePosition(), player.getLookAngle(), one.getBoundingBox().getCenter()) && player.hasLineOfSight(one)).min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	// ------------------------------------------------------------------------------------------------ the offer

	public static void offer(ServerPlayer from, SuitDefinition suit) {
		if (!(facing(from) instanceof ServerPlayer to)) {
			say(from, "nobody");
			return;
		}
		if (find(from, suit) == null) {
			say(from, "not_here", Suits.name(suit.id()));
			return;
		}
		int now = from.level().getServer().getTickCount();
		Offer before = OFFERS.get(to.getUUID());
		if (before != null && now < before.until && !before.from.equals(from.getUUID())) {
			say(from, "busy", to.getDisplayName());
			return;
		}
		OFFERS.put(to.getUUID(), new Offer(from.getUUID(), suit.id(), now + GiftRules.ANSWERS));
		say(from, "offered", Suits.name(suit.id()), to.getDisplayName());
		to.sendSystemMessage(Component.translatable("message.mcu.gift.asked", from.getDisplayName(), Suits.name(suit.id())).append(" ")
				.append(button("accept", ChatFormatting.GREEN)).append(" ").append(button("refuse", ChatFormatting.RED)));
	}

	private static Component button(String what, ChatFormatting colour) {
		return Component.translatable("message.mcu.gift." + what).withStyle(style -> style.withColor(colour).withClickEvent(new ClickEvent.RunCommand("/mcu gift " + what)));
	}

	/** @return whether the suit changed hands */
	static boolean answer(ServerPlayer to, boolean yes) {
		Offer offer = OFFERS.remove(to.getUUID());
		if (offer == null || to.level().getServer().getTickCount() >= offer.until) {
			say(to, "too_late");
			return false;
		}
		ServerPlayer from = to.level().getServer().getPlayerList().getPlayer(offer.from);
		SuitDefinition suit = Suits.byId(offer.suit);
		if (from == null || suit == null) {
			say(to, "too_late");
			return false;
		}
		if (!yes) {
			say(from, "refused", to.getDisplayName());
			return false;
		}
		Runnable hands = !from.isAlive() || !to.isAlive() || to.isSpectator() || from.level() != to.level() || from.distanceTo(to) > GiftRules.STAYS ? null : give(from, to, suit);
		if (hands == null) {
			say(to, "gone", Suits.name(suit.id()));
			say(from, "gone", Suits.name(suit.id()));
			return false;
		}
		hands.run();
		say(from, "given", Suits.name(suit.id()), to.getDisplayName());
		say(to, suit.isAutonomous() ? "yours" : "yours_carried", Suits.name(suit.id()), from.getDisplayName());
		return true;
	}

	private static void say(ServerPlayer player, String what, Object... with) {
		player.sendOverlayMessage(Component.translatable("message.mcu.gift." + what, with));
	}

	// ------------------------------------------------------------------------------------------------ the suit

	/** Where that suit of theirs is, whole and at hand: on them in what carries it, standing around, or in a station near enough to be there. Null if nowhere. */
	private static Object find(ServerPlayer from, SuitDefinition suit) {
		ItemStack carrier = SuitCarrierItem.find(from, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && SuitCarrierItem.contents(s).size() == suit.pieces().size());
		if (!carrier.isEmpty()) return carrier;
		if (!suit.isAutonomous()) return null;
		SuitSentry standing = from.level().getEntitiesOfClass(SuitSentry.class, from.getBoundingBox().inflate(GiftRules.STAYS), s -> s.belongsTo(from) && s.suit() == suit && !s.isBusy() && !s.isRemoved())
				.stream().min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
		if (standing != null) return standing;
		for (KnownStation known : Stations.of(from.level()).of(from.getUUID())) {
			if (known.suit().equals(suit.id()) && from.level().isLoaded(known.pos()) && from.level().getBlockEntity(known.pos()) instanceof SuitStationBlockEntity station && station.belongsTo(from) && station.isWhole()) return station;
		}
		return null;
	}

	/** What makes it change hands, or null if it cannot any more. */
	private static Runnable give(ServerPlayer from, ServerPlayer to, SuitDefinition suit) {
		ServerLevel level = from.level();
		return switch (find(from, suit)) {
			case ItemStack carrier when !suit.isAutonomous() -> () -> {
				ItemStack given = carrier.copyWithCount(1);
				List<ItemStack> pieces = SuitCarrierItem.contents(given);
				mark(pieces, from, to);
				SuitCarrierItem.setContents(from, given, pieces);
				remove(from, carrier);
				to.getInventory().placeItemBackInInventory(given, Prediction.SERVER_ONLY);
			};
			case ItemStack carrier -> { // it stands by itself: what it was kept in stays with whoever had it
				Vec3 at = SuitSentry.roomNextTo(to, List.of());
				yield at == null ? null : () -> {
					List<ItemStack> pieces = SuitCarrierItem.contents(carrier);
					SuitCarrierItem.setContents(from, carrier, List.of());
					mark(pieces, from, to);
					SuitSentry.stand(level, to, pieces, at, to.getYRot() + 180);
				};
			}
			case SuitSentry standing -> () -> {
				Vec3 at = standing.position();
				float yaw = standing.getYRot();
				List<ItemStack> pieces = standing.takeApart();
				mark(pieces, from, to);
				SuitSentry.stand(level, to, pieces, at, yaw);
			};
			case SuitStationBlockEntity station -> () -> {
				List<ItemStack> pieces = new ArrayList<>(station.takeAll());
				mark(pieces, from, to);
				SuitSentry.stand(level, to, pieces, station.stand(), station.front().toYRot());
			};
			case null, default -> null;
		};
	}

	/** In the inventory, or worn beside the armour. */
	private static void remove(ServerPlayer from, ItemStack carrier) {
		if (from.getInventory().contains(s -> s == carrier)) carrier.shrink(1);
		else com.mcumod.phases.phase2.gear.Gear.replace(from, carrier.copy(), ItemStack.EMPTY);
	}

	/** Theirs from now on, whoever it was given to before. The stones stay with whoever gives it, and it has no station to go back to. */
	private static void mark(List<ItemStack> pieces, ServerPlayer from, ServerPlayer to) {
		for (ItemStack piece : pieces) {
			if (!(piece.getItem() instanceof MarkSuitPieceItem)) continue;
			piece.set(TO, to.getUUID());
			SuitCharge.leaveHome(piece);
			NanoGauntlet.broken(from, piece);
		}
	}
}
