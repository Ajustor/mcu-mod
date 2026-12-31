package com.mcumod.phases.side;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** For operators: {@code /mcu side <free|shield|hydra>}, whatever the day, and {@code /mcu side trust <n>}. */
final class SideCommands {

	private SideCommands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
			LiteralArgumentBuilder<CommandSourceStack> side = Commands.literal("side").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
			for (Side one : Side.values()) side.then(Commands.literal(one.id()).executes(c -> {
				Sides.place(c.getSource().getPlayerOrException(), one);
				c.getSource().sendSuccess(() -> Component.translatable("message.mcu.side.now." + one.id()), true);
				return 1;
			}));
			side.then(Commands.literal("trust").then(Commands.argument("trust", IntegerArgumentType.integer(0)).executes(c -> {
				ServerPlayer player = c.getSource().getPlayerOrException();
				if (Sides.side(player) == Side.FREE) {
					c.getSource().sendFailure(Component.translatable("message.mcu.side.none"));
					return 0;
				}
				int trust = IntegerArgumentType.getInteger(c, "trust");
				Sides.trust(player, trust - Sides.of(player).trust());
				c.getSource().sendSuccess(() -> Component.translatable("message.mcu.side.trust", trust), true);
				return 1;
			})));
			dispatcher.register(Commands.literal("mcu").then(side));
		});
	}
}
