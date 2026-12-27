package com.mcumod.phases.thanos;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.thanos.entity.ThanosEntities;
import com.mcumod.phases.thanos.entity.Thanos;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase3.titan.Titan;
import com.mcumod.phases.phase3.titan.TitanPlan;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The last fight of the fifth act: whoever carries an Infinity Stone and touches the old square of Titan, crouched, brings Thanos home. */
public final class ThanosModule {

	/** What the missions call his defeat: for all who were there, whoever struck last. */
	public static final String BEATEN = "mcu:thanos", LANDED = "mcu:titan";
	private static final BlockPos MIDDLE = new BlockPos(0, TitanPlan.GROUND, 0);

	private ThanosModule() {
	}

	public static void register() {
		ThanosItems.bootstrap();
		ThanosEntities.bootstrap();
		UseBlockCallback.EVENT.register((player, world, hand, result) -> {
			BlockPos at = result.getBlockPos();
			if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator() || !Titan.isTitan(world) || at.getY() != TitanPlan.GROUND - 1
					|| Math.hypot(at.getX(), at.getZ()) > TitanPlan.DIAL) return InteractionResult.PASS;
			// Whoever builds or fights there with something else in hand goes on doing so.
			if (!player.getMainHandItem().isEmpty() && UniqueStones.in(player.getMainHandItem()).isEmpty()) return InteractionResult.PASS;
			if (player instanceof ServerPlayer one) touch(one);
			return InteractionResult.SUCCESS;
		});
		// Standing there is enough, however one came.
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % 20 != 0 || !Titan.isTitan(level)) return;
			for (ServerPlayer player : List.copyOf(level.players())) if (player.onGround() && Stories.needs(player, Goal.deed(Goal.Kind.USE, LANDED))) Stories.used(player, LANDED);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("thanos").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("start").executes(c -> command(c.getSource(), true)))
						.then(Commands.literal("stop").executes(c -> command(c.getSource(), false))))));
	}

	/** With or without a stone, but on Titan. */
	private static int command(CommandSourceStack source, boolean start) {
		ServerLevel level = source.getLevel();
		List<? extends Thanos> there = level.getEntities(ThanosEntities.THANOS, Entity::isAlive);
		String no = !Titan.isTitan(level) ? "message.mcu.thanos_elsewhere" : start && level.getDifficulty() == Difficulty.PEACEFUL ? "message.mcu.thanos_peaceful"
				: start == !there.isEmpty() ? start ? "message.mcu.thanos_already" : "message.mcu.thanos_none" : null;
		if (no != null) {
			source.sendFailure(Component.translatable(no));
			return 0;
		}
		if (start) call(level);
		else there.forEach(Entity::discard);
		source.sendSuccess(() -> Component.translatable(start ? "message.mcu.thanos_started" : "message.mcu.thanos_stopped"), true);
		return 1;
	}

	private static void call(ServerLevel level) {
		Thanos.arrive(level, MIDDLE, new Vec3(0.5, TitanPlan.GROUND, -TitanPlan.DIAL + 8.5));
		Alerts.around(level, Vec3.atBottomCenterOf(MIDDLE), 90, new Alert(Component.translatable("alert.mcu.thanos"), Component.translatable("alert.mcu.thanos.text"), Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 110));
	}

	/** Why he does not come, as a text; null when he does. */
	public static String refusal(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!Stories.takesPart(player)) return "message.mcu.thanos_silent";
		if (level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.thanos_peaceful";
		if (!level.getEntities(ThanosEntities.THANOS, Entity::isAlive).isEmpty()) return "message.mcu.thanos_already";
		return UniqueStones.onThem(player).isEmpty() ? "message.mcu.thanos_silent" : null;
	}

	/** @return whether he comes */
	public static boolean touch(ServerPlayer player) {
		String no = refusal(player);
		if (no != null) {
			player.sendOverlayMessage(Component.translatable(no));
			return false;
		}
		call(player.level());
		return true;
	}
}
