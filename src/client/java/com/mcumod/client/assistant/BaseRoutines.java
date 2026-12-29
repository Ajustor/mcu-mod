package com.mcumod.client.assistant;

import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.Act;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.View;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.Wish;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;

/** What this game knows of the routines of a base, for its screen: what its server said when it was asked. */
public final class BaseRoutines {

	private static final List<Consumer<View>> LISTENERS = new ArrayList<>();
	private static View last;

	private BaseRoutines() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(View.TYPE, (view, context) -> {
			last = view;
			LISTENERS.forEach(listener -> listener.accept(view));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(() -> last = null));
	}

	/** Called for each answer. */
	public static void listen(Consumer<View> listener) {
		LISTENERS.add(listener);
	}

	/** What a server said last, however long ago; null for nothing. */
	public static View last() {
		return last;
	}

	public static void look(BlockPos server) {
		ask(server, Act.LOOK, "", null);
	}

	/** @param which name of the one it replaces, empty for a new one */
	public static void save(BlockPos server, String which, Routine routine) {
		ask(server, Act.SAVE, which, routine);
	}

	public static void remove(BlockPos server, String which) {
		ask(server, Act.REMOVE, which, null);
	}

	public static void run(BlockPos server, String which) {
		ask(server, Act.RUN, which, null);
	}

	private static void ask(BlockPos server, Act act, String which, Routine routine) {
		if (ClientPlayNetworking.canSend(Wish.TYPE)) ClientPlayNetworking.send(new Wish(server, act, which, routine));
	}
}
