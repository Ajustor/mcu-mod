package com.mcumod.phases.outriders;

import com.mcumod.McuMod;
import com.mcumod.phases.outriders.OutriderRules.Stage;
import com.mcumod.phases.outriders.entity.OutriderEntities;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** The first half of the fifth act: the Outriders at the dome of Wakanda. */
public final class OutriderModule {

	/** On a level: the darkness over the place. Sent to everybody there. Never saved, the assault puts it back. */
	public static final AttachmentType<Dusk> DUSK = AttachmentRegistry.create(McuMod.id("dusk"), b -> b.syncWith(Dusk.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On a level: the assault that goes on, and how the city was before. Saved, server-only. */
	public static final AttachmentType<AssaultState> ASSAULT = AttachmentRegistry.create(McuMod.id("outrider_assault"), b -> b.persistent(AssaultState.CODEC));

	/** On a level: the ship nobody asked for, and when the last one fell. Saved, server-only. */
	public static final AttachmentType<RaidState> RAID = AttachmentRegistry.create(McuMod.id("outrider_raid"), b -> b.persistent(RaidState.CODEC));
	public static final AttachmentType<Long> LAST_RAID = AttachmentRegistry.create(McuMod.id("last_outrider_raid"), b -> b.persistent(Codec.LONG));

	private OutriderModule() {
	}

	public static void register() {
		OutriderItems.bootstrap();
		OutriderEntities.bootstrap();
		Assaults.register();
		TChallasCall.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("outriders").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("start").executes(c -> start(c.getSource(), Stage.NOTICE, 1))
								.then(Commands.argument("wave", IntegerArgumentType.integer(1, OutriderRules.LAST)).executes(c -> start(c.getSource(), Stage.NOTICE, IntegerArgumentType.getInteger(c, "wave")))))
						.then(Commands.literal("last").executes(c -> start(c.getSource(), Stage.LAST, OutriderRules.LAST)))
						.then(Commands.literal("raid").executes(c -> raid(c.getSource())))
						.then(Commands.literal("stop").executes(c -> {
							ServerLevel level = c.getSource().getLevel();
							if (!Assaults.isActive(level)) return refuse(c.getSource(), "message.mcu.outriders_none");
							Assaults.stop(level);
							c.getSource().sendSuccess(() -> Component.translatable("message.mcu.outriders_stopped"), true);
							return 1;
						})))));
	}

	private static int start(CommandSourceStack source, Stage first, int wave) {
		ServerLevel level = source.getLevel();
		WakandaCities.City city = Assaults.near(level, source.getPosition());
		String no = Assaults.refusal(level, city);
		if (no != null) return refuse(source, no);
		Assaults.start(level, city, first, wave);
		source.sendSuccess(() -> Component.translatable("message.mcu.outriders_started"), true);
		return 1;
	}

	/** Where one stands, whatever is around. */
	private static int raid(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		if (Assaults.isActive(level)) return refuse(source, "message.mcu.outriders_already");
		Assaults.land(level, BlockPos.containing(source.getPosition()));
		source.sendSuccess(() -> Component.translatable("message.mcu.outriders_started"), true);
		return 1;
	}

	private static int refuse(CommandSourceStack source, String why) {
		source.sendFailure(Component.translatable(why));
		return 0;
	}
}
