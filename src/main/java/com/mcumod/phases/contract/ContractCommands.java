package com.mcumod.phases.contract;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** For operators: {@code /mcu contract offers}, {@code start <id> [distance]} whatever is offered, {@code finish} with its pay for the side of whoever says it, {@code stop} for all who are on it. */
final class ContractCommands {

	private ContractCommands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("contract").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("offers").executes(c -> offers(c.getSource())))
						.then(Commands.literal("start").then(Commands.argument("id", IdentifierArgument.id())
								.suggests((c, b) -> SharedSuggestionProvider.suggest(Contracts.names(c.getSource().registryAccess()), b))
								.executes(c -> start(c, ContractRules.NEAR, ContractRules.FAR))
								.then(Commands.argument("distance", IntegerArgumentType.integer(1, 5000)).executes(c -> {
									int distance = IntegerArgumentType.getInteger(c, "distance");
									return start(c, distance, distance);
								}))))
						.then(Commands.literal("finish").executes(c -> over(c.getSource(), true)))
						.then(Commands.literal("stop").executes(c -> over(c.getSource(), false))))));
	}

	private static int offers(CommandSourceStack source) throws CommandSyntaxException {
		List<ContractView.Offer> offers = Contracts.offers(source.getPlayerOrException());
		if (offers.isEmpty()) return refuse(source, "message.mcu.contract.no_offers");
		for (ContractView.Offer offer : offers) {
			source.sendSuccess(() -> Component.translatable("message.mcu.contract.offer" + (offer.open() ? "" : ".locked"), Component.translatable(Contract.key(offer.contract())), offer.contract(),
					ContractRules.trust(offer.rank())), false);
		}
		return offers.size();
	}

	private static int start(CommandContext<CommandSourceStack> c, double near, double far) throws CommandSyntaxException {
		String id = IdentifierArgument.getId(c, "id").toString(), no = Contracts.start(c.getSource().getPlayerOrException(), id, near, far);
		if (no != null) return refuse(c.getSource(), no);
		c.getSource().sendSuccess(() -> Component.translatable("message.mcu.contract.started", Component.translatable(Contract.key(id))), true);
		return 1;
	}

	private static int over(CommandSourceStack source, boolean won) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		Job job = Contracts.of(player);
		if (job == null) return refuse(source, "message.mcu.contract.none");
		if (won && job.isRival(player.getUUID())) job.stopped();
		else if (won) job.done();
		else job.end();
		source.sendSuccess(() -> Component.translatable("message.mcu.contract.stopped"), true);
		return 1;
	}

	private static int refuse(CommandSourceStack source, String why) {
		source.sendFailure(Component.translatable(why));
		return 0;
	}
}
