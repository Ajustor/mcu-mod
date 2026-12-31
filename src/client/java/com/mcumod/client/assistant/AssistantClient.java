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
import com.mcumod.assistant.Understanding;
import com.mcumod.client.OldWorld;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.Place;
import com.mcumod.client.assistant.voice.Speaker;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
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

	/** Whoever answers what is no order; null for nobody. */
	public static Conversation conversation;

	private static final Alarm ENERGY = new Alarm(0.2f, 0.4f), OXYGEN = new Alarm(0.25f, 0.5f);
	/** How far it still is to space, for whoever flies there: from 500 blocks up. */
	private static final Alarm ABOVE = new Alarm(2 / 7f, 3 / 7f);
	private static final Map<SuitPiece, Alarm> ARMOR = new EnumMap<>(SuitPiece.class);
	private static int ticks, attentive, examples;
	/** Whoever is attentive is in the server of a base, and not in what the player wears. */
	private static boolean there;
	/** An order about one of several players, until the next sentence tells which; null for none. */
	private static Understanding.Meant doubt;
	private static int patience;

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
		BaseTalking.reset();
		AssistantHud.clear();
		Speaker.silence();
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		boolean here = player != null && mc.level != null && Assistants.available(player);
		BaseTalking.tick();
		PlayerNames.tick();
		Listener.tick(here);
		Speaker.tick(mc);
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
			answer(player, sentence, List.of(ClientSettings.get().name()), base == null ? List.of() : List.of(ClientSettings.get().name(base)), false);
		});
		return 1;
	}

	/** Out of the microphone. Whatever is not said to it is forgotten there and then. */
	public static void heard(String sentence) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !Assistants.available(player)) return;
		Assistant near = BaseTalking.who();
		List<String> own = called(Listener.names(), ClientSettings.get().assistant), base = near == null ? Listener.baseNames() : called(Listener.baseNames(), near);
		if (Understanding.addressed(sentence, both(own, base)) != null) {
			answer(player, sentence, own, base, true);
		} else if (attentive > 0) {
			boolean meant = there && JarvisBase.hearing() != null || !Assistants.shows(player);
			if (tells(player, sentence, true)) return;
			List<Someone> players = PlayerNames.spoken();
			Understanding.Meant wanted = Understanding.read(sentence, ModLanguage.french(), players, true);
			if (BaseTalking.takes(sentence, meant, true)) settled();
			else if (wanted != null && wanted.request().order() != Order.HELLO) ask(player, wanted, meant);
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
	}

	/** Something was asked that is not about what was in doubt. */
	private static void settled() {
		attentive = 0;
		doubt = null;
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

	/** @param own what the assistant they wear is called; base: the one of the base that hears them; heard: by the microphone, which may be mistaken */
	private static void answer(LocalPlayer player, String whole, List<String> own, List<String> base, boolean heard) {
		boolean french = ModLanguage.french(), meant = BaseTalking.isMeant(player, whole, own, base);
		String bare = BaseUnderstanding.without(whole, both(own, base)), rest = Understanding.addressed(whole, both(own, base)), sentence = rest == null ? whole : rest;
		if (tells(player, rest == null ? whole : bare, heard)) return;
		List<Someone> players = heard ? PlayerNames.spoken() : PlayerNames.written();
		// What the microphone could not tell counts there too: it may have been a name.
		Understanding.Meant wanted = Understanding.read(heard ? bare : sentence, french, players, heard);
		if (BaseTalking.takes(bare, meant, wanted != null && wanted.isAbout(players))) {
			settled();
			return;
		}
		if (wanted != null) {
			ask(player, wanted, meant);
			return;
		}
		if (conversation != null) {
			Minecraft mc = Minecraft.getInstance();
			conversation.answer(sentence, voice(meant), french).whenComplete((words, error) -> mc.execute(() -> {
				if (mc.player == null) return;
				if (error != null || words == null || words.isBlank()) say(List.of(Line.UNKNOWN.with()), meant);
				else say(voice(meant), meant ? BaseTalking.from() : null, Component.literal(words));
			}));
			return;
		}
		if (!meant || !BaseTalking.send(BaseRequest.unknown())) say(List.of(Line.UNKNOWN.with()), meant);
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
			default -> order(player, request);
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
		if (words.length() > 400) words = words.substring(0, 400);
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
