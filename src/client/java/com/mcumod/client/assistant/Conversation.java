package com.mcumod.client.assistant;

import java.util.concurrent.CompletableFuture;

/**
 * What to answer when a sentence is no order. Nothing by default: the assistant says it did not follow. Something that can hold a
 * conversation goes here one day, see {@link AssistantClient#conversation}.
 */
@FunctionalInterface
public interface Conversation {

	/** Asked on the thread of the game: to be answered later, from any thread. Null for "I do not know". */
	CompletableFuture<String> answer(String sentence, Assistant assistant, boolean french);
}
