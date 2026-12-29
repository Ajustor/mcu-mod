package com.mcumod.compat.voicechat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.Event;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What is done with the events of the voice chat, which is not there: only its interface is. */
class HelmetVoicePluginTest {

	private static final UUID TONY = new UUID(0, 1), STEVE = new UUID(0, 2), MUSIC = new UUID(0, 3);

	private final Map<Class<?>, Consumer<? super Event>> listeners = new HashMap<>();

	@BeforeEach
	void listen() {
		HelmetVoicePlugin.listen(new EventRegistration() {
			@Override
			@SuppressWarnings("unchecked")
			public <T extends Event> void registerEvent(Class<T> kind, Consumer<T> listener, int priority) {
				listeners.put(kind, event -> listener.accept((T) event));
			}
		});
		HelmetVoices.HERE.wear(Map.of(TONY, Helmet.SUIT), 100);
	}

	@AfterEach
	void silence() {
		HelmetVoices.HERE.wear(Map.of(), 0);
		HelmetVoices.HERE.forget(System.nanoTime() + 10_000_000_000L);
	}

	private static short[] note() {
		short[] note = new short[960];
		for (int i = 0; i < note.length; i++) note[i] = (short) (9000 * Math.sin(2 * Math.PI * 440 * i / 48000));
		return note;
	}

	/** What the listener makes of it; null if it leaves the event alone. */
	private <T extends ClientReceiveSoundEvent> short[] made(Class<T> kind, UUID channel, UUID entity, short[] samples) {
		short[][] set = new short[1][];
		listeners.get(kind).accept(kind.cast(Proxy.newProxyInstance(kind.getClassLoader(), new Class<?>[]{kind}, (event, method, args) -> switch (method.getName()) {
			case "getId" -> channel;
			case "getEntityId" -> entity;
			case "getRawAudio" -> samples;
			case "setRawAudio" -> {
				set[0] = (short[]) args[0];
				yield null;
			}
			default -> throw new AssertionError(method);
		})));
		return set[0];
	}

	@Test
	void someoneNearby() {
		short[] made = made(ClientReceiveSoundEvent.EntitySound.class, TONY, TONY, note());
		assertEquals(960, made.length);
		assertFalse(Arrays.equals(note(), made));
		assertFalse(Arrays.equals(note(), made(ClientReceiveSoundEvent.EntitySound.class, MUSIC, TONY, note())), "whatever the channel");
	}

	@Test
	void someoneOfTheGroup() {
		short[] made = made(ClientReceiveSoundEvent.StaticSound.class, TONY, null, note());
		assertEquals(960, made.length);
		assertFalse(Arrays.equals(note(), made));
	}

	/** No helmet, too far to be known, or a channel that is nobody's: neither changed nor given back. */
	@Test
	void anythingElseIsLeftAlone() {
		short[] given = note();
		assertNull(made(ClientReceiveSoundEvent.EntitySound.class, STEVE, STEVE, given));
		assertNull(made(ClientReceiveSoundEvent.StaticSound.class, STEVE, null, given));
		assertNull(made(ClientReceiveSoundEvent.StaticSound.class, MUSIC, null, given));
		assertArrayEquals(note(), given);
		assertNull(made(ClientReceiveSoundEvent.StaticSound.class, TONY, null, new short[0]), "the end of what was said");
	}

	/** Joining a group in the middle of a word: the same voice, the same channel, no click. */
	@Test
	void fromOneKindToTheOther() {
		short[] twice = new short[1920];
		for (int i = 0; i < twice.length; i++) twice[i] = (short) (9000 * Math.sin(2 * Math.PI * 440 * i / 48000));
		short[] first = made(ClientReceiveSoundEvent.EntitySound.class, TONY, TONY, Arrays.copyOf(twice, 960)), second = made(ClientReceiveSoundEvent.StaticSound.class, TONY, null, Arrays.copyOfRange(twice, 960, 1920));
		new HelmetFilter().process(twice, Helmet.SUIT, 100);
		assertArrayEquals(Arrays.copyOf(twice, 960), first);
		assertArrayEquals(Arrays.copyOfRange(twice, 960, 1920), second);
	}
}
