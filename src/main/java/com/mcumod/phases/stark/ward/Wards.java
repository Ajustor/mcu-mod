package com.mcumod.phases.stark.ward;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.Stations;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Those a suit closed on without being theirs. It stays its owner's: here is the only place where its pieces go onto such a player, and
 * {@link #detach} the only way they come off, whatever the reason. Its battery pays for all they do. Server only.
 */
public final class Wards {

	/** Why it comes off. */
	public enum Why {
		/** They want out. */
		LEFT,
		/** Its owner wants it back. */
		RECALLED,
		/** Nothing left in the battery. */
		EMPTY,
		/** They no longer fit: too green, too big, or something else is on. */
		UNFIT,
		/** They are not there any more: dead, gone, or elsewhere. */
		DIED, QUIT, ELSEWHERE;

		/** They step out of it, or are let down. */
		boolean isAlive() {
			return ordinal() <= UNFIT.ordinal();
		}
	}

	private record Place(ServerLevel level, Vec3 at, float yaw) {
	}

	private static final int SETTLE = 10, SWEEP = 5, IDLE = 100;
	private static final SuitPart[] TORSO_FIRST = {SuitPart.TORSO, SuitPart.HELMET, SuitPart.LEFT_ARM, SuitPart.RIGHT_ARM, SuitPart.LEFT_GLOVE, SuitPart.RIGHT_GLOVE, SuitPart.LEGS, SuitPart.BOOTS};

	/** Spent, but still to be taken out of the battery: each time it is, all who see the suit are told. */
	private static final Map<UUID, Double> OWED = new HashMap<>();
	/** Where each of them was at the end of the last tick: they may be elsewhere by the time one hears of it. */
	private static final Map<UUID, Place> LAST = new HashMap<>();
	/** Let down in mid-air: nothing happens to them until they are on the ground. */
	private static final Set<UUID> FALLING = new HashSet<>();
	/** Ticks without any of it, on them or on its way. */
	private static final Map<UUID, Integer> WAITING = new HashMap<>();

	/** Pieces that fell on the ground since the last tick. */
	private static final List<ItemEntity> LOST = new ArrayList<>();

	private Wards() {
	}

	public static void register() {
		Lent.register();
		ServerTickEvents.END_SERVER_TICK.register(Wards::tick);
		// Before they are saved, and on the thread of the server: the end of a connection is told from any other.
		ServerPlayerEvents.LEAVE.register(player -> {
			detach(player, Why.QUIT);
			forget(player.getUUID());
		});
		// Only after a crash: whoever leaves is out of it before they are saved.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> detach(handler.player, Why.QUIT));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) detach(player, Why.QUIT);
			OWED.clear();
			LAST.clear();
			FALLING.clear();
			WAITING.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOST.clear());
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> detach(player, Why.ELSEWHERE));
		// Out of the End: they are made anew. Last, for this is also when they are given what is attached to them.
		ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, McuMod.id("wards"));
		ServerPlayerEvents.AFTER_RESPAWN.register(McuMod.id("wards"), (before, player, alive) -> detach(player, Why.ELSEWHERE));
		// Whatever made them let go of a piece: it is not for whoever finds it.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item && Lent.is(item.getItem())) LOST.add(item);
		});
		FallGuard.always(player -> FALLING.contains(player.getUUID()));
	}

	private static void forget(UUID id) {
		OWED.remove(id);
		LAST.remove(id);
		FALLING.remove(id);
		WAITING.remove(id);
	}

	// ------------------------------------------------------------------------------------------------ who is one

	/** Null for whoever is in no such suit, and expects none. */
	public static Ward of(LivingEntity entity) {
		return entity instanceof ServerPlayer player ? player.getAttached(McuAttachments.WARD) : null;
	}

	/** Those in a suit of that player, or about to be, wherever they are. */
	public static List<ServerPlayer> of(MinecraftServer server, UUID owner) {
		return server.getPlayerList().getPlayers().stream().filter(p -> of(p) instanceof Ward ward && ward.owner().equals(owner)).toList();
	}

	/** In a suit already, too big, not all there: it can only protect them from outside. */
	public static boolean refuses(ServerPlayer player) {
		if (player.isSpectator() || of(player) != null || Suits.worn(player) != null || UnderSuit.isFull(player) || HulkAbilities.isHulk(player) || PymSize.of(player) != PymSize.NORMAL
				|| Astral.is(player) || SuitCarrier.isDelivering(player) || SuitCarrier.isPlaying(player)) return true;
		for (SuitPiece piece : SuitPiece.values()) if (player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ putting it on

	/** A whole suit has shut on them. @return whether it has: if not it still has its pieces */
	public static boolean closes(SuitSentry suit, ServerPlayer player) {
		if (suit.owner() == null || suit.suit() == null || !expect(player, suit.owner(), suit.suit(), suit.task().order())) return false;
		for (ItemStack piece : suit.strip()) putOn(player, piece);
		return true;
	}

	/** Its parts will come one by one. @return whether they can */
	public static boolean expect(ServerPlayer player, UUID owner, SuitDefinition suit, long order) {
		if (refuses(player)) return false;
		player.setAttached(McuAttachments.WARD, new Ward(owner, suit.id(), order, GearContents.EMPTY, GearContents.EMPTY));
		player.sendOverlayMessage(words("closes", name(suit), Component.keybind("key.mcu.slot_5")));
		return true;
	}

	/** They still wait for the parts of that suit. */
	public static boolean expects(ServerPlayer player, UUID owner, ItemStack stack) {
		return player.isAlive() && of(player) instanceof Ward ward && ward.owner().equals(owner) && stack.getItem() instanceof MarkSuitPieceItem item && item.suit().id().equals(ward.suit());
	}

	/** One piece, or a part of one. What was there goes into their pack, or is kept for them when that is full. */
	public static void putOn(ServerPlayer player, ItemStack stack) {
		Ward ward = of(player);
		int piece = ((MarkSuitPieceItem) stack.getItem()).piece().ordinal();
		EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(SuitPiece.values()[piece]);
		Lent.mark(stack, ward.owner());
		ItemStack before = player.getItemBySlot(slot).copy(), joined = SuitParts.join(before, stack);
		player.setItemSlot(slot, joined.isEmpty() ? stack : joined);
		if (!joined.isEmpty() || before.isEmpty()) return;
		int free = player.getInventory().getFreeSlot();
		if (free >= 0) {
			player.getInventory().setItem(free, before.copy());
			ward = ward.withOwn(ward.own().with(piece, before));
		} else {
			ward = ward.withKept(ward.kept().with(piece, before));
		}
		player.setAttached(McuAttachments.WARD, ward);
	}

	/** Each part of it, the one with the battery first. */
	public static List<SuitPart> inOrder(Set<SuitPart> parts) {
		return List.of(TORSO_FIRST).stream().filter(parts::contains).toList();
	}

	// ------------------------------------------------------------------------------------------------ what it costs

	static double owed(ServerPlayer player) {
		return OWED.getOrDefault(player.getUUID(), 0.0);
	}

	static void owes(ServerPlayer player, double charge) {
		if (charge > 0) OWED.merge(player.getUUID(), charge, Double::sum);
	}

	private static void settle(ServerPlayer player) {
		ItemStack chest = Lent.battery(player);
		long owed = (long) owed(player);
		if (owed == 0) return;
		if (chest.isEmpty()) { // the first parts of it are on before the one that pays
			OWED.remove(player.getUUID());
			return;
		}
		float before = SuitCharge.ratio(chest);
		if (owed > 0) SuitCharge.take(chest, owed);
		else SuitCharge.add(chest, -owed); // what a full one has no room for is lost
		OWED.merge(player.getUUID(), -(double) owed, Double::sum);
		float now = SuitCharge.ratio(chest);
		if (now > 0) for (float mark : new float[]{StarkPower.SUIT_CRITICAL, StarkPower.SUIT_LOW}) {
			if (before <= mark || now > mark) continue;
			player.sendOverlayMessage(words("low", chest.getHoverName(), Math.round(mark * 100)));
			break;
		}
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		for (ItemEntity item : List.copyOf(LOST)) {
			LOST.remove(item);
			if (item.isRemoved() || !Lent.is(item.getItem())) continue;
			ItemStack lost = item.getItem().copy();
			item.discard();
			give((ServerLevel) item.level(), Lent.owner(lost), lost, item.position(), item.getYRot());
		}
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			UUID id = player.getUUID();
			if (FALLING.contains(id)) {
				if (player.onGround() || player.isInWater() || !player.isAlive() || player.getAbilities().flying || player.onClimbable()) {
					FALLING.remove(id);
					player.removeEffect(MobEffects.SLOW_FALLING);
				} else if (now % 20 == 0) {
					slowly(player);
				}
			}
			if (of(player) == null) continue;
			LAST.put(id, new Place(player.level(), player.position(), player.yBodyRot));
			boolean wears = Lent.wears(player);
			if (player.isSpectator() || HulkAbilities.isHulk(player) || PymSize.of(player) != PymSize.NORMAL) {
				detach(player, Why.UNFIT);
				continue;
			}
			if (wears) OWED.merge(id, (double) (StarkPower.SUIT_WARD - StarkPower.regain(ArcReactor.inSuit(player))), Double::sum); // its own reactor may give more than it takes
			if (now % SETTLE == 0) {
				settle(player);
				ItemStack chest = Lent.battery(player);
				if (!chest.isEmpty() && SuitCharge.get(chest) == 0) {
					detach(player, Why.EMPTY);
					continue;
				}
			}
			if (now % SWEEP == 0 && strays(player)) {
				detach(player, Why.UNFIT);
				continue;
			}
			// All of it was lost on the way.
			if (wears || isAwaited(player)) WAITING.remove(id);
			else if (WAITING.merge(id, 1, Integer::sum) > IDLE) detach(player, Why.UNFIT);
		}
	}

	private static boolean isAwaited(ServerPlayer player) {
		return !player.level().getEntities(Phase2Entities.FLYING_SUIT_PIECE, f -> f.isComingTo(player)).isEmpty() || Stations.of(player.level()).isAwaited(player.getUUID());
	}

	/** A piece of it is in their pack. In creative that may be a copy, which is worth nothing. @return whether the real one is */
	private static boolean strays(ServerPlayer player) {
		NonNullList<ItemStack> stored = player.getInventory().getNonEquipmentItems();
		for (int i = 0; i < stored.size(); i++) {
			ItemStack stack = stored.get(i);
			if (!Lent.is(stack)) continue;
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(((MarkSuitPieceItem) stack.getItem()).piece()));
			if (!player.isCreative() || !Lent.is(worn)) return true;
			player.getInventory().setItem(i, ItemStack.EMPTY);
		}
		return Lent.is(player.containerMenu.getCarried());
	}

	// ------------------------------------------------------------------------------------------------ taking it off

	/** The key. @return whether they are on their way out */
	public static boolean leave(ServerPlayer player) {
		if (of(player) == null) return false;
		detach(player, Why.LEFT);
		return true;
	}

	/** Every piece that was lent, wherever it is on them; they are not marked any more. */
	private static List<ItemStack> strip(ServerPlayer player) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack worn = player.getItemBySlot(slot);
			if (!Lent.is(worn)) continue;
			pieces.add(Lent.clear(worn.copy()));
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		NonNullList<ItemStack> stored = player.getInventory().getNonEquipmentItems();
		for (int i = 0; i < stored.size(); i++) {
			if (!Lent.is(stored.get(i))) continue;
			add(pieces, Lent.clear(stored.get(i).copy()));
			player.getInventory().setItem(i, ItemStack.EMPTY);
		}
		if (Lent.is(player.containerMenu.getCarried())) {
			add(pieces, Lent.clear(player.containerMenu.getCarried().copy()));
			player.containerMenu.setCarried(ItemStack.EMPTY);
		}
		return pieces;
	}

	/** Unless it is the copy of one that is there. */
	private static void add(List<ItemStack> pieces, ItemStack stack) {
		for (int i = 0; i < pieces.size(); i++) {
			if (!pieces.get(i).is(stack.getItem())) continue;
			ItemStack joined = SuitParts.join(pieces.get(i), stack);
			if (!joined.isEmpty()) pieces.set(i, joined);
			return;
		}
		pieces.add(stack);
	}

	/** What they wore before is on them again, as far as they still have it. */
	private static void dressAgain(ServerPlayer player, Ward ward) {
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack kept = ward.kept().get(piece.ordinal()).copy(), own = ward.own().get(piece.ordinal());
			boolean bare = player.getItemBySlot(slot).isEmpty();
			if (!kept.isEmpty()) {
				if (bare) player.setItemSlot(slot, kept);
				else if (player.getInventory().getFreeSlot() >= 0) player.getInventory().setItem(player.getInventory().getFreeSlot(), kept);
				else player.spawnAtLocation(player.level(), kept);
			}
			if (own.isEmpty() || !player.getItemBySlot(slot).isEmpty()) continue;
			NonNullList<ItemStack> stored = player.getInventory().getNonEquipmentItems();
			int found = -1;
			for (int i = 0; i < stored.size(); i++) {
				if (ItemStack.matches(stored.get(i), own)) {
					found = i;
					break;
				}
				if (found < 0 && stored.get(i).is(own.getItem())) found = i; // it may have been mended since
			}
			if (found < 0) continue;
			player.setItemSlot(slot, stored.get(found).copy());
			player.getInventory().setItem(found, ItemStack.EMPTY);
		}
	}

	/**
	 * It comes off, all of it within this tick, and goes back to its owner's station, or stands there. They have their own armour again, and
	 * nothing of the suit is left with them.
	 */
	public static void detach(ServerPlayer player, Why why) {
		Ward ward = of(player);
		if (ward == null) return;
		settle(player);
		Place here = new Place(player.level(), player.position(), player.yBodyRot), at = why == Why.ELSEWHERE ? LAST.getOrDefault(player.getUUID(), here) : here;
		player.removeAttached(McuAttachments.WARD);
		OWED.remove(player.getUUID());
		WAITING.remove(player.getUUID());
		List<ItemStack> pieces = strip(player);
		dressAgain(player, ward);
		for (ServerLevel level : at.level == player.level() ? List.of(at.level) : List.of(at.level, player.level())) {
			for (FlyingSuitPiece part : level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, f -> f.isComingTo(player) && f.isLent())) part.turnHome(level);
			Stations.of(level).turnBack(player.getUUID());
		}
		SuitDefinition suit = Suits.byId(ward.suit());
		if (pieces.isEmpty() || suit == null) return;
		boolean beside = why.isAlive() && player.isAlive(), aloft = !player.onGround() && !player.isInWater() && !player.isPassenger();
		if (beside && aloft) {
			FALLING.add(player.getUUID());
			slowly(player);
		}
		if (beside) HoverFlight.update(player, 0); // no more of its flight either
		ItemStack chest = pieces.stream().filter(SuitCharge::isIn).findFirst().orElse(ItemStack.EMPTY);
		boolean isEmpty = SuitCharge.get(chest) == 0;
		BlockPos home = isEmpty ? null : Stations.of(at.level).home(ward.owner(), suit, parts(pieces), chest, at.level, BlockPos.containing(at.at));
		if (home != null && suit.travelsInPieces()) partsLeave(at, ward.owner(), suit, pieces, home, beside ? player : null);
		else SuitSentry.vacate(at.level, ward.owner(), pieces, at.at, at.yaw, beside ? player : null, home == null ? SuitTask.idle(at.at) : SuitTask.home(), aloft);
		if (beside) player.sendOverlayMessage(words(why == Why.EMPTY ? "empty" : "leaves", name(suit)));
		if (at.level.getServer().getPlayerList().getPlayer(ward.owner()) instanceof ServerPlayer owner && !isEmpty) {
			owner.sendOverlayMessage(words(home == null ? "stays" : "comes_back", name(suit), player.getDisplayName(), (int) at.at.x, (int) at.at.y, (int) at.at.z));
		}
	}

	/** Each on its own, from where it is on them. */
	private static void partsLeave(Place at, UUID owner, SuitDefinition suit, List<ItemStack> pieces, BlockPos home, ServerPlayer body) {
		Set<SuitPart> worn = parts(pieces);
		int wait = 1;
		for (SuitPart part : SuitPart.values()) {
			if (!worn.contains(part)) continue;
			for (ItemStack stack : pieces) {
				if (!SuitParts.holds(stack, suit, part)) continue;
				ItemStack taken = SuitParts.take(stack, part);
				Vec3 from = body != null ? part.place(body) : part.place(at.at, at.yaw, SuitSentry.TALL, 1), push = part.from(at.yaw).scale(1.3).add(0, 0.4, 0);
				Stations.of(at.level).sendBack(at.level, owner, suit, taken, part, from, body != null ? part.turned(body) : at.yaw, push, home, wait + (body != null ? PlateSequence.LEAVES : 0));
				wait += 3;
				break;
			}
		}
	}

	private static Set<SuitPart> parts(List<ItemStack> pieces) {
		Set<SuitPart> parts = java.util.EnumSet.noneOf(SuitPart.class);
		for (ItemStack piece : pieces) parts.addAll(SuitParts.of(piece));
		return parts;
	}

	/** A piece somebody was lent and let go of, back to where it belongs. */
	private static void give(ServerLevel level, UUID owner, ItemStack stack, Vec3 at, float yaw) {
		Lent.clear(stack);
		SuitDefinition suit = ((MarkSuitPieceItem) stack.getItem()).suit();
		Vec3 up = new Vec3(0, 0.4, 0);
		if (suit.travelsInPieces()) for (SuitPart part : SuitParts.of(stack)) Stations.of(level).returns(level, owner, suit, SuitParts.take(stack, part), part, at.add(up), yaw, up, 0);
		else SuitSentry.vacate(level, owner, List.of(stack), at, yaw, null, SuitTask.home(), false);
	}

	/** No longer than it takes: it is taken away on the ground. */
	private static void slowly(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
	}

	private static Component name(SuitDefinition suit) {
		return Component.translatable("suit.mcu." + suit.id());
	}

	private static Component words(String key, Object... with) {
		return Component.translatable("message.mcu.suit_ward." + key, with);
	}
}
