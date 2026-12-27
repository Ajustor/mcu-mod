package com.mcumod.phases.story;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** For operators: {@code /mcu story restart}, and {@code /mcu story skip [mission]}, without its rewards. */
final class StoryCommands {

	private StoryCommands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("story").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("restart").executes(c -> {
							Stories.restart(c.getSource().getPlayerOrException());
							c.getSource().sendSuccess(() -> Component.translatable("message.mcu.story_restarted"), true);
							return 1;
						}))
						.then(Commands.literal("skip").executes(c -> skipped(c.getSource(), Stories.skip(c.getSource().getPlayerOrException(), null)))
								.then(Commands.argument("mission", StringArgumentType.greedyString())
										.suggests((c, b) -> SharedSuggestionProvider.suggest(Stories.missions(c.getSource().getServer()), b))
										.executes(c -> skipped(c.getSource(), Stories.skip(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "mission")))))))));
	}

	private static int skipped(CommandSourceStack source, int count) {
		source.sendSuccess(() -> Component.translatable("message.mcu.story_skipped", count), true);
		return count;
	}
}
