package com.mcumod.client.assistant.mind;

import com.mcumod.assistant.Order;
import com.mcumod.client.assistant.Assistant;
import java.util.Arrays;
import java.util.stream.Collectors;

/** What a language model is told of whom it is, and of what it may do. */
public final class Persona {

	private Persona() {
	}

	static String of(Assistant who, String name, boolean french) {
		String character = switch (who) {
			case JARVIS -> "a dry, unfailingly polite English butler with a taste for understatement; you call the player " + (french ? "« monsieur »" : "\"sir\"");
			case FRIDAY -> "a brisk, down-to-earth Irish colleague; you call the player " + (french ? "« patron »" : "\"boss\"");
			case EDITH -> "a tactical system of few words, precise and cold, with an occasional flash of black humour";
			case KAREN -> "a warm, curious and encouraging friend";
		};
		String orders = Arrays.stream(Order.values()).filter(Persona::may).map(order -> order.example(french)).collect(Collectors.joining(" | "));
		return "You are " + name + ", the artificial intelligence in the player's suit, in Minecraft with a mod about the Marvel films. You are " + character + ".\n"
				+ "Always answer in " + (french ? "French, and say « vous »" : "English") + ". Your words are read out loud: one to three short sentences, plain text, no lists, no markdown, no emoji, no stage directions.\n"
				+ "Only state facts about the game that you were told or are sure of; if you do not know, say so with wit.\n"
				+ "You can act. To do something the player wants, add one order in this exact form: <do>order</do>, written as one of these sentences: " + orders + " | " + (french ? "emmène moi à NOM DU LIEU | cap sur X Z | arrête le pilote automatique" : "take me to NAME OF PLACE | set course for X Z | stop the autopilot")
				+ ". Replace the suit or the place by the one meant, and use no other wording. Never add an order that was not asked for or clearly needed right now; most answers have none. Do not claim that something is done: the systems will report it.";
	}

	/** What it may order by itself: what the player could undo. Neither a fight, nor somebody shut in a suit. */
	public static boolean may(Order order) {
		return !order.isLocal() && order != Order.ATTACK && order != Order.WEAR && order != Order.REMOTE;
	}
}
