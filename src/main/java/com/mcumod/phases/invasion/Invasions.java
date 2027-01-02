package com.mcumod.phases.invasion;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Starts invasions, one at a time in a world, and finds the one that goes on. */
public final class Invasions {

	/** Whether an army may come where nobody called it. */
	public static final GameRule<Boolean> SPONTANEOUS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS).buildAndRegister(McuMod.id("spontaneous_invasions"));
	/** Whether what happens to a place may damage what stands there. */
	public static final GameRule<Boolean> DAMAGE = GameRuleBuilder.forBoolean(false).category(GameRuleCategory.MISC).buildAndRegister(McuMod.id("event_damage"));
	/** The act that ends with an invasion: whoever is through with it knows how to call one, and may meet others. */
	public static final String ACT = "mcu:loki";
	private static final int MINUTE = 1200;

	private static final Map<ServerLevel, Invasion> NOW = new WeakHashMap<>();

	private Invasions() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOW.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			// The entities are ready, or theirs would be taken for deserters.
			if (NOW.get(level) == null && level.hasAttached(InvasionModule.INVASION)) NOW.put(level, new Invasion(level, level.getAttached(InvasionModule.INVASION)));
			if (NOW.get(level) != null) {
				if (!ChitauriInvasion.INSTANCE.tick(level)) NOW.remove(level);
			} else if (Universes.is(level, Level.OVERWORLD) && level.getGameTime() % MINUTE == 0) unbidden(level);
		});
	}

	static Invasion now(ServerLevel level) {
		return NOW.get(level);
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	/**
	 * Opens the sky above that machine. One that is empty gets a Tesseract that is nobody's.
	 *
	 * @return false when there is one already, or when this is no place for it
	 */
	public static boolean start(ServerLevel level, BlockPos device) {
		if (refusal(level, device) != null) return false;
		BlockState state = level.getBlockState(device);
		if (state.getValue(PortalDeviceBlock.CONTENT) == PortalDeviceBlock.Content.EMPTY) state = state.setValue(PortalDeviceBlock.CONTENT, PortalDeviceBlock.Content.LENT);
		level.setBlock(device, state.setValue(PortalDeviceBlock.ACTIVE, true), 3);
		Invasion one = new Invasion(level, device.immutable());
		NOW.put(level, one);
		one.announce();
		return true;
	}

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(InvasionModule.INVASION);
	}

	/** Why there cannot be an invasion here, as a text; null when there can. */
	public static String refusal(ServerLevel level, BlockPos device) {
		if (isActive(level)) return "message.mcu.portal_already";
		if (com.mcumod.phases.ultron.Uprisings.isActive(level)) return "message.mcu.portal_uprising";
		if (com.mcumod.phases.outriders.Assaults.isActive(level)) return "message.mcu.outriders_other";
		if (level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.portal_peaceful";
		if (!Universes.is(level, Level.OVERWORLD) || !Space.hasAir(level)) return "message.mcu.portal_elsewhere";
		if (!level.getBlockState(device).is(InvasionBlocks.PORTAL_DEVICE) || level.getHeight(Heightmap.Types.MOTION_BLOCKING, device.getX(), device.getZ()) > device.getY() + 1) return "message.mcu.portal_covered";
		return null;
	}

	/** Whether that player may call one with a machine of theirs. Where the act does not exist, nothing forbids it. */
	public static boolean mayCall(ServerPlayer player) {
		return player.isCreative() || act(player).isEmpty() || hasFinished(player);
	}

	/** Through with the act that ends with an invasion. */
	public static boolean hasFinished(ServerPlayer player) {
		List<Story.Entry> act = act(player);
		return !act.isEmpty() && act.stream().allMatch(entry -> Stories.progress(player).isDone(entry.id()));
	}

	private static List<Story.Entry> act(ServerPlayer player) {
		return Stories.of(player.registryAccess()).entries().stream().filter(entry -> entry.act().equals(ACT)).toList();
	}

	// ------------------------------------------------------------------------------------------------ the one that goes on

	static boolean isAt(ServerLevel level, BlockPos device) {
		InvasionState state = level.getAttached(InvasionModule.INVASION);
		return state != null && state.device().equals(device);
	}

	static boolean canClose(ServerLevel level) {
		Invasion now = NOW.get(level);
		return now != null && now.canClose();
	}

	/** With the scepter, on the machine. */
	public static boolean close(ServerLevel level, BlockPos device, ServerPlayer by) {
		Invasion now = NOW.get(level);
		return now != null && isAt(level, device) && now.close(by);
	}

	/** Everything of it goes away, nobody wins (operators, tests). */
	public static void stop(ServerLevel level) {
		ChitauriInvasion.INSTANCE.stop(level);
	}

	/** Whether that one came through a hole that is still there. All the others who say they did are gone with theirs. */
	public static boolean isEnlisted(ServerLevel level, UUID one) {
		InvasionState saved = level.getAttached(InvasionModule.INVASION);
		Invasion now = NOW.get(level);
		return now != null ? now.has(one) : saved != null && saved.alive().contains(one);
	}

	public static void fell(ServerLevel level, UUID one) {
		Invasion now = NOW.get(level);
		if (now != null) now.fell(one);
	}

	/** A Leviathan lets a few go. */
	public static int drop(ServerLevel level, Entity from, int count) {
		Invasion now = NOW.get(level);
		return now == null ? 0 : now.drop(from, count);
	}

	/** Where somebody who falls from there comes down: on the highest thing. Null over water, lava, or where nothing is loaded. */
	public static Vec3 landing(ServerLevel level, double x, double z) {
		BlockPos column = BlockPos.containing(x, 0, z);
		if (!level.isPositionEntityTicking(column)) return null;
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
		BlockPos feet = new BlockPos(column.getX(), top, column.getZ());
		return top <= level.getMinY() || !level.getFluidState(feet.below()).isEmpty() ? null : Vec3.atBottomCenterOf(feet);
	}

	// ------------------------------------------------------------------------------------------------ those nobody called

	private static void unbidden(ServerLevel level) {
		if (!level.getGameRules().get(SPONTANEOUS) || level.getDifficulty() == Difficulty.PEACEFUL) return;
		Long last = level.getAttached(InvasionModule.LAST_INVASION);
		if (last != null && level.getGameTime() - last < InvasionRules.REST) return;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (level.getRandom().nextInt(InvasionRules.RARE) == 0 && Stories.takesPart(player) && !player.isCreative() && hasFinished(player) && unbidden(level, player)) return;
		}
	}

	/** Somewhere around that player, under the open sky, far from everybody and from where the world begins. */
	public static boolean unbidden(ServerLevel level, ServerPlayer player) {
		for (int i = 0; i < 24; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, away = InvasionRules.APART + 4 + level.getRandom().nextDouble() * 24;
			Vec3 at = landing(level, player.getX() + Math.cos(angle) * away, player.getZ() + Math.sin(angle) * away);
			if (at == null || !isFarFromAll(level, at)) continue;
			BlockPos feet = BlockPos.containing(at);
			// A machine takes the place of nothing at all.
			if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.below()).isCollisionShapeFullBlock(level, feet.below())) continue;
			level.setBlock(feet, InvasionBlocks.PORTAL_DEVICE.defaultBlockState().setValue(PortalDeviceBlock.CONTENT, PortalDeviceBlock.Content.FALLEN), 3);
			if (start(level, feet)) return true;
			level.removeBlock(feet, false);
		}
		return false;
	}

	static boolean isFarFromAll(ServerLevel level, Vec3 at) {
		BlockPos spawn = level.getRespawnData().pos();
		if (Math.hypot(spawn.getX() - at.x, spawn.getZ() - at.z) < InvasionRules.SPAWN) return false;
		return level.players().stream().noneMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) < InvasionRules.APART);
	}
}
