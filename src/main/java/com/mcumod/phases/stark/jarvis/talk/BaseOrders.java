package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import com.mcumod.assistant.Line;
import com.mcumod.phases.stark.platform.PlatformCalls;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.assistant.Suits;
import com.mcumod.assistant.Order;
import com.mcumod.assistant.Orders;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisBases.Heard;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.RelayCommand;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.Right;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Carries out what a base is asked, on the server. A game only says what it made of a sentence: who is heard, by which speaker, what they may
 * do and what there is are looked at here. A name that could be two things is asked about, never guessed.
 */
public final class BaseOrders {

	/** Ticks between two answers to a player: nobody says more, and one could not be told from the next. */
	private static final int PATIENCE = 4;
	/** Names said one by one; more are only counted. */
	private static final int NAMES = 5;
	/** Reasons why a routine is not done to the end that are told. */
	private static final int REASONS = 3;

	private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();
	/** The last thing each asked before that: it is answered as soon as it can be, what they said in between is not. */
	private static final Map<ServerPlayer, BaseRequest> KEPT = new WeakHashMap<>();
	private static final Map<JarvisServerBlockEntity, Echoes> ECHOES = new WeakHashMap<>();

	/** An answer, and what has to be known before anything is done. */
	record Reply(List<Line.Said> said, Ask ask, List<String> choices) {
		static Reply of(Line.Said... said) {
			return of(List.of(said));
		}

		static Reply of(List<Line.Said> said) {
			return new Reply(said, Ask.NOTHING, List.of());
		}

		static Reply which(List<String> names) {
			return new Reply(List.of(Line.BASE_WHICH.with(names(names))), Ask.WHICH, names);
		}
	}

	private BaseOrders() {
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(BaseReplyPayload.TYPE, BaseReplyPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BaseOrderPayload.TYPE, BaseOrderPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BaseOrderPayload.TYPE, (payload, context) -> handle(context.player(), payload.request()));
	}

	public static void handle(ServerPlayer player, BaseRequest request) {
		if (!isPatient(player)) {
			KEPT.put(player, request);
			return;
		}
		KEPT.remove(player);
		if (!(JarvisBases.hearing(player) instanceof Heard heard) || heard.base().refuses(player, Right.COMMAND) != null) {
			// They have just left, or the current has.
			player.sendOverlayMessage(Component.translatable("message.mcu.assistant_away"));
			return;
		}
		JarvisServerBlockEntity base = heard.base();
		Echoes echoes = ECHOES.computeIfAbsent(base, key -> new Echoes());
		long now = player.level().getGameTime();
		if (echoes.isOne(request, player.getUUID(), now)) return;
		List<ServerPlayer> near = BaseVoice.near(base, heard.speaker(), player);
		echoes.answered(request, player.getUUID(), near.stream().map(ServerPlayer::getUUID).toList(), now);
		Reply reply = Astral.is(player) ? Reply.of(Line.REFUSED.with()) : answer(player, base, request);
		BaseVoice.say(base, heard.speaker(), near, reply.said, player, reply.ask, reply.choices);
	}

	/** Answers what had to wait, as if it was said now: whoever has died or left since has nothing more to ask. */
	static void tick(ServerLevel level) {
		if (KEPT.isEmpty()) return;
		KEPT.keySet().removeIf(ServerPlayer::isRemoved);
		for (Map.Entry<ServerPlayer, BaseRequest> kept : Map.copyOf(KEPT).entrySet()) if (kept.getKey().level() == level) handle(kept.getKey(), kept.getValue());
	}

	private static boolean isPatient(ServerPlayer player) {
		int now = player.level().getServer().getTickCount();
		Integer last = LAST.get(player);
		if (last != null && now >= last && now - last < PATIENCE) return false;
		LAST.put(player, now);
		return true;
	}

	/**
	 * What the suits of whoever speaks do about it, when only a base hears them: by the speaker, for those around too.
	 *
	 * @return false if no base does, or if they ask too much: it is then only for them
	 */
	public static boolean relays(ServerPlayer player, List<Line.Said> said) {
		if (!(JarvisBases.hearing(player) instanceof Heard heard) || !isPatient(player)) return false;
		BaseVoice.say(heard.base(), heard.speaker(), BaseVoice.near(heard.base(), heard.speaker(), player), said, player, Ask.NOTHING, List.of());
		return true;
	}

	/** Why the suits do not listen to somebody who is only a guest there. */
	public static Line.Said notTheirs(ServerPlayer player) {
		return JarvisBases.hearing(player) instanceof Heard heard ? Line.BASE_GUEST.with(heard.base().ownerName()) : Line.REFUSED.with();
	}

	// ------------------------------------------------------------------------------------------------ what was asked

	private static Reply answer(ServerPlayer player, JarvisServerBlockEntity base, BaseRequest request) {
		return switch (request.kind()) {
			case ON, OFF, TOGGLE, LEVEL -> command(player, base, request);
			case DEVICE -> {
				List<Device> all = named(base, request.names());
				if (all.isEmpty()) yield Reply.of(Line.BASE_NOWHERE.with());
				// A few are told rather than asked about.
				yield all.size() > REASONS && !request.all() ? Reply.which(all.stream().map(Device::name).toList()) : Reply.of(BaseReport.devices(base, all));
			}
			case MACHINE -> Reply.of(BaseReport.machine(base, request.about()));
			case BASE -> Reply.of(BaseReport.base(base));
			case SUITS -> Reply.of(BaseReport.suits(player, base, request.about()));
			case ROUTINE -> routine(player, base, request);
			case MAKE_SUIT -> Reply.of(BaseLines.make(player, base, request.about()));
			case MAKING -> Reply.of(BaseCrafts.making(base));
			case STOP_MAKING -> Reply.of(BaseCrafts.stop(player, base));
			case CRAFT -> BaseCrafts.craft(player, base, request);
			case STOCK -> Reply.of(BaseCrafts.stock(base, request.names()));
			case PREPARE -> prepare(player, base, request);
			case NOWHERE -> Reply.of(Line.BASE_NOWHERE.with());
			case UNKNOWN -> Reply.of(Line.UNKNOWN.with());
			case HELLO -> Reply.of(Line.HELLO.with());
		};
	}

	private static Reply prepare(ServerPlayer player, JarvisServerBlockEntity base, BaseRequest request) {
		if (!base.commandsSuits(player)) return Reply.of(Line.BASE_GUEST.with(base.ownerName()));
		SuitDefinition suit = request.about().isEmpty() ? null : Suits.byId(request.about());
		if (suit == null && !request.about().isEmpty()) return Reply.of(Line.SUIT_UNKNOWN.with(Suits.name(request.about())));
		List<Device> all = request.names().isEmpty() ? base.devices() : named(base, request.names());
		if (all.isEmpty() && !request.names().isEmpty()) return Reply.of(Line.BASE_NOWHERE.with());
		List<Device> named = all.stream().filter(device -> device.kind().dresses()).toList();
		if (!request.names().isEmpty() && named.size() > 1) return Reply.which(named.stream().map(Device::name).toList());
		return Reply.of(PlatformCalls.prepare(player, base, suit, named, request.level()));
	}

	/** Those that are still there under that name. */
	private static List<Device> named(JarvisServerBlockEntity base, List<String> names) {
		return names.stream().map(base::named).filter(Objects::nonNull).distinct().toList();
	}

	private static Component names(List<String> names) {
		return names.size() > NAMES ? Component.translatable("assistant.mcu.base.several", BaseVoice.list(names.subList(0, NAMES).stream().map(Component::literal).toList()), names.size() - NAMES)
				: BaseVoice.list(names.stream().map(Component::literal).toList());
	}

	private static Reply command(ServerPlayer player, JarvisServerBlockEntity base, BaseRequest request) {
		List<Device> all = named(base, request.names()), relays = all.stream().filter(device -> device.kind() == DeviceKind.RELAY).toList();
		if (all.isEmpty()) return Reply.of(Line.BASE_NOWHERE.with());
		if (relays.isEmpty()) return Reply.of(Line.BASE_NOT_RELAY.with(names(all.stream().map(Device::name).toList())));
		List<String> names = relays.stream().map(Device::name).toList();
		if (relays.size() > 1 && !request.all()) return Reply.which(names);
		if (request.kind() == Kind.LEVEL && (request.level() < 0 || request.level() > RelaySignal.FULL)) return new Reply(List.of(Line.BASE_HOW_MUCH.with(names(names))), Ask.LEVEL, List.of());
		List<Device> done = new ArrayList<>();
		List<Line.Said> failed = new ArrayList<>();
		for (Device relay : relays) {
			Answer answer = base.command(player, relay.pos(), command(request));
			if (answer == Answer.DONE) done.add(relay);
			else if (!answer.isDone()) failed.add(Line.BASE_FAILED.with(relay.label(), answer.words()));
		}
		if (done.isEmpty() && failed.isEmpty()) return Reply.of(Line.ALREADY.with());
		List<Line.Said> said = new ArrayList<>();
		// Which way it went is only said when it was not.
		if (done.size() == 1 && (request.kind() == Kind.TOGGLE || request.kind() == Kind.LEVEL)) said.add(Line.BASE_TELLS.with(done.getFirst().label(), BaseReport.relay(base, done.getFirst())));
		else if (!done.isEmpty()) said.add(Line.BASE_DONE.with(names(done.stream().map(Device::name).toList())));
		said.addAll(few(failed));
		return Reply.of(said);
	}

	private static RelayCommand command(BaseRequest request) {
		return switch (request.kind()) {
			case ON -> RelayCommand.ON;
			case OFF -> RelayCommand.OFF;
			case TOGGLE -> RelayCommand.TOGGLE;
			case LEVEL -> RelayCommand.level(request.level());
			default -> throw new IllegalArgumentException("Not for a relay: " + request);
		};
	}

	/** The first of them, and how many more. */
	private static List<Line.Said> few(List<Line.Said> failed) {
		if (failed.size() <= REASONS) return failed;
		List<Line.Said> few = new ArrayList<>(failed.subList(0, REASONS));
		few.add(Line.BASE_MORE.with(failed.size() - REASONS));
		return few;
	}

	// ------------------------------------------------------------------------------------------------ routines

	private static Reply routine(ServerPlayer player, JarvisServerBlockEntity base, BaseRequest request) {
		List<Routine> all = request.names().stream().map(base.routines()::named).filter(Objects::nonNull).distinct().toList();
		if (all.isEmpty()) return Reply.of(Line.BASE_NOWHERE.with());
		if (all.size() > 1) return Reply.which(all.stream().map(Routine::name).toList());
		return Reply.of(run(player, base, all.getFirst()));
	}

	/** From the screen of the server: what came of it is said by the speaker that is close to them. */
	static Answer run(ServerPlayer player, JarvisServerBlockEntity base, String name) {
		Answer refused = base.refuses(player, Right.COMMAND);
		if (refused != null) return refused;
		if (!base.works()) return base.state() == ServerState.SECOND ? Answer.SECOND : Answer.NO_CURRENT;
		if (Astral.is(player)) return Answer.NOT_ALLOWED;
		if (!(base.routines().named(name) instanceof Routine routine)) return Answer.GONE;
		List<Line.Said> said = run(player, base, routine);
		BlockPos speaker = base.speaker(player);
		if (speaker != null) BaseVoice.say(base, speaker, BaseVoice.near(base, speaker, player), said, player, Ask.NOTHING, List.of());
		return Answer.DONE;
	}

	/** Nobody asked for it: a pod that leaves or comes home does. What it does to suits is left out, or it could make another one leave. @return what could not be done */
	static List<Line.Said> byItself(JarvisServerBlockEntity base, Routine routine) {
		List<Routine.Step> steps = routine.steps().stream().filter(step -> !step.kind().isSuit()).toList();
		List<Line.Said> said = run(null, base, new Routine(routine.name(), steps));
		return said.size() == 1 ? List.of() : said;
	}

	/** Each step in its turn, whatever became of those before. @param player null when it is done by itself */
	private static List<Line.Said> run(ServerPlayer player, JarvisServerBlockEntity base, Routine routine) {
		if (routine.steps().isEmpty()) return List.of(Line.ROUTINE_EMPTY.with(routine.name()));
		int done = 0;
		List<Line.Said> failed = new ArrayList<>();
		for (Routine.Step step : routine.steps()) {
			Line.Said why = step.kind().isSuit() ? suit(player, base, step) : relay(player, base, step);
			if (why == null) done++;
			else if (!failed.contains(why)) failed.add(why);
		}
		if (failed.isEmpty()) return List.of(Line.ROUTINE_DONE.with(routine.name()));
		List<Line.Said> said = new ArrayList<>(List.of(Line.ROUTINE_PARTLY.with(routine.name(), done, routine.steps().size())));
		said.addAll(few(failed));
		return said;
	}

	/** Why not; null once it is done. */
	private static Line.Said relay(ServerPlayer player, JarvisServerBlockEntity base, Routine.Step step) {
		RelayCommand command = switch (step.kind()) {
			case ON -> RelayCommand.ON;
			case OFF -> RelayCommand.OFF;
			case TOGGLE -> RelayCommand.TOGGLE;
			case LEVEL -> RelayCommand.level(step.level());
			case SUIT_CALL, SUIT_HOME, SUIT_PROTECT -> throw new IllegalArgumentException("Not for a relay: " + step);
		};
		Answer answer = player == null ? base.command(step.relay(), command) : base.command(player, step.relay(), command);
		if (answer.isDone()) return null;
		Device relay = base.device(step.relay());
		return Line.BASE_FAILED.with((relay == null ? new Device(DeviceKind.RELAY, step.relay(), "", false) : relay).label(), answer.words());
	}

	private static Line.Said suit(ServerPlayer player, JarvisServerBlockEntity base, Routine.Step step) {
		if (!base.commandsSuits(player)) return Line.BASE_GUEST.with(base.ownerName());
		Line.Said first = Orders.suit(player, switch (step.kind()) {
			case SUIT_CALL -> Order.CALL_SUIT;
			case SUIT_HOME -> Order.STATION;
			case SUIT_PROTECT -> Order.PROTECT;
			case ON, OFF, TOGGLE, LEVEL -> throw new IllegalArgumentException("Not for a suit: " + step);
		}, step.suit()).getFirst();
		return Orders.isDone(first.line()) ? null : first;
	}
}
