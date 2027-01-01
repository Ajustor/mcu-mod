package com.mcumod.client.assistant;

import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import com.mcumod.assistant.BaseUnderstanding;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.ThingUnderstanding;
import com.mcumod.assistant.ThingUnderstanding.Asked;
import com.mcumod.assistant.Understanding;
import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.voice.Place;
import com.mcumod.client.assistant.voice.Speaker;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.core.assist.Assistants;
import com.mcumod.phases.stark.jarvis.Hearing;
import com.mcumod.phases.stark.jarvis.talk.BaseOrderPayload;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import com.mcumod.phases.stark.jarvis.talk.BaseTalk;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** What is said to the base the player is in, and what it answers: whoever is in its server hears them by a speaker on a wall, without a helmet or glasses. */
public final class BaseTalking {

	/** Ticks the microphone still expects the names of a base that has just stopped hearing: it opens again each time they change. */
	private static final int LINGER = 5 * 20;
	/** Ticks an assistant waits for what it asked. */
	static final int PATIENCE = 20 * 20;

	/** What may be named there. */
	public record Near(Assistant who, List<String> names, List<String> routines, boolean crafts) {
	}

	private static Near near;
	private static int lingers;

	/** The last thing asked of a base, then what it wants to know before it does it. */
	private static BaseRequest asked;
	private static Ask ask = Ask.NOTHING;
	private static List<String> choices = List.of();
	private static int patience;

	private BaseTalking() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BaseReplyPayload.TYPE, (payload, context) -> answered(payload));
	}

	static void reset() {
		near = null;
		forget();
	}

	/** What it asked is not to be answered any more. */
	static void forget() {
		asked = null;
		ask = Ask.NOTHING;
		choices = List.of();
	}

	static void tick() {
		Hearing hearing = JarvisBase.hearing();
		if (hearing != null) {
			lingers = LINGER;
			near = new Near(Assistant.byId(hearing.assistant()), hearing.names(), routines(), hearing.crafts());
		} else if (near != null && --lingers <= 0) near = null;
		if (ask != Ask.NOTHING && !Speaker.busy() && --patience <= 0) forget();
	}

	/** For the microphone: what it has to know the names of. Null away from any base. */
	public static Near near() {
		return near;
	}

	private static List<String> routines() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? List.of() : mc.player.getAttachedOrElse(BaseTalk.ROUTINES, List.of());
	}

	/** Who is in the server of the base that hears the player; null if none does. */
	static Assistant who() {
		return JarvisBase.hearing() instanceof Hearing hearing ? Assistant.byId(hearing.assistant()) : null;
	}

	/** Where that one speaks from. */
	static Place from() {
		return JarvisBase.hearing() instanceof Hearing hearing ? place(hearing.speaker()) : null;
	}

	/** Null: in their own head. So it is for a synthetic body no speaker is near to. */
	private static Place place(BlockPos speaker) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && SyntheticBody.is(player) && !JarvisRules.hears(Vec3.atCenterOf(speaker), player.getEyePosition())) return null;
		return new Place(Minecraft.getInstance().level.dimension(), Vec3.atCenterOf(speaker));
	}

	/** Whether that is for the base rather than for what they wear: they wear nothing, or they called the other one. @param own names of the one they wear; there: of the one in the base */
	static boolean isMeant(LocalPlayer player, String sentence, List<String> own, List<String> there) {
		if (JarvisBase.hearing() == null) return false;
		return !Assistants.shows(player) || Understanding.addressed(sentence, own) == null && Understanding.addressed(sentence, there) != null;
	}

	/**
	 * Sends that to the base, if it is something for a base.
	 *
	 * @param sentence without the name of the assistant
	 * @param meant    see {@link #isMeant}
	 * @param strict   the name of the assistant was not said, or somebody's was: what makes no sense was for somebody else, or about them
	 */
	static boolean takes(String sentence, boolean meant, boolean strict) {
		if (!(JarvisBase.hearing() instanceof Hearing hearing)) return false;
		boolean french = ModLanguage.french();
		if (ask == Ask.CONFIRM && asked != null && Boolean.FALSE.equals(ThingUnderstanding.agrees(sentence, french))) {
			forget();
			AssistantClient.say(who(), from(), List.of(Line.CRAFT_LEFT.with()));
			return true;
		}
		BaseRequest request = completed(sentence, french);
		if (request == null) request = read(sentence, french, hearing, !meant);
		if (request == null || request.kind() == Kind.UNKNOWN && Mind.isOn() || strict && (request.kind() == Kind.UNKNOWN || request.kind() == Kind.NOWHERE)) return false;
		return send(request);
	}

	/** What its owner gave a name to comes first, then the things of the game. */
	private static BaseRequest read(String sentence, boolean french, Hearing hearing, boolean equipped) {
		BaseRequest request = BaseUnderstanding.read(sentence, french, hearing.names(), routines(), equipped);
		if (request != null && request.kind() != Kind.NOWHERE && request.kind() != Kind.UNKNOWN || !(ThingUnderstanding.read(sentence, french, ThingNames.all()) instanceof Asked things)) return request;
		if (things.ids().isEmpty()) return request != null || !things.make() ? request : new BaseRequest(Kind.NOWHERE, List.of(), false, BaseRequest.NONE, things.said());
		return new BaseRequest(things.make() ? Kind.CRAFT : Kind.STOCK, things.ids().subList(0, Math.min(ThingNames.MOST, things.ids().size())), false, things.count(), "");
	}

	/** Whether the base that listens would do something of it, as it is. */
	static boolean knows(String sentence) {
		if (!(JarvisBase.hearing() instanceof Hearing hearing)) return false;
		BaseRequest request = completed(sentence, ModLanguage.french());
		if (request == null) request = read(sentence, ModLanguage.french(), hearing, true);
		return request != null && request.kind() != Kind.UNKNOWN && request.kind() != Kind.NOWHERE;
	}

	/** What was asked before, now that what was missing is told; null if this does not tell it. */
	private static BaseRequest completed(String sentence, boolean french) {
		if (asked == null) return null;
		return switch (ask) {
			case NOTHING -> null;
			case WHICH -> {
				if (asked.kind() == Kind.CRAFT) {
					List<String> names = choices.stream().map(ThingNames::name).toList(), chosen = BaseUnderstanding.choose(sentence, french, names);
					yield chosen.size() != 1 ? null : new BaseRequest(Kind.CRAFT, List.of(choices.get(names.indexOf(chosen.getFirst()))), false, asked.level(), "");
				}
				List<String> chosen = BaseUnderstanding.choose(sentence, french, choices);
				yield chosen.isEmpty() ? null : asked.with(chosen);
			}
			case CONFIRM -> Boolean.TRUE.equals(ThingUnderstanding.agrees(sentence, french)) ? asked.with(asked.names()) : null;
			case LEVEL -> {
				int much = BaseUnderstanding.level(sentence, french);
				yield much == BaseRequest.NONE ? null : asked.with(much);
			}
		};
	}

	static boolean send(BaseRequest request) {
		if (!ClientPlayNetworking.canSend(BaseOrderPayload.TYPE)) return false;
		forget();
		asked = request;
		ClientPlayNetworking.send(new BaseOrderPayload(request));
		return true;
	}

	private static void answered(BaseReplyPayload payload) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		List<Line.Said> said = payload.said();
		if (payload.yours()) {
			// Only this game knows what they called it.
			if (asked != null && asked.kind() == Kind.NOWHERE && !asked.about().isBlank()) {
				String about = asked.about();
				said = said.stream().map(one -> one.line() == Line.BASE_NOWHERE ? Line.BASE_NOWHERE_NAMED.with(Component.literal(about)) : one).toList();
			}
			ask = payload.ask();
			choices = payload.choices();
			patience = PATIENCE;
			if (ask != Ask.NOTHING) AssistantClient.attend();
		}
		AssistantClient.say(Assistant.byId(payload.assistant()), place(payload.speaker()), said);
	}
}
