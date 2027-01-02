package com.mcumod.phases.hela;

import com.mcumod.McuMod;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** The first half of the fourth act: Ragnarok over Asgard, the dead and their wolf, and Hela. */
public final class HelaModule {

	/** On Asgard: its sky. Sent to everybody there. Never saved, Ragnarok puts it back. */
	public static final AttachmentType<Embers> EMBERS = AttachmentRegistry.create(McuMod.id("embers"), b -> b.syncWith(Embers.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On Asgard: the Ragnarok that goes on. Saved, server-only. */
	public static final AttachmentType<RagnarokState> RAGNAROK = AttachmentRegistry.create(McuMod.id("ragnarok"), b -> b.persistent(RagnarokState.CODEC));

	/** On a player: they held the bridge and have yet to beat Hela, see {@link Ragnaroks#start}. Saved, server-only. */
	public static final AttachmentType<Boolean> BRIDGE_HELD = AttachmentRegistry.create(McuMod.id("bridge_held"), b -> b.persistent(Codec.BOOL).copyOnDeath());

	/** On a player: Heimdall told them how to ask for the horn. Saved, server-only. */
	public static final AttachmentType<Boolean> TOLD = AttachmentRegistry.create(McuMod.id("heimdall_told"), b -> b.persistent(Codec.BOOL).copyOnDeath());

	/** On a player: their weapons that Hela caught, see {@link KeptWeapons}. Saved, server-only. */
	public static final AttachmentType<List<ItemStack>> KEPT = AttachmentRegistry.create(McuMod.id("kept_weapons"), b -> b.persistent(ItemStack.CODEC.listOf()).copyOnDeath());

	/** On a player: her antlers, worn in the hero equipment. Seen by everybody. */
	public static final AttachmentType<Boolean> ANTLERED = AttachmentRegistry.create(McuMod.id("antlered"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	private HelaModule() {
	}

	public static void register() {
		HelaItems.bootstrap();
		HelaEntities.bootstrap();
		Ragnaroks.register();
		KeptWeapons.register();
		InnerStorm.register();
		HeimdallsWatch.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(HelaModule::wears));
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("ragnarok").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("start").executes(c -> start(c, RagnarokRules.Stage.NOTICE, 1)))
						.then(Commands.literal("fenris").executes(c -> start(c, RagnarokRules.Stage.NOTICE, RagnarokRules.LAST)))
						.then(Commands.literal("hela").executes(c -> start(c, RagnarokRules.Stage.THRONE, RagnarokRules.LAST)))
						.then(Commands.literal("stop").executes(c -> {
							ServerLevel asgard = Universes.get(c.getSource().getLevel(), Asgard.KEY);
							if (asgard == null || !Ragnaroks.isActive(asgard)) return refuse(c.getSource(), "message.mcu.ragnarok_none");
							Ragnaroks.stop(asgard);
							c.getSource().sendSuccess(() -> Component.translatable("message.mcu.ragnarok_stopped"), true);
							return 1;
						})))));
	}

	private static int start(CommandContext<CommandSourceStack> context, RagnarokRules.Stage stage, int wave) throws CommandSyntaxException {
		ServerLevel asgard = Universes.get(context.getSource().getLevel(), Asgard.KEY);
		String no = asgard == null ? "message.mcu.ragnarok_elsewhere" : Ragnaroks.refusal(asgard);
		if (no != null) return refuse(context.getSource(), no);
		Ragnaroks.start(asgard, stage, wave);
		context.getSource().sendSuccess(() -> Component.translatable("message.mcu.ragnarok_started"), true);
		return 1;
	}

	private static int refuse(CommandSourceStack source, String why) {
		source.sendFailure(Component.translatable(why));
		return 0;
	}

	private static void wears(ServerPlayer player) {
		boolean antlers = player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && Gear.get(player, GearSlot.FACE).is(HelaItems.headdress());
		if (player.getAttachedOrElse(ANTLERED, false) != antlers) player.setAttached(ANTLERED, antlers);
	}
}
