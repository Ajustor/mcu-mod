package com.mcumod.assistant;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.assist.Scan;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mcumod.phases.stark.jarvis.talk.BaseOrders;
import com.mcumod.phases.stark.platform.PlatformCalls;
import com.mcumod.phases.stark.ward.SuitOrders;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Carries out what an assistant is asked, on the server. Whatever has a key goes through the same pipeline as that key: same
 * skills, same cost, same delay, same refusals. A key goes back and forth; an order says which way, so what is done already is
 * looked at first.
 */
public final class Orders {

	/** Those that change nothing: also from a pilot's seat. */
	private static final Set<Order> QUESTIONS = EnumSet.of(Order.STATUS, Order.ENERGY, Order.ARMOR, Order.OXYGEN, Order.POSITION, Order.ANALYSE);

	/** Those for suits that are not on whoever speaks. */
	private static final Set<Order> SUITS = EnumSet.of(Order.CALL_SUIT, Order.SEND_SUIT, Order.STATION, Order.ATTACK, Order.PROTECT, Order.WEAR, Order.REMOTE, Order.REPAIR);

	private static final Set<Line> DONE = EnumSet.of(Line.ALREADY, Line.SUIT_COMING, Line.SUIT_READY, Line.SUIT_CLOSES, Line.SUIT_LEAVING, Line.ORDER_HOME, Line.ORDER_PROTECT, Line.ORDER_DRONE);

	private Orders() {
	}

	public static void handle(ServerPlayer player, OrderPayload payload) {
		Order order = Order.byId(payload.order());
		if (order == null || order.isLocal() || !Assistants.available(player)) return;
		List<Line.Said> said = isBusy(player, order) ? List.of(Line.REFUSED.with()) : SUITS.contains(order) && !Assistants.commandsSuits(player) ? List.of(BaseOrders.notTheirs(player)) : carryOut(player, order, payload);
		// What they wear answers them alone. A base says by its speaker what suits do, but what is only about themselves is for nobody else.
		if (Assistants.shows(player) || !SUITS.contains(order) || !BaseOrders.relays(player, said)) ServerPlayNetworking.send(player, new ReplyPayload(said));
	}

	private static boolean isBusy(ServerPlayer player, Order order) {
		return Astral.is(player) || Benatar.carries(player) && !QUESTIONS.contains(order);
	}

	/** One of the suits of that player has to do that, by a routine of their base: {@link Order#PROTECT} is about themselves. Whether it listens to them there is up to the caller. */
	public static List<Line.Said> suit(ServerPlayer player, Order order, String suit) {
		return isBusy(player, order) ? List.of(Line.REFUSED.with()) : carryOut(player, order, new OrderPayload(order.id(), suit, Understanding.ME, -1));
	}

	/** Whether a suit that answers that does what it was told. */
	public static boolean isDone(Line line) {
		return DONE.contains(line);
	}

	private static List<Line.Said> carryOut(ServerPlayer player, Order order, OrderPayload asked) {
		String suit = asked.suit();
		return switch (order) {
			case CALL_SUIT -> List.of(call(player, suit));
			case SEND_SUIT -> List.of(send(player, suit));
			case STATUS -> status(player);
			case ENERGY -> List.of(energy(player));
			case ARMOR -> List.of(armor(player));
			case OXYGEN -> List.of(oxygen(player));
			case POSITION -> List.of(position(player));
			case TAKE_OFF -> List.of(fly(player, true));
			case LAND -> List.of(fly(player, false));
			case ANALYSE -> analyse(player);
			case REMOTE -> List.of(remote(player));
			case OPEN_HELMET -> List.of(helmet(player, true));
			case CLOSE_HELMET -> List.of(helmet(player, false));
			case STATION -> home(player, suit);
			case REPAIR -> Repairs.answer(player, suit);
			case ATTACK, PROTECT, WEAR -> about(player, order, asked);
			case STOP_LISTENING, HELP, HELLO -> List.of();
		};
	}

	// ------------------------------------------------------------------------------------------------ suits

	private static Line.Said call(ServerPlayer player, String id) {
		SuitDefinition wanted = id.isEmpty() ? null : Suits.byId(id), worn = Suits.worn(player);
		if (wanted == null && !id.isEmpty()) return Line.SUIT_UNKNOWN.with(Suits.name(id));
		if (worn != null && worn.equipMode() == SuitEquipMode.PLATE_BY_PLATE) worn = null; // as any armour: the others go over it, or take its place
		if (wanted == null && worn != null) return call(player, worn.id()); // the rest of it
		if (wanted != null) {
			if (Hulkbuster.wearsAll(player, wanted)) return Line.ALREADY.with();
		}
		Line.Said ready = PlatformCalls.prepare(player, wanted, true);
		if (ready != null) return ready;
		if (wanted != null && (wanted.isStationOnly() || wanted.isByHand())) {
			ready = PlatformCalls.prepare(player, wanted, false);
			return ready != null ? ready : (wanted.equipMode() == SuitEquipMode.PLATE_BY_PLATE ? Line.SUIT_BY_HAND : Line.SUIT_STATION).with(Suits.name(id));
		}
		Stations.Reply reply = SuitCall.answers(player, wanted);
		Component other = Suits.name(reply.suit());
		switch (reply.answer()) {
			case ON_ITS_WAY -> {
				return Line.SUIT_COMING.with(other);
			}
			case NO_CHARGE -> {
				return Line.SUIT_CHARGE.with(other, reply.percent() + " %");
			}
			case INCOMPLETE -> {
				return reply.missing().isEmpty() ? Line.SUIT_PARTIAL.with(other) : Line.SUIT_LACKS.with(other, PodStationBlockEntity.names(reply.missing()));
			}
			case NONE -> {
				ready = PlatformCalls.prepare(player, wanted, false);
				if (ready != null) return ready;
				if (wanted != null) return none(player, wanted, id);
			}
			case NO_TORSO -> {
				return Line.SUIT_PARTIAL.with(other);
			}
			case HERE, COMING, PARTLY, TAKEN -> {
			}
		}
		// The key takes one off before it puts another on; only the Hulkbuster closes over the Mark 43.
		if (worn != null && worn != wanted && !(wanted == Phase2Suits.HULKBUSTER && worn == Phase2Suits.MARK_43)) return Line.SUIT_FIRST.with(Suits.name(worn.id()));
		CastResult result = SuitCall.ask(player, wanted, false);
		if (result == CastResult.EXECUTION_FAILED && wanted == null && worn == null) return none(player, null, id);
		return after(result, Line.SUIT_COMING.with(id.isEmpty() ? other : Suits.name(id)));
	}

	private static Line.Said none(ServerPlayer player, SuitDefinition wanted, String id) {
		return SuitCall.isOnStand(player, wanted) ? Line.SUIT_STAND.with(Suits.name(Phase2Suits.MARK_42.id())) : Line.SUIT_NONE.with(Suits.name(id));
	}

	private static Line.Said send(ServerPlayer player, String id) {
		SuitDefinition worn = Suits.worn(player);
		if (worn == null || !id.isEmpty() && !worn.id().equals(id)) return Line.ALREADY.with();
		if (worn.isStationOnly()) return Line.SUIT_STATION.with(Suits.name(worn.id()));
		if (worn.equipMode() == SuitEquipMode.PLATE_BY_PLATE) return Line.SUIT_BY_HAND.with(Suits.name(worn.id()));
		if (worn.equipMode() == SuitEquipMode.MANUAL) return Line.CANNOT.with();
		return after(SuitCall.ask(player, null, true), Line.SUIT_LEAVING.with(Suits.name(worn.id())));
	}

	// ------------------------------------------------------------------------------------------------ suits on their own

	/** Whoever was named, or is looked at: the client only says who, whether that can be is seen here. Null for nobody. */
	private static LivingEntity whom(ServerPlayer player, OrderPayload asked, boolean hostile) {
		if (asked.who().equals(Understanding.ME)) return player;
		if (!asked.who().isEmpty()) {
			return player.level().players().stream().filter(one -> isCalled(one, asked.who()) || one == player && player.getGameProfile().name().equalsIgnoreCase(asked.who()))
					.filter(one -> one.isAlive() && !one.isSpectator() && !(hostile && isHidden(player, one))).min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		}
		// Their own suits hover right there: whoever is behind them is meant.
		if (player.level().getEntity(asked.seen()) instanceof SuitSentry suit && suit.belongsTo(player)) return Scan.past(player, e -> e instanceof SuitSentry own && own.belongsTo(player)) instanceof Scan scan && player.hasLineOfSight(scan.seen()) ? scan.seen() : null;
		return player.level().getEntity(asked.seen()) instanceof LivingEntity seen && seen != player && seen.isAlive() && !seen.isSpectator() && !isHidden(player, seen)
				&& seen.distanceTo(player) <= Scan.RANGE && player.hasLineOfSight(seen) ? seen : null;
	}

	/** By the name everybody reads: a suit that flew to somebody asked for by their real name would show who hides behind another. */
	private static boolean isCalled(ServerPlayer one, String name) {
		return (Disguise.of(one) == null ? one.getGameProfile().name() : Disguise.name(one).getString()).equalsIgnoreCase(name);
	}

	private static boolean isHidden(ServerPlayer player, LivingEntity one) {
		return one.isInvisibleTo(player) || one.getAttachedOrElse(McuAttachments.STEALTH, false);
	}

	private static List<Line.Said> about(ServerPlayer player, Order order, OrderPayload asked) {
		SuitDefinition wanted = asked.suit().isEmpty() ? null : Suits.byId(asked.suit());
		if (wanted == null && !asked.suit().isEmpty()) return List.of(Line.SUIT_UNKNOWN.with(Suits.name(asked.suit())));
		LivingEntity whom = whom(player, asked, order == Order.ATTACK);
		// Not whether they hide or are far away: only that they are not there to be found.
		if (whom == null) return List.of(asked.who().isEmpty() ? Line.ORDER_NOBODY.with() : Line.ORDER_ABSENT.with(asked.who()));
		if (whom == player && order == Order.WEAR) return List.of(call(player, asked.suit()));
		SuitOrders.Reply reply = SuitOrders.give(player.level(), player.getUUID(), player.position(), wanted, order == Order.ATTACK ? SuitTask.Kind.ATTACK : order == Order.WEAR ? SuitTask.Kind.WEAR : SuitTask.Kind.FOLLOW, whom);
		if (!reply.isDone()) return List.of(whyNot(reply, whom, asked.suit()));
		Component suit = Suits.name(reply.suit().id());
		Line line = reply.answer() == SuitOrders.Answer.AS_DRONE ? Line.ORDER_DRONE : order == Order.ATTACK ? Line.ORDER_ATTACK : order == Order.WEAR ? Line.ORDER_WEAR : Line.ORDER_PROTECT;
		Line.Said done = line.with(suit, whom.getDisplayName());
		return reply.before() == null ? List.of(done) : List.of(done, Line.ORDER_BEFORE.with(Suits.name(reply.before().id())));
	}

	static Line.Said whyNot(SuitOrders.Reply reply, LivingEntity whom, String asked) {
		Component suit = Suits.name(reply.suit() == null ? asked : reply.suit().id());
		return switch (reply.answer()) {
			case DONE, AS_DRONE -> Line.ORDER_HOME.with(suit);
			case ALREADY -> Line.ALREADY.with();
			case NONE -> reply.suit() == null ? Line.ORDER_NO_SUIT.with() : Line.SUIT_NONE.with(suit);
			case NO_CHARGE -> Line.ORDER_WEAK.with(suit, reply.percent() + " %");
			case INCOMPLETE -> Line.ORDER_PARTIAL.with(suit);
			case NOT_THAT_ONE -> Line.ORDER_ALONE.with(suit);
			case ON_YOU -> Line.SUIT_FIRST.with(suit);
			case ON_SOMEBODY -> Line.ORDER_WORN.with(suit, reply.who().getDisplayName());
			case BUSY -> Line.ORDER_BUSY.with(suit);
			case NOT_THEM -> Line.ORDER_NOT_THEM.with(whom.getDisplayName());
			case NO_STATION -> Line.ORDER_NO_STATION.with(suit);
		};
	}

	private static List<Line.Said> home(ServerPlayer player, String id) {
		SuitDefinition wanted = id.isEmpty() ? null : Suits.byId(id);
		if (wanted == null && !id.isEmpty()) return List.of(Line.SUIT_UNKNOWN.with(Suits.name(id)));
		SuitOrders.Reply reply = SuitOrders.home(player.level(), player.getUUID(), player.position(), wanted);
		if (reply.answer() == SuitOrders.Answer.ON_YOU) return List.of(send(player, reply.suit().id())); // the one they are in
		return List.of(whyNot(reply, player, id));
	}

	private static Line.Said remote(ServerPlayer player) {
		boolean inside = Hulkbuster.wearsAll(player, Phase2Suits.MARK_42);
		return after(cast(player, Phase2SuitWeapons.REMOTE, ActionSlot.SLOT_8), (inside ? Line.REMOTE_OUT : Line.REMOTE_ORDER).with());
	}

	private static Line.Said helmet(ServerPlayer player, boolean open) {
		if (!(player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem)) return Line.CANNOT.with();
		if (player.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) == open) return Line.ALREADY.with();
		if (!SuitTraits.toggleHelmet(player)) return Line.CANNOT.with();
		new ServerPlayerCaster(player).emitCastEvent(SuitWeapons.OPEN_HELMET, ActionSlot.SLOT_8);
		return (open ? Line.HELMET_OPEN : Line.HELMET_CLOSED).with();
	}

	private static Line.Said fly(ServerPlayer player, boolean up) {
		if (player.getAbilities().flying == up) return Line.ALREADY.with();
		if (up && !player.getAbilities().mayfly && HoverFlight.isGrounded(player, PlayerCaster.resources(player))) return Line.NO_ENERGY.with();
		return after(cast(player, IronManAbilities.HOVER, ActionSlot.UTILITY), (up ? Line.FLYING : Line.LANDING).with());
	}

	private static CastResult cast(ServerPlayer player, AbilityId ability, ActionSlot slot) {
		return McuCore.PIPELINE.cast(ability, new AbilityContext(new ServerPlayerCaster(player), slot, AbilitySource.INNATE, 1));
	}

	/** The key says nothing or writes it above the hotbar; here one is told. */
	private static Line.Said after(CastResult result, Line.Said done) {
		return switch (result) {
			case SUCCESS -> done;
			case LOCKED -> Line.LOCKED.with();
			case PREREQUISITE_FAILED, UNKNOWN_ABILITY, RESOURCE_DISABLED -> Line.CANNOT.with();
			case NOT_ENOUGH_RESOURCE -> Line.NO_ENERGY.with();
			case OVERHEATED -> Line.OVERHEATED.with();
			case ON_COOLDOWN -> Line.COOLING.with();
			case EXECUTION_FAILED -> Line.REFUSED.with();
		};
	}

	// ------------------------------------------------------------------------------------------------ questions

	private static List<Line.Said> status(ServerPlayer player) {
		List<Line.Said> all = new ArrayList<>();
		if (Suits.energy(player) >= 0) all.add(energy(player));
		if (Suits.worn(player) != null) all.add(armor(player));
		if (Vacuum.isAirless(player.level())) all.add(oxygen(player));
		all.add(Line.HEALTH.with(percent(player.getHealth() / player.getMaxHealth())));
		return all;
	}

	private static Line.Said energy(ServerPlayer player) {
		float left = Suits.energy(player);
		return left < 0 ? Line.CANNOT.with() : Line.ENERGY.with(percent(left));
	}

	private static Line.Said armor(ServerPlayer player) {
		Map<?, Float> left = Suits.armor(player);
		if (left.isEmpty()) return Line.ARMOR_NONE.with();
		return Line.ARMOR.with(percent((float) left.values().stream().mapToDouble(Float::doubleValue).average().orElse(0)));
	}

	private static Line.Said oxygen(ServerPlayer player) {
		ItemStack from = Oxygen.source(player);
		if (Oxygen.room(from) > 0 && !Vacuum.airtight(player)) return Line.OXYGEN.with(Oxygen.percent(from));
		return Vacuum.airtight(player) || Suits.air(player) < 1 ? Line.OXYGEN.with(percent(Suits.air(player))) : Line.OXYGEN_NONE.with();
	}

	private static Line.Said position(ServerPlayer player) {
		BlockPos at = player.blockPosition();
		var where = player.level().dimension().identifier();
		return Line.POSITION.with(at.getX(), at.getY(), at.getZ(),
				Component.translatableWithFallback("dimension.mcu." + where.getNamespace() + "." + where.getPath(), where.getPath()));
	}

	private static int percent(float ratio) {
		return Math.round(100 * Math.clamp(ratio, 0f, 1f));
	}

	/** Whoever is looked at, or the block. */
	private static List<Line.Said> analyse(ServerPlayer player) {
		Scan scan = Scan.of(player);
		if (scan != null) {
			Line.Said seen = Line.TARGET.with(scan.seen().getDisplayName(), (int) Math.ceil(scan.health()), Math.round(scan.maxHealth()), scan.armor(), Math.round(scan.distance()));
			return scan.danger() ? List.of(seen, Line.DANGER.with()) : List.of(seen);
		}
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(Scan.RANGE)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) return List.of(Line.TARGET_NONE.with());
		return List.of(Line.TARGET_BLOCK.with(player.level().getBlockState(hit.getBlockPos()).getBlock().getName(), Math.round(hit.getLocation().distanceTo(eye))));
	}
}
