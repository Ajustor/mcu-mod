package com.mcumod.core.progression;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Operator shortcuts: {@code /mcu path <path>} opens a hero path, {@code /mcu xp <path> <amount>} levels it up. */
public final class McuCommands {

	private McuCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("path").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("path", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(HeroPath.all().stream().map(HeroPath::id), b))
						.executes(c -> {
							String path = StringArgumentType.getString(c, "path");
							if (HeroPath.byId(path) == null) return unknown(c.getSource().getPlayerOrException(), path);
							HeroPowers.grantPath(c.getSource().getPlayerOrException(), path);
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
