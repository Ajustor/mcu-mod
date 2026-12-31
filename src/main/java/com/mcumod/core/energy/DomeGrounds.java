package com.mcumod.core.energy;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The ground of the domes that hide a place whole, kept with the level. It is too much to be sent again each time a dome is struck, as
 * {@link EnergyDomes} are: whoever comes near enough to see one is told once. Whoever has a mod that draws
 * the land far beyond what the server sends is told of the others too, one after the other, the nearest first.
 */
public final class DomeGrounds {

	private record Entry(BlockPos source, DomeGround ground) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("source").forGetter(Entry::source),
				DomeGround.CODEC.fieldOf("ground").forGetter(Entry::ground)).apply(i, Entry::new));
	}

	private static final AttachmentType<List<Entry>> GROUNDS = AttachmentRegistry.create(McuMod.id("dome_grounds"), b -> b.persistent(Entry.CODEC.listOf()));
	/** Seen from further than the land is. */
	private static final int MARGIN = 64;
	/** How far such a mod sees, and how often it may be told of one more place. */
	private static final double FAR = 8192;
	private static final int ONE_MORE = 20;

	private record Told(ServerLevel level, Map<BlockPos, Long> stamps) {

		private DomeGroundPayload now(Entry entry) {
			stamps.put(entry.source, entry.ground.stamp());
			return new DomeGroundPayload(entry.source, entry.ground);
		}
	}

	private static final Map<ServerPlayer, Told> TOLD = new WeakHashMap<>();

	private DomeGrounds() {
	}

	static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % 5 == 0) tell(level);
		});
	}

	private static List<Entry> all(Level level) {
		List<Entry> grounds = level.getAttached(GROUNDS);
		return grounds == null ? List.of() : grounds;
	}

	public static DomeGround of(Level level, BlockPos source) {
		for (Entry entry : all(level)) if (entry.source.equals(source)) return entry.ground;
		return null;
	}

	/** Instead of the one it had. */
	public static void lay(ServerLevel level, BlockPos source, DomeGround ground) {
		List<Entry> grounds = new ArrayList<>(all(level));
		grounds.removeIf(entry -> entry.source.equals(source));
		grounds.add(new Entry(source.immutable(), ground));
		level.setAttached(GROUNDS, List.copyOf(grounds));
	}

	public static void forget(ServerLevel level, BlockPos source) {
		List<Entry> grounds = new ArrayList<>(all(level));
		if (grounds.removeIf(entry -> entry.source.equals(source))) level.setAttached(GROUNDS, List.copyOf(grounds));
	}

	private static void tell(ServerLevel level) {
		List<Entry> grounds = all(level);
		if (grounds.isEmpty()) return;
		int view = level.getServer().getPlayerList().getViewDistance() * 16 + MARGIN;
		for (ServerPlayer player : level.players()) {
			Told told = TOLD.get(player);
			if (told == null || told.level != level) TOLD.put(player, told = new Told(level, new HashMap<>()));
			Entry next = null;
			double nearest = level.getGameTime() % ONE_MORE == 0 && ServerPlayNetworking.canSend(player, DomeGroundPayload.Far.TYPE) ? FAR : 0;
			for (Entry entry : grounds) {
				Long known = told.stamps.get(entry.source);
				if (known != null && known == entry.ground.stamp()) continue;
				double away = player.position().subtract(entry.ground.centre()).horizontalDistance();
				if (away <= view + entry.ground.radius()) ServerPlayNetworking.send(player, told.now(entry));
				else if (away < nearest) {
					nearest = away;
					next = entry;
				}
			}
			if (next != null) ServerPlayNetworking.send(player, new DomeGroundPayload.Far(told.now(next)));
		}
	}
}
