package com.mcumod.phases.rival;

import com.mcumod.core.McuConfig;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The rivals of the heroes, and what goes with them. */
public final class RivalModule {

	private RivalModule() {
	}

	public static void register() {
		RivalEntities.register();
		Trophies.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Rivals.tick(server);
			server.getPlayerList().getPlayers().forEach(Trophies::wears);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Rivals.clear();
			Trials.clear();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(Trials::fell);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (taken > 0 && victim instanceof ServerPlayer player) Trials.hurt(player);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("rivals").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(c -> tell(c.getSource(), false))
						.then(Commands.literal("on").executes(c -> set(c.getSource(), true)))
						.then(Commands.literal("off").executes(c -> set(c.getSource(), false)))
						.then(Commands.literal("forget").executes(c -> {
							Rivals.forget(c.getSource().getPlayerOrException());
							c.getSource().sendSuccess(() -> Component.translatable("message.mcu.rivals.forgotten"), true);
							return 1;
						}))
						.then(Commands.literal("call").then(Commands.argument("rival", StringArgumentType.word())
								.suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(RivalKind.values()).map(RivalKind::id), b))
								.executes(c -> {
									RivalKind kind = RivalKind.byId(StringArgumentType.getString(c, "rival"));
									if (kind != null && Rivals.come(c.getSource().getPlayerOrException(), kind) != null) return 1;
									c.getSource().sendFailure(Component.translatable("message.mcu.rivals.nobody"));
									return 0;
								}))))));
	}

	private static int set(CommandSourceStack source, boolean on) {
		McuConfig.setRivals(on);
		McuConfig.save();
		return tell(source, true);
	}

	private static int tell(CommandSourceStack source, boolean all) {
		source.sendSuccess(() -> Component.translatable("message.mcu.rivals." + (McuConfig.rivals() ? "on" : "off")), all);
		return McuConfig.rivals() ? 1 : 0;
	}
}
