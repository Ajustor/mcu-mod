package com.mcumod.assistant.mind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mcumod.assistant.mind.MindClient.Fault;
import com.mcumod.assistant.mind.MindClient.Message;
import com.mcumod.assistant.mind.MindClient.MindException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MindTest {

	private HttpServer server;
	private final List<String> asked = Collections.synchronizedList(new ArrayList<>()), keys = Collections.synchronizedList(new ArrayList<>());
	private volatile int status = 200;
	private volatile String answer = "{}";
	/** What this one will not hear of, in the order it complains. */
	private volatile List<String> refuses = List.of();

	@BeforeEach
	void open() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			asked.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			keys.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
			if (status == 302) exchange.getResponseHeaders().add("Location", "/elsewhere");
			String whole = asked.getLast(), no = refuses.stream().filter(one -> whole.contains("\"" + one + "\"")).findFirst().orElse(null);
			byte[] body = (no == null ? answer : "{\"error\":{\"message\":\"Unsupported parameter: '" + no + "'." + (no.equals("max_tokens") ? " Use 'max_completion_tokens' instead." : "") + "\"}}").getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(no == null ? status : 400, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void close() {
		server.stop(0);
	}

	private String here() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	private static Fault fault(org.junit.jupiter.api.function.Executable what) {
		return assertThrows(MindException.class, what).fault;
	}

	@Test
	void addresses() {
		assertEquals("http://localhost:11434/v1", MindAddress.base("localhost:11434"));
		assertEquals("http://localhost:1234/v1", MindAddress.base(" http://localhost:1234/v1/ "));
		assertEquals("https://api.example.com/v1", MindAddress.base("api.example.com"));
		assertEquals("https://example.com/api/v1", MindAddress.base("https://example.com/api/v1/chat/completions"));
		for (String none : List.of("", "file:///c:/", "http://", "ftp://a.b", "https://me:secret@example.com", "a b c")) assertNull(MindAddress.base(none), none);
		assertTrue(MindAddress.isPrivate("http://192.168.1.20:11434/v1") && MindAddress.isPrivate("https://example.com/v1"));
		assertFalse(MindAddress.isPrivate("http://example.com/v1") || MindAddress.isPrivate("http://10.example.com/v1") || MindAddress.isPrivate("http://localhost.example.com/v1"));
	}

	@Test
	void asksAndIsAnswered() throws Exception {
		answer = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"<think>hm</think>**Bien** monsieur.\\n<do>décolle</do>\"}}]}";
		MindReply reply = new MindClient(here(), "k-1", "small").ask(List.of(new Message("system", "é"), new Message("user", "\"sors\" d'ici")));
		assertEquals(new MindReply("Bien monsieur.", List.of("décolle")), reply);
		assertTrue(asked.getFirst().startsWith("POST /v1/chat/completions "));
		var sent = JsonParser.parseString(asked.getFirst().substring(asked.getFirst().indexOf('{'))).getAsJsonObject();
		assertEquals("small", sent.get("model").getAsString());
		assertEquals("\"sors\" d'ici", sent.getAsJsonArray("messages").get(1).getAsJsonObject().get("content").getAsString());
		assertEquals("Bearer k-1", keys.getFirst());
	}

	@Test
	void whatGoesWrongIsTold() throws Exception {
		MindClient client = new MindClient(here(), "k-secret", "small");
		status = 401;
		answer = "{\"error\":{\"message\":\"bad key k-secret\"}}";
		MindException e = assertThrows(MindException.class, () -> client.ask(List.of()));
		assertEquals(Fault.KEY, e.fault);
		assertFalse(e.getMessage().contains("k-secret"));
		status = 404;
		assertEquals(Fault.MODEL, fault(() -> client.ask(List.of())));
		status = 200;
		answer = "{\"choices\":[]}";
		assertEquals(Fault.NOTHING, fault(() -> client.ask(List.of())));
		answer = "no json";
		assertEquals(Fault.NOTHING, fault(() -> client.ask(List.of())));
		String gone = here();
		server.stop(0);
		assertEquals(Fault.NOBODY, fault(() -> new MindClient(gone, "", "small").ask(List.of())));
		assertEquals(Fault.ADDRESS, fault(() -> new MindClient("", "", "small")));
		assertEquals(Fault.NOT_PRIVATE, fault(() -> new MindClient("http://example.com", "k", "small")));
	}

	@Test
	void littleFancy() throws Exception {
		answer = "{\"choices\":[{\"message\":{\"content\":\"Oui.\"}}]}";
		assertEquals("Oui.", new MindClient(here(), "", "small").ask(List.of()).words());
		assertEquals(0.2, sent(0).get("temperature").getAsDouble());
		assertTrue(sent(0).has("max_tokens"));
		assertEquals(1, asked.size());
	}

	@Test
	void whatIsRefusedIsLeftOut() throws Exception {
		answer = "{\"choices\":[{\"message\":{\"content\":\"Oui.\"}}]}";
		refuses = List.of("temperature");
		assertEquals("Oui.", new MindClient(here(), "", "small").ask(List.of()).words());
		assertEquals(2, asked.size());
		assertFalse(sent(1).has("temperature"));
		assertTrue(sent(1).has("max_tokens"));
		for (List<String> both : List.of(List.of("temperature", "max_tokens"), List.of("max_tokens", "temperature"))) {
			asked.clear();
			refuses = both;
			assertEquals("Oui.", new MindClient(here(), "", "small").ask(List.of()).words());
			assertEquals(3, asked.size());
			assertFalse(sent(2).has("temperature") || sent(2).has("max_tokens"));
			assertTrue(sent(2).has("max_completion_tokens"));
		}
		// Refused all the same: it is not asked for ever.
		asked.clear();
		refuses = List.of("temperature", "max_tokens", "messages");
		assertEquals(Fault.SERVER, fault(() -> new MindClient(here(), "", "small").ask(List.of())));
		assertEquals(3, asked.size());
	}

	private com.google.gson.JsonObject sent(int which) {
		return JsonParser.parseString(asked.get(which).substring(asked.get(which).indexOf('{'))).getAsJsonObject();
	}

	/** The key goes to nobody else. */
	@Test
	void followsNobody() throws Exception {
		status = 302;
		assertEquals(Fault.SERVER, fault(() -> new MindClient(here(), "k", "small").ask(List.of())));
		assertEquals(1, asked.size());
	}

	@Test
	void whatThereIsToChooseFrom() throws Exception {
		answer = "{\"object\":\"list\",\"data\":[{\"id\":\"qwen\"},{\"id\":\"llama\"},{}]}";
		assertEquals(List.of("llama", "qwen"), new MindClient(here(), "", "").models());
		assertEquals("null", keys.getFirst());
	}

	@Test
	void whatIsSaid() {
		assertNull(MindReply.of("<think>never ends"));
		assertEquals("Oui.", MindReply.of("well, well</think> Oui.").words());
		assertEquals(List.of("cap sur 10 20"), MindReply.of("<do>cap sur 10 20").orders());
		assertEquals("Un deux", MindReply.of("## Un\n- deux 🚀").words());
		assertEquals(3, MindReply.of("<do>a</do><do>b</do><do>c</do><do>d</do>").orders().size());
		assertTrue(MindReply.of("Une phrase entière. ".repeat(80)).words().length() <= MindReply.LONGEST);
	}
}
