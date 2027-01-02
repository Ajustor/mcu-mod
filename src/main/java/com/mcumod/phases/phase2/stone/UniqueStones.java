package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.item.StoryItems;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * One of each Infinity Stone in a world. What gives them asks here first; whoever comes second finds what it was kept in. One that
 * falls out of the world is there to be found again. Nothing is taken from anybody, and creative mode is not concerned.
 */
public final class UniqueStones {

	/** On the Overworld. Saved, server-only. */
	private static final AttachmentType<StonesLedger> LEDGER = AttachmentRegistry.create(McuMod.id("stones"), b -> b.persistent(StonesLedger.CODEC));
	private static final int PERIOD = 20;

	private UniqueStones() {
	}

	public static void register() {
		StoneOrigin.bootstrap();
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			// Not what blocks drop: those were put there by somebody.
			boolean found = table.unwrapKey().map(key -> key.identifier().getPath()).filter(path -> path.startsWith("chests/") || path.startsWith("entities/")).isPresent();
			if (!found || drops.stream().allMatch(stack -> in(stack).isEmpty())) return;
			ServerLevel level = context.getLevel();
			var at = context.getOptional(LootContextParams.ORIGIN);
			List<ItemStack> given = new ArrayList<>();
			for (ItemStack stack : drops) {
				Set<InfinityStone> stones = in(stack);
				if (stones.isEmpty()) given.add(stack);
				else if (stones.stream().anyMatch(stone -> isFound(level, stone))) {
					given.addAll(instead(stack));
					if (context.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player) tellElsewhere(player, stones.iterator().next());
				} else {
					given.add(StoneOrigin.mark(stack, Universes.of(level)));
					stones.forEach(stone -> saw(level, stone, "", at == null ? BlockPos.ZERO : BlockPos.containing(at)));
				}
			}
			drops.clear();
			drops.addAll(given);
		});
		// Those of worlds that began before, those of creative mode, and where they all are now.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % PERIOD != 0) return;
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				for (Held held : carried(player)) write(server, held.universe(), ledger(server, held.universe()).with(held.stone().ordinal(), at(player.level(), player.getScoreboardName(), player.blockPosition())));
			}
		});
		// On the ground neither time, nor fire, nor an explosion gets the better of them.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!(entity instanceof ItemEntity item) || in(item.getItem()).isEmpty()) return;
			item.setUnlimitedLifetime();
			item.setPermanentlyInvulnerable(true);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (!(entity instanceof ItemEntity item) || item.getRemovalReason() == null || !item.getRemovalReason().shouldDestroy()) return;
			// Picked up, it is empty by now; and other mods take things away in ways of their own.
			if (item.getRemovalReason() != Entity.RemovalReason.KILLED && item.getY() > level.getMinY() - 32) return;
			for (Held held : held(item.getItem())) lost(level.getServer(), held);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("stones").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> list(c.getSource()))
						.then(Commands.literal("release").then(Commands.argument("stone", StringArgumentType.word())
								.suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.of(InfinityStone.values()).map(UniqueStones::word), b))
								.executes(c -> release(c.getSource(), StringArgumentType.getString(c, "stone"))))))));
	}

	// ------------------------------------------------------------------------------------------------ what is where

	/** A stone, and the universe it comes from: each has six of its own. */
	public record Held(InfinityStone stone, int universe) {
	}

	/** Whether the one that belongs to the universe of that world was. */
	public static boolean isFound(ServerLevel level, InfinityStone stone) {
		return ledger(level).isFound(stone.ordinal());
	}

	private static StonesLedger ledger(ServerLevel level) {
		return ledger(level.getServer(), Universes.of(level));
	}

	private static StonesLedger ledger(MinecraftServer server, int universe) {
		ServerLevel first = server.getLevel(Universes.in(Level.OVERWORLD, universe));
		return first == null ? StonesLedger.EMPTY : first.getAttachedOrElse(LEDGER, StonesLedger.EMPTY);
	}

	private static void write(MinecraftServer server, int universe, StonesLedger next) {
		ServerLevel first = server.getLevel(Universes.in(Level.OVERWORLD, universe));
		if (first != null && next != ledger(server, universe)) first.setAttached(LEDGER, next);
	}

	private static void write(ServerLevel level, StonesLedger next) {
		write(level.getServer(), Universes.of(level), next);
	}

	private static StonesLedger.Seen at(ServerLevel level, String who, BlockPos pos) {
		return new StonesLedger.Seen(who, level.dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ());
	}

	/** The one that belongs there. */
	public static void saw(ServerLevel level, InfinityStone stone, String who, BlockPos pos) {
		write(level, ledger(level).with(stone.ordinal(), at(level, who, pos)));
	}

	/** Set down there: it is that very block. */
	public static void placed(ServerLevel level, InfinityStone stone, String who, BlockPos pos) {
		write(level, ledger(level).moved(stone.ordinal(), at(level, who, pos)));
	}

	/** Whether that is where it was last seen, to the block. */
	public static boolean isAt(ServerLevel level, InfinityStone stone, BlockPos pos) {
		StonesLedger.Seen seen = ledger(level).seen().get(stone.ordinal());
		return seen != null && seen.isAt(at(level, "", pos));
	}

	/** Out of the world: it is somewhere else in it, for whoever looks. */
	private static void lost(MinecraftServer server, Held held) {
		InfinityStone stone = held.stone();
		StonesLedger ledger = ledger(server, held.universe());
		if (!ledger.isFound(stone.ordinal())) return;
		write(server, held.universe(), ledger.without(stone.ordinal()));
		Alert alert = new Alert(Component.translatable("alert.mcu.stone_lost", name(stone)), Component.translatable("alert.mcu.stone_lost.text"), stone.color, SoundEvents.BEACON_DEACTIVATE, 100);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) Alerts.send(player, alert);
	}

	/** Every stone in there, whatever it is kept in. */
	public static Set<InfinityStone> in(ItemStack stack) {
		return stones(held(stack));
	}

	private static Set<InfinityStone> stones(Set<Held> held) {
		Set<InfinityStone> all = EnumSet.noneOf(InfinityStone.class);
		for (Held one : held) all.add(one.stone());
		return all;
	}

	/** The same, with where each comes from. */
	public static Set<Held> held(ItemStack stack) {
		Set<Held> all = new HashSet<>();
		collect(stack, all, 0);
		return all;
	}

	private static void collect(ItemStack stack, Set<Held> all, int deep) {
		if (stack.isEmpty() || deep > 4) return;
		for (InfinityStone stone : InfinityStone.values()) if (stone.isIn(stack)) all.add(new Held(stone, StoneOrigin.of(stack)));
		GauntletStones set = stack.get(Phase2Items.GAUNTLET_STONES); // the gauntlet, or a breastplate of the Mark 85
		if (set != null) collect(set, all);
		ItemContainerContents box = stack.get(DataComponents.CONTAINER);
		if (box != null) box.nonEmptyItemCopyStream().forEach(inner -> collect(inner, all, deep + 1));
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) bundle.itemCopies().forEach(inner -> collect(inner, all, deep + 1));
	}

	private static void collect(GauntletStones set, Set<Held> all) {
		for (InfinityStone stone : InfinityStone.values()) if (set.has(stone.ordinal())) all.add(new Held(stone, set.universe(stone.ordinal())));
	}

	private static Set<Held> carried(ServerPlayer player) {
		Set<Held> all = heldBy(player);
		for (int i = 0; i < player.getEnderChestInventory().getContainerSize(); i++) collect(player.getEnderChestInventory().getItem(i), all, 0);
		return all;
	}

	/** In their bag, their hands or their hero equipment, whatever it is kept in. Only looked at. */
	public static Set<InfinityStone> onThem(ServerPlayer player) {
		return stones(heldBy(player));
	}

	private static Set<Held> heldBy(ServerPlayer player) {
		Set<Held> all = new HashSet<>();
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) collect(player.getInventory().getItem(i), all, 0);
		collect(Infinite.stones(player), all);
		Gear.find(player, stack -> {
			collect(stack, all, 0);
			return false;
		});
		return all;
	}

	// ------------------------------------------------------------------------------------------------ for those who come second

	/** What it was kept in, and something for the way. */
	public static List<ItemStack> instead(ItemStack stack) {
		Item empty = stack.is(Phase2Items.LOKI_SCEPTER) ? Phase2Items.SCEPTER_EMPTY : stack.is(Phase2Items.EYE_OF_AGAMOTTO) ? Phase2Items.EYE_EMPTY
				: stack.is(Phase1Blocks.TESSERACT_ITEM) ? null : Phase2Items.CONTAINMENT_ORB;
		return List.of(empty == null ? new ItemStack(StoryItems.TESSERACT_CELL, 6) : new ItemStack(empty), new ItemStack(Items.DIAMOND, 4));
	}

	public static void tellElsewhere(ServerPlayer player, InfinityStone stone) {
		player.sendOverlayMessage(Component.translatable("message.mcu.stone_elsewhere", name(stone)));
	}

	private static Component name(InfinityStone stone) {
		return new ItemStack(stone.bare()).getHoverName();
	}

	// ------------------------------------------------------------------------------------------------ for operators

	private static String word(InfinityStone stone) {
		return stone.name().toLowerCase(Locale.ROOT);
	}

	private static int list(CommandSourceStack source) {
		StonesLedger ledger = ledger(source.getLevel());
		for (InfinityStone stone : InfinityStone.values()) {
			StonesLedger.Seen seen = ledger.seen().get(stone.ordinal());
			source.sendSuccess(() -> seen == null ? Component.translatable("message.mcu.stones_free", name(stone))
					: Component.translatable("message.mcu.stones_seen", name(stone), seen.who().isEmpty() ? "-" : seen.who(), seen.x(), seen.y(), seen.z(), seen.dimension()), false);
		}
		return ledger.seen().size();
	}

	private static int release(CommandSourceStack source, String word) {
		for (InfinityStone stone : InfinityStone.values()) {
			if (!word(stone).equals(word)) continue;
			write(source.getLevel(), ledger(source.getLevel()).without(stone.ordinal()));
			source.sendSuccess(() -> Component.translatable("message.mcu.stones_free", name(stone)), true);
			return 1;
		}
		source.sendFailure(Component.translatable("message.mcu.stones_unknown", word));
		return 0;
	}
}
