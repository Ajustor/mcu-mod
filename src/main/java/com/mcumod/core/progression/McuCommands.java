package com.mcumod.core.progression;

import com.mcumod.core.McuConfig;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.StartingPower;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Operator shortcuts: {@code /mcu path <path>} opens a hero path with its equipment, {@code /mcu xp <path> <amount>} levels it up, {@code /mcu renounce <path> [player]}
 * takes it away as they could themselves, {@code /mcu config} changes the settings file. For everyone: {@code /mcu choose}, by whoever has not said yet what they begin as.
 */
public final class McuCommands {

	private McuCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("choose").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					boolean operator = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(c.getSource());
					if (!StartingPower.isChoosing(player) && !operator) {
						c.getSource().sendFailure(Component.translatable("message.mcu.already_chosen"));
						return 0;
					}
					// Who may give any power may choose any; but a newcomer is one, also where cheats make an operator of them.
					StartingPower.offer(player, operator && (!StartingPower.isChoosing(player) || StartingPower.isFree(player)));
					return 1;
				}))
				.then(Commands.literal("config").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.literal(McuConfig.ALL_STARTING_POWERS)
						.executes(c -> allStartingPowers(c.getSource(), false))
						.then(Commands.argument("value", BoolArgumentType.bool()).executes(c -> {
							McuConfig.setAllStartingPowers(BoolArgumentType.getBool(c, "value"));
							McuConfig.save();
							return allStartingPowers(c.getSource(), true);
						}))).then(Commands.literal("starting_power")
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
							if (HeroPath.byId(path) == null || HeroPath.isBody(path)) return unknown(c.getSource().getPlayerOrException(), path);
							ServerPlayer player = c.getSource().getPlayerOrException();
							PathConflicts.between(HeroPowers.profile(player).paths(), path).forEach(other -> Renunciation.forget(player, other));
							StartingPower.give(player, path);
							return 1;
						})))
				.then(Commands.literal("renounce").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("path", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(HeroPath.all().stream().map(HeroPath::id), b))
						.executes(c -> renounce(c, c.getSource().getPlayerOrException()))
						.then(Commands.argument("player", EntityArgument.player()).executes(c -> renounce(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("xp").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("path", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(HeroPath.all().stream().map(HeroPath::id), b))
						.then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(c -> {
							String path = StringArgumentType.getString(c, "path");
							if (HeroPath.byId(path) == null) return unknown(c.getSource().getPlayerOrException(), path);
							HeroPowers.addXp(c.getSource().getPlayerOrException(), path, IntegerArgumentType.getInteger(c, "amount"));
							return 1;
						}))))));
	}

	private static int allStartingPowers(CommandSourceStack source, boolean tellOthers) {
		source.sendSuccess(() -> Component.translatable("message.mcu.all_starting_powers." + McuConfig.allStartingPowers()), tellOthers);
		return 1;
	}

	/** As they could do themselves, and refused for the same reasons. */
	private static int renounce(CommandContext<CommandSourceStack> c, ServerPlayer player) {
		String path = StringArgumentType.getString(c, "path");
		Component why = HeroPath.byId(path) == null || HeroPath.isBody(path) ? Component.translatable("message.mcu.unknown_path", path) : Renunciation.command(player, path);
		if (why == null) return 1;
		c.getSource().sendFailure(why);
		return 0;
	}

	private static int unknown(ServerPlayer player, String path) {
		player.sendSystemMessage(Component.translatable("message.mcu.unknown_path", path));
		return 0;
	}
}
