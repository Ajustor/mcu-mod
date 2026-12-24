package com.mcumod.core.progression;

import com.mcumod.core.McuConfig;
import com.mcumod.phases.StartingPower;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Operator shortcuts: {@code /mcu path <path>} opens a hero path with its equipment, {@code /mcu xp <path> <amount>} levels it up, {@code /mcu config}
 * changes the settings file. For everyone: {@code /mcu choose}, by whoever has not said yet what they begin as.
 */
public final class McuCommands {

	private McuCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("choose").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					if (!StartingPower.isChoosing(player) && !Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(c.getSource())) {
						c.getSource().sendFailure(Component.translatable("message.mcu.already_chosen"));
						return 0;
					}
					StartingPower.offer(player);
					return 1;
				}))
				.then(Commands.literal("config").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.literal("starting_power")
						.executes(c -> {
							c.getSource().sendSuccess(() -> Component.translatable("message.mcu.starting_power", McuConfig.startingPower()), false);
							return 1;
						})
						.then(Commands.argument("value", StringArgumentType.word())
								.suggests((c, b) -> SharedSuggestionProvider.suggest(McuConfig.startingPowers(), b))
								.executes(c -> {
									String value = StringArgumentType.getString(c, "value");
									if (!McuConfig.setStartingPower(value)) {
										c.getSource().sendFailure(Component.translatable("message.mcu.unknown_path", value));
										return 0;
									}
									McuConfig.save();
									c.getSource().sendSuccess(() -> Component.translatable("message.mcu.starting_power", value), true);
									return 1;
								}))))
				.then(Commands.literal("path").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("path", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(HeroPath.all().stream().map(HeroPath::id), b))
						.executes(c -> {
							String path = StringArgumentType.getString(c, "path");
							if (HeroPath.byId(path) == null) return unknown(c.getSource().getPlayerOrException(), path);
							StartingPower.give(c.getSource().getPlayerOrException(), path);
							return 1;
						})))
				.then(Commands.literal("xp").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("path", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(HeroPath.all().stream().map(HeroPath::id), b))
						.then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(c -> {
							String path = StringArgumentType.getString(c, "path");
							if (HeroPath.byId(path) == null) return unknown(c.getSource().getPlayerOrException(), path);
							HeroPowers.addXp(c.getSource().getPlayerOrException(), path, IntegerArgumentType.getInteger(c, "amount"));
							return 1;
						}))))));
	}

	private static int unknown(ServerPlayer player, String path) {
		player.sendSystemMessage(Component.translatable("message.mcu.unknown_path", path));
		return 0;
	}
}
