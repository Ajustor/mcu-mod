package com.mcumod.client.assistant.voice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.voice.NameCheck.State;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NameCheckTest {

	@TempDir
	Path model;

	/** A model that only knows these words, as far as {@link Dictionary} reads one. */
	private Dictionary knowing(String... words) throws IOException {
		ByteBuffer out = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN);
		out.putInt(1).putInt(2125658996);
		text(out, "words");
		out.putLong(words.length).putLong(words.length);
		for (int i = 0; i < words.length; i++) {
			text(out, words[i]);
			out.putLong(i);
		}
		Files.createDirectories(model.resolve("graph"));
		Files.write(model.resolve("graph").resolve("Gr.fst"), java.util.Arrays.copyOf(out.array(), out.position()));
		return Dictionary.read(model);
	}

	private static void text(ByteBuffer out, String words) {
		byte[] bytes = words.getBytes(StandardCharsets.UTF_8);
		out.putInt(bytes.length).put(bytes);
	}

	@Test
	void tellsWhichNamesCanBeSaid() throws IOException {
		Dictionary words = knowing("porte", "du", "hangar", "vingt", "deux", "moulin", "l'", "atelier");
		for (String name : List.of("Porte du hangar", "PORTE", "Porte 22", "Moulin", "L'atelier")) assertEquals(State.HEARD, NameCheck.of(name, true, words).state(), name);
		NameCheck.Verdict verdict = NameCheck.of("Porte du Zglub", true, words);
		assertEquals(State.UNHEARD, verdict.state());
		assertEquals(List.of("zglub"), verdict.unknown());
		assertNull(verdict.instead());
		assertEquals(State.UNHEARD, NameCheck.of("Porte 30", true, words).state());
		assertEquals(State.UNHEARD, NameCheck.of("", true, words).state());
		assertEquals("porte du hangar", NameCheck.of("Porte du hangare", true, words).instead());
	}

	@Test
	void tellsWhichPlayersCanBeNamed() throws IOException {
		Dictionary words = knowing("dark", "wolf", "tony", "quarante", "deux", "gérard", "lui", "mark", "sept", "casque", "patron", "le");
		for (Someone one : List.of(new Someone("Dark_Wolf", ""), new Someone("DarkWolf", ""), new Someone("Tony42", ""), new Someone("xX_z0rg_Xx", "Gérard"), new Someone("zglub", "Le patron"), new Someone("Casque", "")))
			assertEquals(State.HEARD, NameCheck.of(one, true, words).state(), one.toString());
		assertEquals(State.UNHEARD, NameCheck.of(new Someone("Zglub", ""), true, words).state());
		// Not in the dictionary, but a word that is sounds the same: that one is listened for.
		assertEquals(State.HEARD, NameCheck.of(new Someone("Zglub", "Wolff"), true, words).state());
		assertEquals("wolf", words.heardAs("wolff", true));
		assertNull(words.heardAs("zglub", true));
		// In the dictionary, but an order would not be about them.
		for (Someone one : List.of(new Someone("Mark_7", ""), new Someone("Steve", "Lui"))) assertEquals(State.TAKEN, NameCheck.of(one, true, words).state(), one.toString());
	}
}
