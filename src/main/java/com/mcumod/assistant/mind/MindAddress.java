package com.mcumod.assistant.mind;

import java.net.URI;
import java.util.Locale;

/** Where a language model is, as its owner typed it. No Minecraft here. */
public final class MindAddress {

	private static final String TALK = "/chat/completions";

	private MindAddress() {
	}

	/** {@code http://localhost:11434/v1}, whatever was left out or added; null if that is no address. */
	public static String base(String typed) {
		String text = typed == null ? "" : typed.strip();
		if (text.isEmpty()) return null;
		if (!text.matches("(?i)[a-z][a-z0-9+.-]*://.*")) text = (isHome(host("http://" + text)) ? "http://" : "https://") + text;
		text = text.replaceAll("[/\\s]+$", "");
		if (text.toLowerCase(Locale.ROOT).endsWith(TALK)) text = text.substring(0, text.length() - TALK.length());
		URI uri;
		try {
			uri = URI.create(text);
		} catch (IllegalArgumentException e) {
			return null;
		}
		String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
		if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) return null;
		return uri.getPath() == null || uri.getPath().isEmpty() ? text + "/v1" : text;
	}

	private static String host(String address) {
		try {
			return URI.create(address).getHost();
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** On this computer, or on the network it is on. */
	static boolean isHome(String host) {
		if (host == null) return false;
		String name = host.toLowerCase(Locale.ROOT);
		return name.equals("localhost") || name.endsWith(".localhost") || name.endsWith(".local") || name.equals("[::1]") || name.matches("127(\\.\\d{1,3}){3}|10(\\.\\d{1,3}){3}|192\\.168(\\.\\d{1,3}){2}|172\\.(1[6-9]|2\\d|3[01])(\\.\\d{1,3}){2}");
	}

	/** Nobody on the way can read what is sent there. @param base as {@link #base} gives it */
	public static boolean isPrivate(String base) {
		return base.toLowerCase(Locale.ROOT).startsWith("https://") || isHome(host(base));
	}

	/** It never leaves the house. */
	public static boolean isLocal(String base) {
		return isHome(host(base));
	}
}
