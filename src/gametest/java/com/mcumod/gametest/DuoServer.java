package com.mcumod.gametest;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Dev-only: lets the two players of {@link DuoScenes} set the stage of a dedicated server, without any rights. */
public final class DuoServer implements DedicatedServerModInitializer {

	private static final UUID OWNER = new UUID(0, 42);

	@Override
	public void onInitializeServer() {
		if (System.getenv("MCU_DUO_DIR") == null) return;
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
				Commands.literal("mcutest").then(Commands.argument("what", StringArgumentType.greedyString()).executes(context -> {
					act(context.getSource().getServer(), StringArgumentType.getString(context, "what"));
					return 1;
				}))));
	}

	private static void act(MinecraftServer server, String what) {
		ServerLevel home = server.overworld();
		String[] words = what.split(" ", 2);
		switch (words[0]) {
			case "nether" -> SlingPortal.open(OWNER, home, new BlockPos(60, -60, -4), 0f, server.getLevel(Level.NETHER), new BlockPos(200, 80, 40), -90f);
			case "far" -> SlingPortal.open(OWNER, home, new BlockPos(60, -60, -4), 0f, home, new BlockPos(120, -60, 40), -90f);
			case "close" -> SlingPortal.close(OWNER);
			case "suit" -> {
				ServerPlayer player = server.getPlayerList().getPlayerByName(words[1]);
				player.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
				for (SuitPiece piece : SuitPiece.values()) {
					player.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
				}
			}
			case "where" -> {
				StringBuilder all = new StringBuilder();
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					all.append(p.getGameProfile().name()).append(' ').append(p.level().dimension().identifier()).append(' ')
							.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append('\n');
				}
				DuoScenes.signal(words[1], all.toString());
			}
			default -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), what);
		}
	}
}
