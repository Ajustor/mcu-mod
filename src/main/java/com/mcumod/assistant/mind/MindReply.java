package com.mcumod.assistant.mind;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a language model answered.
 *
 * @param words  to be said, on one line
 * @param orders what it wants done, each as somebody would say it
 */
public record MindReply(String words, List<String> orders) {

	/** More than this is no conversation. */
	public static final int LONGEST = 600;
	private static final int MOST = 3, LONGEST_ORDER = 120;
	private static final Pattern THOUGHT = Pattern.compile("(?is)<(think|thinking|reasoning)>.*?(</\\1>|$)"), ORDER = Pattern.compile("(?is)<do>(.*?)(?:</do>|$)");

	/** Out of the whole answer of the server; null if there is nothing in it. */
	static MindReply read(String json) {
		try {
			JsonElement choices = JsonParser.parseString(json).getAsJsonObject().get("choices");
			if (!(choices instanceof JsonArray all) || all.isEmpty()) return null;
			JsonObject message = all.get(0).getAsJsonObject().getAsJsonObject("message");
			JsonElement content = message == null ? null : message.get("content");
			if (content == null || content.isJsonNull()) return null;
			if (content.isJsonArray()) {
				StringBuilder parts = new StringBuilder();
				for (JsonElement part : content.getAsJsonArray()) if (part instanceof JsonObject o && o.get("text") instanceof JsonElement text && text.isJsonPrimitive()) parts.append(text.getAsString());
				return of(parts.toString());
			}
			return of(content.getAsString());
		} catch (JsonParseException | IllegalStateException | ClassCastException | UnsupportedOperationException e) {
			return null;
		}
	}

	/** Null if nothing is left once what it thought to itself is gone. */
	public static MindReply of(String text) {
		String left = THOUGHT.matcher(text).replaceAll(" ");
		int end = left.toLowerCase(java.util.Locale.ROOT).lastIndexOf("</think>"); // some only send the end of it
		if (end >= 0) left = left.substring(end + 8);
		List<String> orders = new ArrayList<>();
		Matcher matcher = ORDER.matcher(left);
		while (matcher.find()) {
			String order = clean(matcher.group(1));
			if (!order.isEmpty() && order.length() <= LONGEST_ORDER && orders.size() < MOST) orders.add(order);
		}
		String words = clean(ORDER.matcher(left).replaceAll(" "));
		if (words.length() > LONGEST) {
			int stop = Math.max(words.lastIndexOf(". ", LONGEST), Math.max(words.lastIndexOf("! ", LONGEST), words.lastIndexOf("? ", LONGEST)));
			words = stop > LONGEST / 3 ? words.substring(0, stop + 1) : words.substring(0, LONGEST) + "…";
		}
		return words.isEmpty() && orders.isEmpty() ? null : new MindReply(words, List.copyOf(orders));
	}

	/** It is said out loud and written in one line: no headings, no stars, no pictures. */
	private static String clean(String text) {
		return text.replaceAll("(?m)^\\s*(#+|[-*•]|\\d+\\.)\\s+", " ").replaceAll("[*_`§]+", "").replaceAll("</?\\w+>", " ").replaceAll("[\\p{So}\\p{Cs}\\p{Cf}]", "").replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
	}
}
