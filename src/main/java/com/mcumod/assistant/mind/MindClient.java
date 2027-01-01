package com.mcumod.assistant.mind;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Speaks to a language model by the interface most of them share: that of OpenAI. Goes nowhere but to the address it is given, follows no
 * redirection, and never tells anybody the key, itself included. Every call waits: not to be made by the game's own thread. No Minecraft here.
 */
public final class MindClient {

	/** Why there is no answer. */
	public enum Fault {
		ADDRESS, NOT_PRIVATE, NOBODY, SLOW, KEY, MODEL, SERVER, NOTHING
	}

	public static final class MindException extends Exception {
		public final Fault fault;
		/** What the server said of it; may be empty. */
		public final String detail;

		MindException(Fault fault, String detail) {
			super(fault + (detail.isEmpty() ? "" : ": " + detail));
			this.fault = fault;
			this.detail = detail;
		}
	}

	/** @param role {@code system}, {@code user} or {@code assistant} */
	public record Message(String role, String content) {
	}

	private static final Duration REACHED = Duration.ofSeconds(6), ANSWERED = Duration.ofSeconds(90), LISTED = Duration.ofSeconds(10);
	private static final int LARGEST = 2 << 20, WORDS = 400;
	/** Small models only keep to the form of an order when they are left little fancy. */
	private static final double TEMPERATURE = 0.2;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(REACHED).followRedirects(HttpClient.Redirect.NEVER).version(HttpClient.Version.HTTP_1_1).build();

	private final String base, key, model;

	/** @param key empty for none */
	public MindClient(String address, String key, String model) throws MindException {
		base = MindAddress.base(address);
		if (base == null) throw new MindException(Fault.ADDRESS, "");
		this.key = key == null ? "" : key.strip();
		if (!this.key.isEmpty() && !MindAddress.isPrivate(base)) throw new MindException(Fault.NOT_PRIVATE, "");
		if (this.key.chars().anyMatch(c -> c < 33 || c > 126)) throw new MindException(Fault.KEY, "");
		this.model = model == null ? "" : model.strip();
	}

	public MindReply ask(List<Message> messages) throws MindException, InterruptedException {
		JsonObject body = new JsonObject();
		body.addProperty("model", model);
		JsonArray all = new JsonArray();
		for (Message message : messages) {
			JsonObject one = new JsonObject();
			one.addProperty("role", message.role);
			one.addProperty("content", message.content);
			all.add(one);
		}
		body.add("messages", all);
		body.addProperty("stream", false);
		body.addProperty("max_tokens", WORDS);
		body.addProperty("temperature", TEMPERATURE);
		MindReply reply = MindReply.read(send(body));
		if (reply == null) throw new MindException(Fault.NOTHING, "");
		return reply;
	}

	/** What some of them refuse is left out, or called as they want it: one thing at a time, for they only tell of the first. */
	private String send(JsonObject body) throws MindException, InterruptedException {
		while (true) {
			try {
				return send(request("/chat/completions", ANSWERED).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build());
			} catch (MindException e) {
				if (e.fault != Fault.SERVER) throw e;
				if (e.detail.contains("max_completion_tokens") && body.has("max_tokens")) {
					// The newest models of OpenAI want it called otherwise.
					body.remove("max_tokens");
					body.addProperty("max_completion_tokens", WORDS * 4);
				} else if (e.detail.contains("temperature") && body.has("temperature")) body.remove("temperature");
				else throw e;
			}
		}
	}

	/** Those there are to choose from, by name. */
	public List<String> models() throws MindException, InterruptedException {
		String answer = send(request("/models", LISTED).GET().build());
		List<String> all = new ArrayList<>();
		try {
			if (JsonParser.parseString(answer).getAsJsonObject().get("data") instanceof JsonArray data) {
				for (JsonElement one : data) if (one instanceof JsonObject o && o.get("id") instanceof JsonElement id && id.isJsonPrimitive()) all.add(id.getAsString());
			}
		} catch (JsonParseException | IllegalStateException e) {
			throw new MindException(Fault.SERVER, "");
		}
		all.sort(String.CASE_INSENSITIVE_ORDER);
		return all;
	}

	private HttpRequest.Builder request(String path, Duration patience) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path)).timeout(patience).header("Accept", "application/json");
		return key.isEmpty() ? request : request.header("Authorization", "Bearer " + key);
	}

	private String send(HttpRequest request) throws MindException, InterruptedException {
		int status;
		String text;
		try {
			HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
			status = response.statusCode();
			text = read(response.body());
		} catch (HttpTimeoutException e) {
			throw new MindException(e instanceof java.net.http.HttpConnectTimeoutException ? Fault.NOBODY : Fault.SLOW, "");
		} catch (ConnectException e) {
			throw new MindException(Fault.NOBODY, "");
		} catch (IOException e) {
			throw new MindException(Fault.NOBODY, e.getClass().getSimpleName());
		}
		if (status / 100 == 2) return text;
		String detail = detail(text);
		throw new MindException(status == 401 || status == 403 ? Fault.KEY : status == 404 ? Fault.MODEL : Fault.SERVER, (status + " " + detail).strip());
	}

	private static String read(InputStream body) throws IOException, MindException {
		try (body) {
			ByteArrayOutputStream all = new ByteArrayOutputStream();
			byte[] part = new byte[8192];
			for (int n; (n = body.read(part)) >= 0; ) {
				all.write(part, 0, n);
				if (all.size() > LARGEST) throw new MindException(Fault.SERVER, "too long");
			}
			return all.toString(StandardCharsets.UTF_8);
		}
	}

	/** Whatever it says of the key stays here. */
	private String detail(String text) {
		String said = "";
		try {
			JsonElement error = JsonParser.parseString(text).getAsJsonObject().get("error");
			if (error instanceof JsonObject o && o.get("message") instanceof JsonElement message && message.isJsonPrimitive()) said = message.getAsString();
			else if (error != null && error.isJsonPrimitive()) said = error.getAsString();
		} catch (JsonParseException | IllegalStateException ignored) {
			return "";
		}
		if (!key.isEmpty()) said = said.replace(key, "…");
		said = said.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
		return said.length() > 200 ? said.substring(0, 200) : said;
	}
}
