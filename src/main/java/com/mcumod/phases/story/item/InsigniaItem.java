package com.mcumod.phases.story.item;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.side.Vows;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.story.world.TransmitterBlock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Taken from an officer of HYDRA. Held in a hand, it lowers the weapons of those who guard the base of Strucker, for as long as one strikes nobody there. It
 * knows the way to it; and those who joined give it back by sneaking.
 */
public class InsigniaItem extends Item {

	/** How often an officer leaves one, beyond the first. */
	private static final float CHANCE = 0.25f;
	/** Further than that from the base, the visit is over. */
	private static final double AWAY = 72;
	private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

	/** Who struck somebody there, and in which base: nobody trusts their insignia before the next visit. */
	private static final Map<UUID, BlockPos> STRUCK = new HashMap<>();

	public InsigniaItem(Properties properties) {
		super(properties);
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim.getType() != StoryEntities.HYDRA_OFFICER || !(victim.level() instanceof ServerLevel level) || !level.getGameRules().get(GameRules.MOB_DROPS)) return;
			ServerPlayer by = source.getEntity() instanceof ServerPlayer player ? player : victim.getKillCredit() instanceof ServerPlayer player ? player : null;
			if (by == null || Sides.side(by) == Side.HYDRA) return;
			boolean first = by.getStats().getValue(Stats.ITEM_PICKED_UP.get(StoryItems.HYDRA_INSIGNIA)) == 0;
			if (first || victim.getRandom().nextFloat() < CHANCE) victim.spawnAtLocation(level, StoryItems.HYDRA_INSIGNIA);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!(taken > 0) || !(source.getEntity() instanceof ServerPlayer player) || !(victim instanceof Trooper one) || !receives(one)) return;
			if (STRUCK.put(player.getUUID(), one.base()) == null && holds(player)) player.sendOverlayMessage(Component.translatable("message.mcu.insignia.broken"));
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0 || STRUCK.isEmpty()) return;
			STRUCK.entrySet().removeIf(one -> server.getPlayerList().getPlayer(one.getKey()) instanceof ServerPlayer player
					&& (!Universes.is(player.level(), Level.OVERWORLD) || !player.blockPosition().closerThan(one.getValue(), AWAY)));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STRUCK.clear());
	}

	private static boolean holds(Player player) {
		return player.isHolding(StoryItems.HYDRA_INSIGNIA) && Sides.side(player) != Side.HYDRA;
	}

	/** One of those who guard the base of Strucker. */
	private static boolean receives(Trooper one) {
		BlockPos base = one.base();
		if (one.side() != Side.HYDRA || base == null || !(one.level() instanceof ServerLevel level) || !level.isLoaded(base)) return false;
		var radio = level.getBlockState(base);
		return radio.is(StoryBlocks.TRANSMITTER) && radio.getValue(TransmitterBlock.POST) == Post.HYDRA_BASE;
	}

	/** Whether they come with it in a hand, and nothing on their conscience since they are here. */
	public static boolean isGuest(Player player) {
		return holds(player) && !STRUCK.containsKey(player.getUUID());
	}

	/** Whether that soldier lets them be for it. One who follows somebody else's will has no say. */
	public static boolean spares(Trooper one, LivingEntity target) {
		return target instanceof Player player && isGuest(player) && receives(one) && MindControl.masterOf(one) == null;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer one)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(one)) return InteractionResult.FAIL;
		if (player.isShiftKeyDown() && Sides.side(player) == Side.HYDRA) {
			Vows.leave(one);
			return InteractionResult.SUCCESS_SERVER;
		}
		StoryProgress.Place at = Stories.locate(one, McuMod.id("hydra_base").toString());
		boolean here = at != null && level.dimension().identifier().toString().equals(at.world());
		one.sendOverlayMessage(here ? way(one, at) : Component.translatable(at == null && Universes.is(level, Level.OVERWORLD) ? "message.mcu.insignia.nowhere" : "message.mcu.insignia.elsewhere"));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 0.8f, here ? 1.2f : 0.7f);
		player.getCooldowns().addCooldown(player.getItemInHand(hand), 40);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** The arrow is seen from where they look. */
	private static Component way(ServerPlayer player, StoryProgress.Place at) {
		double x = at.x() + 0.5 - player.getX(), z = at.z() + 0.5 - player.getZ(), turn = Math.toDegrees(Math.atan2(-x, z)) - player.getYRot();
		return Component.translatable("message.mcu.insignia.way", ARROWS[Math.floorMod(Math.round(turn / 45), 8)], Math.round(Math.hypot(x, z)), at.x(), at.z());
	}
}
