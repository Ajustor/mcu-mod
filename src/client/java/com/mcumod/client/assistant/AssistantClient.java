package com.mcumod.client.assistant;

import com.mcumod.McuMod;
import com.mcumod.assistant.Alarm;
import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseUnderstanding;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.Order;
import com.mcumod.assistant.OrderPayload;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.assistant.Someone;
import com.mcumod.assistant.Suits;
import com.mcumod.assistant.ThingUnderstanding;
import com.mcumod.assistant.Understanding;
import com.mcumod.assistant.mind.MindClient.Fault;
import com.mcumod.assistant.mind.MindReply;
import com.mcumod.assistant.mind.Pending;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.assistant.travel.Travel;
import com.mcumod.client.OldWorld;
import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.mind.Persona;
import com.mcumod.client.assistant.travel.Autopilot;
import com.mcumod.client.assistant.travel.Spots;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.Place;
import com.mcumod.client.assistant.voice.Speaker;
import com.mcumod.client.compat.map.XaeroPlaces;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.JarvisServerScreen;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.assist.Scan;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.jarvis.Hearing;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The assistant on the player's side: takes what is typed ({@code /jarvis}) or heard, sends the orders to the server, says the
 * answers, and speaks up by itself when something runs low.
 */
public final class AssistantClient {

	/** After its name alone, how long the order may take to come without it. */
	private static final int ATTENTION = 6 * 20;
	private static final int EXAMPLES = 3;

	private static final Alarm ENERGY = new Alarm(0.2f, 0.4f), OXYGEN = new Alarm(0.25f, 0.5f);
	/** How far it still is to space, for whoever flies there: from 500 blocks up. */
	private static final Alarm ABOVE = new Alarm(2 / 7f, 3 / 7f);
	private static final Map<SuitPiece, Alarm> ARMOR = new EnumMap<>(SuitPiece.class);
	private static int ticks, examples;
	/** Read by the thread that listens too. */
	private static volatile int attentive;
	/** Whoever is attentive is in the server of a base, and not in what the player wears. */
	private static boolean there;
	/** An order about one of several players, until the next sentence tells which; null for none. */
	private static Understanding.Meant doubt;
	private static int patience;

	/** What the language model would do if it may: an order, or somewhere to go. */
	private record Plan(Understanding.Request request, Spot spot, boolean meant) {
	}

	private static final Pending<Plan> PLAN = new Pending<>();

	private AssistantClient() {
	}

	public static void register() {
		for (SuitPiece piece : SuitPiece.values()) ARMOR.put(piece, new Alarm(0.12f, 0.25f));
		ClientPlayNetworking.registerGlobalReceiver(ReplyPayload.TYPE, (payload, context) -> say(voice(!Assistants.shows(context.player())), null, payload.said()));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(ClientCommands.literal("jarvis")
				.executes(context -> typed(""))
				.then(ClientCommands.argument("sentence", StringArgumentType.greedyString()).executes(context -> typed(StringArgumentType.getString(context, "sentence"))))));
		ClientTickEvents.END_CLIENT_TICK.register(AssistantClient::tick);
		OldWorld.forget(AssistantClient::leave);
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			Listener.close();
			Speaker.close();
		});
		AssistantHud.register();
		Autopilot.register();
		XaeroPlaces.register();
		JarvisBase.register();
		BaseRoutines.register();
		BaseTalking.register();
		JarvisServerScreen.register();
		AlertBanner.listen(alert -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null || !Assistants.shows(player)) return; // a base has better things to say
			// Out loud only: the banner has it in writing already.
			String words = alert.title().getString() + ". " + alert.text().getString();
			AssistantHud.spoken(words);
			Speaker.say(words);
		});
	}

	private static void leave() {
		ENERGY.reset();
		OXYGEN.reset();
		ABOVE.reset();
		ARMOR.values().forEach(Alarm::reset);
		attentive = 0;
		doubt = null;
		PLAN.drop();
		BaseTalking.reset();
		Mind.leave();
		AssistantHud.clear();
		Speaker.silence();
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		boolean here = player != null && mc.level != null && Assistants.available(player);
		BaseTalking.tick();
		PlayerNames.tick();
		if (player != null && player.tickCount % 100 == 0) Spots.tick();
		Listener.tick(here);
		Speaker.tick(mc);
		if (here) PLAN.tick(mc.level.dimension(), !Speaker.busy());
		else PLAN.drop();
		if (!Speaker.busy()) {
			if (attentive > 0) attentive--;
			if (doubt != null && --patience <= 0) doubt = null;
		}
		if (here && Assistants.shows(player) && !mc.isPaused() && ++ticks % 10 == 0) watch(player);
	}

	// ------------------------------------------------------------------------------------------------ what it hears

	private static int typed(String sentence) {
		// The chat closes after the command.
		Minecraft.getInstance().execute(() -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null) return;
			if (!Assistants.available(player)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.assistant_away"));
				return;
			}
			Assistant base = BaseTalking.who();
			answer(player, sentence, "", List.of(ClientSettings.get().name()), base == null ? List.of() : List.of(ClientSettings.get().name(base)), false);
		});
		return 1;
	}

	/**
	 * Out of the microphone. Whatever is not said to it is forgotten there and then.
	 *
	 * @param free the same without expecting any word, once that is known: worse for orders, better for everything else; null if nobody listened that way
	 */
	public static void heard(String sentence, CompletableFuture<String> free) {
		if (free == null || !Mind.isOn() || isClear(sentence)) heard(sentence, "");
		else free.completeOnTimeout("", 8, TimeUnit.SECONDS).thenAccept(text -> Minecraft.getInstance().execute(() -> heard(sentence, text)));
	}

	/** An order beyond doubt, or nothing for the assistant: nobody waits then for what the other ear makes of it. */
	private static boolean isClear(String sentence) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return true;
		Assistant near = BaseTalking.who();
		String rest = Understanding.addressed(sentence, both(called(Listener.names(), ClientSettings.get().assistant), near == null ? Listener.baseNames() : called(Listener.baseNames(), near)));
		if (rest == null && attentive <= 0) return true;
		String said = rest == null ? sentence : rest;
		if (said.isBlank() || doubt != null || PLAN.isWaiting() && ThingUnderstanding.agrees(said, ModLanguage.french()) != null || Autopilot.isOn() && Travel.isHalt(said) || BaseTalking.knows(said)) return true;
		boolean french = ModLanguage.french();
		if (Travel.read(said, french) instanceof Travel.Wish wish) return wish.kind() != Travel.Kind.GO || wish.at() != null || Travel.choose(wish.name(), Spots.all(player), Spots.world(player), player.getX(), player.getZ()) != null;
		List<Someone> players = PlayerNames.spoken();
		Understanding.Meant wanted = Understanding.read(said, french, players, true);
		return wanted != null && (wanted.isAbout(players) || !Understanding.isTalk(said, wanted.request(), french));
	}

	/** Whether what comes next is for it, even without its name. Asked by the thread that listens. */
	public static boolean isAttentive() {
		return attentive > 0;
	}

	private static void heard(String sentence, String free) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !Assistants.available(player)) return;
		Assistant near = BaseTalking.who();
		List<String> own = called(Listener.names(), ClientSettings.get().assistant), base = near == null ? Listener.baseNames() : called(Listener.baseNames(), near);
		if (Understanding.addressed(sentence, both(own, base)) != null) {
			answer(player, sentence, free, own, base, true);
		} else if (settles(player, sentence)) {
			return; // it asked: no need for its name
		} else if (attentive > 0) {
			boolean meant = there && JarvisBase.hearing() != null || !Assistants.shows(player);
			if (tells(player, sentence, true)) return;
			if (travels(player, sentence, meant) || travels(player, free, meant)) return;
			List<Someone> players = PlayerNames.spoken();
			Understanding.Meant wanted = Understanding.read(sentence, ModLanguage.french(), players, true);
			if (BaseTalking.takes(sentence, meant, true)) settled();
			else if (wanted != null && wanted.request().order() != Order.HELLO && (free.isBlank() || wanted.isAbout(players) || !Understanding.isTalk(free, wanted.request(), ModLanguage.french()))) ask(player, wanted, meant);
			else if (Mind.isOn() && free.strip().contains(" ")) think(player, free, meant);
		}
	}

	/** @param heard what the microphone makes of the name of that one: nothing as long as it was never open */
	private static List<String> called(List<String> heard, Assistant who) {
		return heard.isEmpty() ? List.of(ClientSettings.get().name(who)) : heard;
	}

	/** The base that has just asked something listens to what follows. */
	static void attend() {
		attentive = ATTENTION;
		there = true;
		doubt = null;
		PLAN.drop();
	}

	/** Something was asked that is not about what was in doubt. */
	private static void settled() {
		attentive = 0;
		doubt = null;
		PLAN.drop();
	}

	/** Whether that is the yes or the no to what the language model wanted to do. Everything may have changed since it asked. */
	private static boolean settles(LocalPlayer player, String sentence) {
		if (!PLAN.isWaiting() || Autopilot.isOn() && Travel.isHalt(sentence) || !(ThingUnderstanding.agrees(sentence, ModLanguage.french()) instanceof Boolean yes)) return false;
		Plan plan = PLAN.take();
		settled();
		if (!yes) say(List.of(Line.MIND_LEFT.with()), plan.meant());
		else if (plan.spot() != null) say(List.of(Autopilot.go(player, plan.spot())), plan.meant());
		else if (!isPossible(player, plan.request().order())) say(List.of(Line.MIND_LATE.with()), plan.meant());
		else {
			if (plan.request().order() == Order.LAND) Autopilot.stop();
			order(player, plan.request());
		}
		return true;
	}

	private static boolean isPossible(LocalPlayer player, Order order) {
		return Persona.isPossible(order, player.getAbilities().flying, player.onGround());
	}

	/** Whether that tells which player was meant: the order is given, then. */
	private static boolean tells(LocalPlayer player, String sentence, boolean heard) {
		if (doubt == null || !(Understanding.choose(sentence, ModLanguage.french(), doubt.which(), heard) instanceof Someone one)) return false;
		Understanding.Request request = doubt.request();
		settled();
		order(player, new Understanding.Request(request.order(), request.suit(), one.name()));
		return true;
	}

	private static List<String> both(List<String> own, List<String> base) {
		return Stream.concat(own.stream(), base.stream()).distinct().toList();
	}

	/** @param free see {@link #heard}; own: what the assistant they wear is called; base: the one of the base that hears them; heard: by the microphone, which may be mistaken */
	private static void answer(LocalPlayer player, String whole, String free, List<String> own, List<String> base, boolean heard) {
		boolean french = ModLanguage.french(), meant = BaseTalking.isMeant(player, whole, own, base);
		String bare = BaseUnderstanding.without(whole, both(own, base)), rest = Understanding.addressed(whole, both(own, base)), sentence = rest == null ? whole : rest;
		if (settles(player, rest == null ? whole : bare) || tells(player, rest == null ? whole : bare, heard)) return;
		String open = free.isBlank() ? sentence : BaseUnderstanding.without(free, both(own, base));
		if (travels(player, sentence, meant) || travels(player, open, meant)) return;
		List<Someone> players = heard ? PlayerNames.spoken() : PlayerNames.written();
		// What the microphone could not tell counts there too: it may have been a name.
		Understanding.Meant wanted = Understanding.read(heard ? bare : sentence, french, players, heard);
		if (BaseTalking.takes(bare, meant, wanted != null && wanted.isAbout(players))) {
			settled();
			return;
		}
		if (wanted != null && !(Mind.isOn() && !wanted.isAbout(players) && Understanding.isTalk(open, wanted.request(), french))) {
			ask(player, wanted, meant);
			return;
		}
		if (Mind.isOn() && !open.isBlank()) {
			think(player, open, meant);
			return;
		}
		if (!meant || !BaseTalking.send(BaseRequest.unknown())) say(List.of(Line.UNKNOWN.with()), meant);
	}

	/** What is no order goes to the player's own language model, if they have one. Orders go on meanwhile: nothing waits for this. */
	private static void think(LocalPlayer player, String sentence, boolean meant) {
		attentive = 0;
		doubt = null;
		if (!Mind.ask(player, voice(meant), sentence, ModLanguage.french(), (reply, fault) -> thought(reply, fault, meant))) say(List.of(Line.MIND_BUSY.with()), meant);
	}

	private static void thought(MindReply reply, Fault fault, boolean meant) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !Assistants.available(player)) return;
		if (reply == null) {
			say(List.of(Line.MIND_AWAY.with()), meant);
			player.sendOverlayMessage(Component.translatable("settings.mcu.mind_fault." + fault.name().toLowerCase(Locale.ROOT)));
			return;
		}
		Plan plan = null;
		List<String> free = new ArrayList<>();
		for (String order : reply.orders()) {
			Plan one = plan(player, order, meant);
			if (one == null) free.add(order);
			else if (plan == null) plan = one;
		}
		MutableComponent text = Component.literal(reply.words());
		if (plan != null) {
			BaseTalking.forget(); // one question at a time
			PLAN.offer(plan, player.level().dimension());
			if (!reply.words().isEmpty()) text.append(" ");
			text.append(Component.translatable("assistant.mcu." + voice(meant).id() + "." + Line.MIND_ASK.id(), action(plan)));
		}
		if (!text.getString().isEmpty()) say(voice(meant), meant ? BaseTalking.from() : null, text);
		free.forEach(order -> obey(player, order, meant));
		if (Listener.open()) {
			attentive = ATTENTION; // one may go on without its name
			there = meant;
		}
	}

	/** What the model wants done is read like anything a player says. Null for what needs no yes, and for what it may not do at all. */
	private static Plan plan(LocalPlayer player, String order, boolean meant) {
		boolean french = ModLanguage.french();
		if (Travel.read(order, french) instanceof Travel.Wish wish) {
			if (wish.kind() != Travel.Kind.GO) return null;
			Spot spot = spot(player, wish);
			if (spot != null) return new Plan(null, spot, meant);
			if (!isLoose(wish, order)) return null;
		}
		Understanding.Meant wanted = Understanding.read(order, french, List.of(), false);
		if (wanted == null || !wanted.which().isEmpty() || !Persona.asks(wanted.request().order()) || !isPossible(player, wanted.request().order())) return null;
		return new Plan(wanted.request(), null, meant);
	}

	/** What it is about to do, for "Shall I ...". */
	private static Component action(Plan plan) {
		if (plan.spot() != null) return Component.translatable("assistant.mcu.action.travel", plan.spot().name());
		String key = "assistant.mcu.action." + plan.request().order().id(), suit = plan.request().suit();
		return suit.isEmpty() ? Component.translatable(key) : Component.translatable(key + ".suit", Suits.name(suit));
	}

	/** What changes nothing is done at once, as the player's own orders are: the server decides. */
	private static void obey(LocalPlayer player, String order, boolean meant) {
		if (travels(player, order, meant)) return;
		Understanding.Meant wanted = Understanding.read(order, ModLanguage.french(), List.of(), false);
		if (wanted == null || !wanted.which().isEmpty() || !Persona.may(wanted.request().order()) || Persona.asks(wanted.request().order())) {
			McuMod.LOGGER.debug("The language model wanted something it may not do: {}", order);
			return;
		}
		order(player, wanted.request());
	}

	// ------------------------------------------------------------------------------------------------ where to

	private static Spot spot(LocalPlayer player, Travel.Wish wish) {
		int[] at = wish.at();
		return at == null ? Travel.choose(wish.name(), Spots.all(player), Spots.world(player), player.getX(), player.getZ())
				: new Spot(Arrays.stream(at).mapToObj(String::valueOf).collect(Collectors.joining(", ")), Spots.world(player), at[0], at.length == 3 ? at[1] : 0, at[at.length - 1], at.length == 3);
	}

	/** It names no place there is, and may well be about something else. */
	private static boolean isLoose(Travel.Wish wish, String sentence) {
		return !wish.sure() || wish.name().isEmpty() && !sentence.contains("pilot");
	}

	/** The pilot, if that is for it. */
	private static boolean travels(LocalPlayer player, String sentence, boolean meant) {
		if (sentence.isBlank()) return false;
		Travel.Wish wish = Travel.read(sentence, ModLanguage.french());
		if (wish == null) {
			if (!Autopilot.isOn() || !Travel.isHalt(sentence)) return false;
			wish = Travel.HALT;
		}
		List<Line.Said> said;
		switch (wish.kind()) {
			case STOP -> said = List.of((Autopilot.stop() ? Line.PILOT_OFF : Line.PILOT_NONE).with());
			case WHERE -> said = List.of(places(player));
			default -> {
				Spot spot = spot(player, wish);
				if (spot == null && isLoose(wish, sentence)) return false;
				said = List.of(spot != null ? Autopilot.go(player, spot) : wish.name().isEmpty() ? places(player) : Line.PILOT_UNKNOWN.with(wish.name()));
			}
		}
		settled();
		say(said, meant);
		return true;
	}

	/** The nearest ones there are. */
	private static Line.Said places(LocalPlayer player) {
		String all = Spots.all(player).stream().filter(spot -> spot.world().equals(Spots.world(player))).sorted(Comparator.comparingDouble((Spot spot) -> spot.from(player.getX(), player.getZ()))).limit(6)
				.map(spot -> spot.name() + " (" + Autopilot.distance(spot.from(player.getX(), player.getZ())).getString() + ")").collect(Collectors.joining(", "));
		return all.isEmpty() ? Line.PILOT_NO_PLACES.with() : Line.PILOT_PLACES.with(all);
	}

	/** Something that happened, by the one they wear. */
	public static void tell(Line.Said said) {
		say(said);
	}

	/** @param meant for the base that hears them, whose assistant then answers what needs no server */
	private static void ask(LocalPlayer player, Understanding.Meant wanted, boolean meant) {
		settled();
		Understanding.Request request = wanted.request();
		if (!wanted.which().isEmpty()) {
			BaseTalking.forget();
			doubt = wanted;
			patience = BaseTalking.PATIENCE;
			attentive = ATTENTION;
			there = meant;
			say(List.of(Line.WHO_WHICH.with(wanted.which().stream().map(one -> one.nickname().isEmpty() ? one.name() : one.nickname()).collect(Collectors.joining(", ")))), meant);
			return;
		}
		if (request.who().equals(Understanding.SOMEBODY)) {
			say(List.of(Line.WHO.with()), meant);
			return;
		}
		switch (request.order()) {
			case HELLO -> {
				attentive = ATTENTION;
				there = meant;
				if (!meant || !BaseTalking.send(BaseRequest.hello())) say(List.of(Line.HELLO.with()), meant);
			}
			case HELP -> say(List.of(Line.HELP.with(examples(meant))), meant);
			case STOP_LISTENING -> {
				ClientSettings.get().listening = false;
				ClientSettings.get().save();
				say(List.of(Line.SILENT.with()), meant);
			}
			default -> {
				if (request.order() == Order.LAND) Autopilot.stop();
				order(player, request);
			}
		}
	}

	private static void order(LocalPlayer player, Understanding.Request request) {
		String who = request.who().substring(0, Math.min(request.who().length(), OrderPayload.MAX_WHO)); // any word that was typed
		if (ClientPlayNetworking.canSend(OrderPayload.TYPE)) ClientPlayNetworking.send(new OrderPayload(request.order().id(), request.suit(), who, seen(player)));
		else player.sendOverlayMessage(Component.translatable("message.mcu.assistant_no_answer"));
	}

	/** Whoever is looked at, or -1: the server sees for itself whether that can be. */
	private static int seen(LocalPlayer player) {
		return Scan.of(player) instanceof Scan scan ? scan.seen().getId() : -1;
	}

	/** A few at a time, others the next time. */
	private static String examples(boolean meant) {
		boolean french = ModLanguage.french();
		List<String> all = new ArrayList<>();
		if (BaseTalking.near() instanceof BaseTalking.Near near) all.addAll(BaseUnderstanding.examples(french, near.names(), near.routines()));
		// A guest is only heard about the base.
		if (!meant || all.isEmpty() || JarvisBase.hearing() instanceof Hearing hearing && hearing.suits()) Arrays.stream(Order.values()).filter(o -> !o.isLocal()).map(o -> o.example(french)).forEach(all::add);
		int from = examples % all.size();
		examples = (from + EXAMPLES) % all.size();
		return java.util.stream.IntStream.range(0, Math.min(EXAMPLES, all.size())).mapToObj(i -> all.get((from + i) % all.size())).collect(Collectors.joining(", ")) + ".";
	}

	// ------------------------------------------------------------------------------------------------ what it says

	private static void say(Line.Said said) {
		say(List.of(said), false);
	}

	/** @param there the one in the base says it, by its speaker; or else the one they wear, in their ear */
	private static void say(List<Line.Said> all, boolean there) {
		say(voice(there), there ? BaseTalking.from() : null, all);
	}

	private static Assistant voice(boolean there) {
		return there && BaseTalking.who() instanceof Assistant base ? base : ClientSettings.get().assistant;
	}

	static void say(Assistant who, Place from, List<Line.Said> all) {
		if (all.isEmpty()) return;
		MutableComponent text = Component.empty();
		for (Line.Said said : all) {
			if (!text.getSiblings().isEmpty()) text.append(" ");
			text.append(Component.translatable("assistant.mcu." + who.id() + "." + said.line().id(), said.values().toArray()));
		}
		say(who, from, text);
	}

	private static void say(Assistant who, Place from, Component text) {
		// One line, whatever a creature is called.
		String words = text.getString().replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
		if (words.length() > MindReply.LONGEST + 1) words = words.substring(0, MindReply.LONGEST);
		McuMod.LOGGER.debug("Assistant: {}", words);
		AssistantHud.show(who, words);
		Speaker.say(words, who, from);
	}

	// ------------------------------------------------------------------------------------------------ what it notices

	private static void watch(LocalPlayer player) {
		float energy = Suits.energy(player);
		if (energy >= 0 && ENERGY.rings(energy)) say(Line.LOW_ENERGY.with(Math.round(100 * energy)));
		for (Map.Entry<SuitPiece, Float> piece : Suits.armor(player).entrySet()) {
			if (ARMOR.get(piece.getKey()).rings(piece.getValue())) {
				say(Line.LOW_ARMOR.with(Component.translatable("assistant.mcu.piece." + piece.getKey().name().toLowerCase(Locale.ROOT)), Math.round(100 * piece.getValue())));
			}
		}
		float air = Suits.air(player);
		if (OXYGEN.rings(air)) say(Line.LOW_OXYGEN.with(Math.round(100 * air)));
		boolean up = Space.hasAir(player.level()) && !player.isPassenger();
		if (ABOVE.rings(up && !Vacuum.canGoOut(player) ? (float) (1 - Math.min(player.getY(), Orbit.EDGE) / Orbit.EDGE) : 1)) say(Line.NOT_AIRTIGHT.with());
	}
}
