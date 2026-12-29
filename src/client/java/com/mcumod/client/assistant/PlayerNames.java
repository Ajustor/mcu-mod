package com.mcumod.client.assistant;

import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.Nicknames;
import com.mcumod.client.render.DisguisedFaces;
import com.mojang.authlib.GameProfile;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Those who play here and may be named to an assistant, by their name or by what this player calls them. Whoever is disguised is who they look like, as
 * in the player list, down to the nickname: under their own name, they are away.
 */
public final class PlayerNames {

	/** Out loud: with more words to choose from, the microphone mistakes one for another. */
	public static final int MOST = 40;
	private static final int EVERY = 10;

	/** Somebody of the player list. */
	public record Online(UUID id, String name) {
	}

	/** Everybody else in the player list. Replaced where nobody else plays. */
	public static Supplier<List<Online>> others = PlayerNames::listed;
	private static int ticks;

	private PlayerNames() {
	}

	private static List<Online> listed() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? List.of() : seen(profiles(mc.player.connection.getListedOnlinePlayers()), DisguisedFaces::looks, mc.player.getUUID());
	}

	private static List<Online> profiles(Collection<PlayerInfo> infos) {
		return infos.stream().map(PlayerInfo::getProfile).map(one -> new Online(one.id(), one.name())).toList();
	}

	/** @param looks whom they are disguised as, or null; self: left out, and whoever takes their looks too */
	static List<Online> seen(List<Online> there, Function<UUID, GameProfile> looks, UUID self) {
		return there.stream().filter(one -> !one.id.equals(self)).map(one -> looks.apply(one.id) instanceof GameProfile worn ? new Online(worn.id(), worn.name()) : one)
				.filter(one -> !one.id.equals(self)).distinct().toList();
	}

	/** Those who can be named out loud: never oneself. */
	public static List<Someone> spoken() {
		return spoken(others.get(), ClientSettings.get().nicknames());
	}

	/** Those who were given a nickname are the ones who are talked about; then in an order which nobody who comes or goes changes much. */
	static List<Someone> spoken(List<Online> others, Nicknames nicknames) {
		return others.stream().map(one -> new Someone(one.name, nicknames.of(one.id)))
				.sorted(Comparator.comparing((Someone one) -> one.nickname().isEmpty()).thenComparing(Someone::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Someone::name)).limit(MOST).toList();
	}

	/**
	 * Whom somebody else hears about when that is said, by their real name; null for nobody. It would mean two players.
	 *
	 * @param whose who is to be called that
	 */
	public static String meant(String nickname, UUID whose, boolean french, List<Online> others, Nicknames nicknames) {
		for (Online one : others) if (!one.id.equals(whose) && Someone.isSame(nickname, one.name, french)) return one.name;
		for (Nicknames.Nicknamed one : nicknames.all()) if (!one.id().equals(whose) && Someone.isSame(nickname, one.nickname(), french)) return one.name();
		return null;
	}

	/** Those who can be named in writing: everybody, listed or not, and oneself. */
	static List<Someone> written() {
		var player = Minecraft.getInstance().player;
		Online self = new Online(player.getUUID(), player.getGameProfile().name());
		return Stream.of(List.of(self), seen(profiles(player.connection.getOnlinePlayers()), DisguisedFaces::looks, self.id), others.get()).flatMap(List::stream).distinct().map(one -> new Someone(one.name, ClientSettings.get().nicknames().of(one.id))).toList();
	}

	static void tick() {
		if (++ticks % EVERY != 0 || Minecraft.getInstance().player == null) return;
		ClientSettings settings = ClientSettings.get();
		boolean news = false;
		for (Online one : others.get()) news |= settings.nicknames().met(one.id, one.name, today());
		if (news) settings.save();
		Listener.expect(spoken(), EVERY);
	}

	public static long today() {
		return LocalDate.now().toEpochDay();
	}
}
