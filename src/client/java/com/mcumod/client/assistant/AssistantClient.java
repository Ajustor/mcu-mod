package com.mcumod.client.assistant;

import com.mcumod.McuMod;
import com.mcumod.assistant.Alarm;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.Order;
import com.mcumod.assistant.OrderPayload;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.assistant.Suits;
import com.mcumod.assistant.Understanding;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.Speaker;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.JarvisServerScreen;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.assist.Scan;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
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
	private static final Map<SuitPiece, Alarm> ARMOR = new EnumMap<>(SuitPiece.class);
	private static int ticks, attentive, examples;

	private AssistantClient() {
	}

	public static void register() {
		for (SuitPiece piece : SuitPiece.values()) ARMOR.put(piece, new Alarm(0.12f, 0.25f));
		ClientPlayNetworking.registerGlobalReceiver(ReplyPayload.TYPE, (payload, context) -> say(payload.said()));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(ClientCommands.literal("jarvis")
				.executes(context -> typed(""))
				.then(ClientCommands.argument("sentence", StringArgumentType.greedyString()).executes(context -> typed(StringArgumentType.getString(context, "sentence"))))));
		ClientTickEvents.END_CLIENT_TICK.register(AssistantClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(AssistantClient::leave));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			Listener.close();
			Speaker.close();
		});
		AssistantHud.register();
		JarvisBase.register();
		BaseRoutines.register();
		JarvisServerScreen.register();
		AlertBanner.listen(alert -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null || !Assistants.available(player)) return;
			// Out loud only: the banner has it in writing already.
			String words = alert.title().getString() + ". " + alert.text().getString();
			AssistantHud.spoken(words);
			Speaker.say(words);
		});
	}

	private static void leave() {
		ENERGY.reset();
		OXYGEN.reset();
		ARMOR.values().forEach(Alarm::reset);
		attentive = 0;
		AssistantHud.clear();
		Speaker.silence();
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		boolean here = player != null && mc.level != null && Assistants.available(player);
		Listener.tick(here);
		Speaker.tick(mc);
		if (attentive > 0 && !Speaker.busy()) attentive--;
		if (here && !mc.isPaused() && ++ticks % 10 == 0) watch(player);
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
			String rest = Understanding.addressed(sentence, List.of(ClientSettings.get().name()));
			answer(player, rest == null ? sentence : rest);
		});
		return 1;
	}

	/** Out of the microphone. Whatever is not said to it is forgotten there and then. */
	public static void heard(String sentence) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !Assistants.available(player)) return;
		String rest = Understanding.addressed(sentence, Listener.names());
		if (rest != null) {
			answer(player, rest);
		} else if (attentive > 0 && Understanding.read(sentence, ModLanguage.french()) instanceof Understanding.Request request && request.order() != Order.HELLO) {
			ask(player, request);
		}
	}

	private static void answer(LocalPlayer player, String sentence) {
		boolean french = ModLanguage.french();
		// The microphone knows no player by name: whatever it makes of one is only looked for among those who play.
		Understanding.Request request = Understanding.read(sentence, french, player.connection.getOnlinePlayers().stream().map(p -> p.getProfile().name()).toList());
		if (request != null) {
			ask(player, request);
			return;
		}
		if (conversation != null) {
			Minecraft mc = Minecraft.getInstance();
			conversation.answer(sentence, ClientSettings.get().assistant, french).whenComplete((words, error) -> mc.execute(() -> {
				if (mc.player == null) return;
				if (error != null || words == null || words.isBlank()) say(Line.UNKNOWN.with());
				else say(Component.literal(words));
			}));
			return;
		}
		say(Line.UNKNOWN.with());
	}

	private static void ask(LocalPlayer player, Understanding.Request request) {
		attentive = 0;
		switch (request.order()) {
			case HELLO -> {
				attentive = ATTENTION;
				say(Line.HELLO.with());
			}
			case HELP -> say(Line.HELP.with(examples()));
			case STOP_LISTENING -> {
				ClientSettings.get().listening = false;
				ClientSettings.get().save();
				say(Line.SILENT.with());
			}
			default -> {
				if (ClientPlayNetworking.canSend(OrderPayload.TYPE)) ClientPlayNetworking.send(new OrderPayload(request.order().id(), request.suit(), request.who(), seen(player)));
				else player.sendOverlayMessage(Component.translatable("message.mcu.assistant_no_answer"));
			}
		}
	}

	/** Whoever is looked at, or -1: the server sees for itself whether that can be. */
	private static int seen(LocalPlayer player) {
		return Scan.of(player) instanceof Scan scan ? scan.seen().getId() : -1;
	}

	/** A few at a time, others the next time. */
	private static String examples() {
		List<Order> all = Arrays.stream(Order.values()).filter(o -> !o.isLocal()).toList();
		boolean french = ModLanguage.french();
		int from = examples;
		examples = (examples + EXAMPLES) % all.size();
		return java.util.stream.IntStream.range(0, EXAMPLES).mapToObj(i -> all.get((from + i) % all.size()).example(french)).collect(Collectors.joining(", ")) + ".";
	}

	// ------------------------------------------------------------------------------------------------ what it says

	private static void say(Line.Said said) {
		say(List.of(said));
	}

	private static void say(List<Line.Said> all) {
		if (all.isEmpty()) return;
		MutableComponent text = Component.empty();
		for (Line.Said said : all) {
			if (!text.getSiblings().isEmpty()) text.append(" ");
			text.append(Component.translatable("assistant.mcu." + ClientSettings.get().assistant.id() + "." + said.line().id(), said.values().toArray()));
		}
		say(text);
	}

	private static void say(Component text) {
		// One line, whatever a creature is called.
		String words = text.getString().replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
		if (words.length() > 400) words = words.substring(0, 400);
		McuMod.LOGGER.debug("Assistant: {}", words);
		AssistantHud.show(ClientSettings.get().name(), words);
		Speaker.say(words);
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
	}
}
