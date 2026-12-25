package com.mcumod.client.light;

import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.fx.ChannelFx;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase1.entity.MicroMissile;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Light carried by entities (held beams, flames, portals, relics): raises the block light the renderer reads, on the
 * client only — mobs still spawn as if it were dark. Terrain is rebuilt only when a source moves to another block or
 * changes strength, and at most {@link #MAX_SOURCES} sources are kept, so it stays cheap.
 */
public final class DynamicLights {

	private static final int MAX_SOURCES = 16;
	private static final int PERIOD = 2;
	private static final List<ToIntFunction<Entity>> PROVIDERS = new ArrayList<>();
	/** Read by the chunk building threads: replaced as a whole, never mutated. */
	private static volatile Source[] sources = new Source[0];

	private record Source(int x, int y, int z, int level) {
	}

	private record Flash(Vec3 at, int level, long until) {
	}

	private static final int MAX_FLASHES = 6;
	private static final List<Flash> FLASHES = new ArrayList<>();
	/** Missiles in flight, to light up the place where they go off. */
	private static Map<Integer, Vec3> missiles = new HashMap<>();

	/** Lights the surroundings for a few ticks: shots, impacts, explosions. */
	public static void flash(Vec3 at, int level, int ticks) {
		ClientLevel world = Minecraft.getInstance().level;
		if (world == null) return;
		if (FLASHES.size() >= MAX_FLASHES) FLASHES.removeFirst();
		FLASHES.add(new Flash(at, level, world.getGameTime() + ticks));
	}

	private DynamicLights() {
	}

	/** @param luminance light level 0..15 this entity emits right now */
	public static void provider(ToIntFunction<Entity> luminance) {
		PROVIDERS.add(luminance);
	}

	public static void register() {
		provider(e -> e instanceof MicroMissile ? 8 : e instanceof HeavyMissile ? 11 : 0);
		provider(ThrusterFx::light);
		provider(e -> {
			if (!(e instanceof Player p)) return 0;
			for (InfinityStone stone : InfinityStone.values()) if (stone.inHand(p)) return 13;
			return 0;
		});
		provider(e -> {
			if (!(e instanceof Player p)) return 0;
			ChannelState state = p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
			if (!state.isActive()) return 0;
			return ChannelFx.ticksSinceCharged(state, p.level().getGameTime()) > 0 ? 14 : 8;
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			if (level.getGameTime() % PERIOD == 0) refresh(level);
		});
	}

	private static void refresh(ClientLevel level) {
		List<Source> found = new ArrayList<>();
		Map<Integer, Vec3> flying = new HashMap<>();
		for (Entity e : level.entitiesForRendering()) if (e instanceof MicroMissile || e instanceof HeavyMissile) flying.put(e.getId(), e.position());
		missiles.forEach((id, at) -> {
			if (!flying.containsKey(id)) flash(at, 14, 6);
		});
		missiles = flying;
		long now = level.getGameTime();
		FLASHES.removeIf(f -> now >= f.until || f.until - now > 100);
		for (Flash f : FLASHES) {
			BlockPos pos = BlockPos.containing(f.at);
			found.add(new Source(pos.getX(), pos.getY(), pos.getZ(), f.level));
		}
		for (Entity entity : level.entitiesForRendering()) {
			int light = 0;
			for (ToIntFunction<Entity> provider : PROVIDERS) light = Math.max(light, provider.applyAsInt(entity));
			if (light <= 0) continue;
			BlockPos pos = BlockPos.containing(entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ());
			found.add(new Source(pos.getX(), pos.getY(), pos.getZ(), Math.min(15, light)));
			if (found.size() >= MAX_SOURCES) break;
		}
		Source[] before = sources;
		Source[] after = found.toArray(Source[]::new);
		if (java.util.Arrays.equals(before, after)) return;
		sources = after;
		for (Source s : before) if (!found.contains(s)) rebuildAround(level, s);
		for (Source s : after) if (!java.util.Arrays.asList(before).contains(s)) rebuildAround(level, s);
	}

	private static void rebuildAround(ClientLevel level, Source s) {
		int r = s.level() / 2 + 1; // beyond that the gain is hardly visible
		level.setSectionRangeDirty(SectionPos.blockToSectionCoord(s.x() - r), SectionPos.blockToSectionCoord(s.y() - r),
				SectionPos.blockToSectionCoord(s.z() - r), SectionPos.blockToSectionCoord(s.x() + r),
				SectionPos.blockToSectionCoord(s.y() + r), SectionPos.blockToSectionCoord(s.z() + r));
	}

	/** Called for every light lookup of the renderer. */
	public static int apply(int coords, BlockPos pos) {
		Source[] now = sources;
		if (now.length == 0) return coords;
		int best = 0;
		for (Source s : now) {
			int dx = s.x() - pos.getX(), dy = s.y() - pos.getY(), dz = s.z() - pos.getZ();
			int squared = dx * dx + dy * dy + dz * dz;
			if (squared >= s.level() * s.level()) continue;
			best = Math.max(best, s.level() - (int) Math.sqrt(squared));
		}
		return best <= LightCoordsUtil.block(coords) ? coords : LightCoordsUtil.withBlock(coords, best);
	}
}
