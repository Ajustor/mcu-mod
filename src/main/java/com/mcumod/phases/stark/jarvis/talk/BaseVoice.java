package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.talk.BaseReplyPayload.Ask;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** How a base says something: by one of its speakers, once to each of those who are there. */
final class BaseVoice {

	/** What a speaker shows while it speaks, the server not knowing how long that voice takes: ticks for the breath, and for each line. */
	private static final int BREATH = 20, LINE = 50;

	private BaseVoice() {
	}

	/** Everybody close enough to a speaker to hear it, whoever they are, and the one it answers. */
	static List<ServerPlayer> near(JarvisServerBlockEntity base, BlockPos speaker, ServerPlayer asker) {
		Vec3 from = Vec3.atCenterOf(speaker);
		return asker.level().getServer().getPlayerList().getPlayers().stream().filter(player -> player == asker || player.level() == base.getLevel() && JarvisRules.hears(from, player.getEyePosition())).toList();
	}

	/** @param asker the one it answers, null for none: a question is for them */
	static void say(JarvisServerBlockEntity base, BlockPos speaker, Collection<ServerPlayer> to, List<Line.Said> all, ServerPlayer asker, Ask ask, List<String> choices) {
		if (all.isEmpty()) return;
		List<Line.Said> said = all.size() > ReplyPayload.LINES ? all.subList(0, ReplyPayload.LINES) : all;
		for (ServerPlayer player : to) {
			if (!ServerPlayNetworking.canSend(player, BaseReplyPayload.TYPE)) continue;
			boolean yours = player == asker;
			ServerPlayNetworking.send(player, new BaseReplyPayload(speaker, base.assistant(), said, yours, yours ? ask : Ask.NOTHING, yours ? choices : List.of()));
		}
		base.speak(speaker, BREATH + LINE * said.size());
	}

	/** Without being asked, to those it listens to: by the speaker that is nearest to each of them. */
	static void tell(JarvisServerBlockEntity base, List<ServerPlayer> audience, List<Line.Said> said) {
		if (said.isEmpty()) return;
		Map<BlockPos, List<ServerPlayer>> by = new LinkedHashMap<>();
		for (ServerPlayer player : audience) if (JarvisBases.hearing(player) instanceof JarvisBases.Heard heard && heard.base() == base && heard.speaker() instanceof BlockPos speaker) by.computeIfAbsent(speaker, key -> new ArrayList<>()).add(player);
		by.forEach((speaker, players) -> say(base, speaker, players, said, null, Ask.NOTHING, List.of()));
	}

	/** One after the other, with commas: a line takes few values. */
	static Component list(Collection<? extends Component> all) {
		MutableComponent list = Component.empty();
		boolean first = true;
		for (Component one : all) {
			if (!first) list.append(", ");
			list.append(one);
			first = false;
		}
		return list;
	}
}
