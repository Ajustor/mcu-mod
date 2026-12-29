package com.mcumod.client.assistant;

import com.mcumod.phases.stark.jarvis.Hearing;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisPayloads;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** What this game knows of the servers of a base: only what they said when they were asked. */
public final class JarvisBase {

	private static final List<Consumer<View>> LISTENERS = new ArrayList<>();
	private static View last;

	private JarvisBase() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(View.TYPE, (view, context) -> {
			last = view;
			LISTENERS.forEach(listener -> listener.accept(view));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(() -> last = null));
	}

	/** Called for each answer of a server; {@link View#open} when the player has just clicked on it. */
	public static void listen(Consumer<View> listener) {
		LISTENERS.add(listener);
	}

	/** What a server said last, however long ago; null for nothing. */
	public static View last() {
		return last;
	}

	/** What the base that listens to this player lets them know; null while none does. */
	public static Hearing hearing() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? null : mc.player.getAttached(JarvisBases.HEARING);
	}

	/** Asks a server for everything it knows. It takes no more than one such question in five ticks. */
	public static void look(BlockPos server) {
		ask(server, Act.LOOK, server, 0, "");
	}

	/** Asks that of a server within reach, which may refuse. @param device the one it is about, or the server */
	public static void ask(BlockPos server, Act act, BlockPos device, int value, String text) {
		if (ClientPlayNetworking.canSend(JarvisPayloads.Wish.TYPE)) ClientPlayNetworking.send(new JarvisPayloads.Wish(server, act, device, value, text));
	}
}
