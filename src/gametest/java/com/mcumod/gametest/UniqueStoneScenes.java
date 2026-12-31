package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** One of each stone in a world: where they are given, on the ground, out of the world, and in a shrine of a real land. */
final class UniqueStoneScenes {

	private final ClientGameTestContext ctx;
	private final TestSingleplayerContext sp;
	private int failures;

	private UniqueStoneScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		this.ctx = ctx;
		this.sp = sp;
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			sp.getConnection().waitForChunksRender();
			new UniqueStoneScenes(ctx, sp).all();
		}
	}

	private <T> T on(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	/** Looks at every tick, and stops at the first one that will do. */
	private boolean soon(int limit, BooleanSupplier done) {
		for (int i = 0; i < limit; i++) {
			if (done.getAsBoolean()) return true;
			ctx.waitTick();
		}
		return done.getAsBoolean();
	}

	private void check(String what, boolean ok) {
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
		if (!ok) failures++;
	}

	private int loot(String table, Item item) {
		return count(loot(table), item);
	}

	private static int count(List<ItemStack> all, Item item) {
		return all.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private List<ItemStack> loot(String table) {
		return on(p -> {
			LootParams params = new LootParams.Builder(p.level()).withParameter(LootContextParams.ORIGIN, p.position()).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.CHEST);
			return p.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id(table))).getRandomItems(params);
		});
	}

	private boolean found(InfinityStone stone) {
		return on(p -> UniqueStones.isFound(p.level().getServer(), stone));
	}

	private void clear() {
		on(p -> {
			p.getInventory().clearContent();
			return null;
		});
	}

	private void all() {
		clear();
		on(p -> p.setGameMode(GameType.SURVIVAL));
		check("nothing was found yet", !found(InfinityStone.MIND) && !found(InfinityStone.TIME));
		check("the first chest has the scepter", loot("chests/hydra_base", Phase2Items.LOKI_SCEPTER) == 1 && found(InfinityStone.MIND));
		check("the second one has not", loot("chests/hydra_base", Phase2Items.LOKI_SCEPTER) == 0 && loot("chests/hydra_base", Phase2Items.SCEPTER_EMPTY) == 1);
		check("Reality once, then an orb", loot("chests/dark_monolith", Phase2Items.REALITY_STONE) == 1 && loot("chests/dark_monolith", Phase2Items.CONTAINMENT_ORB) == 1);
		check("Power once, then an orb", loot("chests/morag_vault", Phase2Items.POWER_ORB) == 1 && loot("chests/morag_vault", Phase2Items.CONTAINMENT_ORB) == 1);
		int eyes = 0, empty = 0;
		for (int i = 0; i < 30; i++) {
			List<ItemStack> chest = loot("chests/sanctum"); // both looked for in the same one
			eyes += count(chest, Phase2Items.EYE_OF_AGAMOTTO);
			empty += count(chest, Phase2Items.EYE_EMPTY);
		}
		check("one Eye with its stone (" + eyes + ", " + empty + " without)", eyes == 1 && empty > 0);

		// Seen on somebody, in a box: as in a world that began before.
		on(p -> {
			ItemStack box = new ItemStack(Items.SHULKER_BOX);
			box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Phase1Blocks.TESSERACT_ITEM))));
			p.getInventory().add(box);
			return null;
		});
		ctx.waitTicks(25);
		check("the one in somebody's box counts", soon(60, () -> found(InfinityStone.SPACE)));
		clear();

		// On the ground.
		BlockPos far = on(p -> p.blockPosition().offset(6, 3, 0));
		ItemEntity orb = on(p -> {
			ItemEntity item = new ItemEntity(p.level(), far.getX() + 0.5, far.getY() + 0.5, far.getZ() + 0.5, new ItemStack(Phase2Items.POWER_ORB), 0, 0, 0);
			item.setNoGravity(true);
			item.setPickUpDelay(32767);
			p.level().addFreshEntity(item);
			p.level().explode(null, far.getX() + 0.5, far.getY() + 0.5, far.getZ() + 1.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
			return item;
		});
		ctx.waitTicks(20); // on purpose: a blast has done its work by then
		check("an explosion does nothing to it, nor does time (" + orb.getAge() + ")", on(p -> orb.isAlive() && orb.getAge() < -30000));
		on(p -> {
			orb.setNoGravity(false);
			orb.teleportTo(orb.getX(), p.level().getMinY() - 70, orb.getZ());
			return null;
		});
		ctx.waitTicks(10);
		check("out of the world, it is there to be found again", soon(60, () -> on(p -> !orb.isAlive()) && !found(InfinityStone.POWER)));
		check("everybody is told", ctx.computeOnClient(mc -> com.mcumod.client.hud.AlertBanner.shown() != null));
		check("and the next vault has it", loot("chests/morag_vault", Phase2Items.POWER_ORB) == 1);

		shrine();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void shrine() {
		BlockPos stands = on(p -> {
			var structures = p.level().registryAccess().lookupOrThrow(Registries.STRUCTURE);
			var shrine = structures.getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id("tesseract_shrine")));
			var there = p.level().getChunkSource().getGenerator().findNearestMapStructure(p.level(), HolderSet.direct(shrine), p.blockPosition(), 60, false);
			if (there == null) return null;
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
				var chunk = p.level().getChunk((there.getFirst().getX() >> 4) + x, (there.getFirst().getZ() >> 4) + z);
				for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), p.level().getMinY(), chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 200, chunk.getPos().getMaxBlockZ())) {
					if (chunk.getBlockState(pos).is(Phase1Blocks.TESSERACT)) return pos.immutable();
				}
			}
			return null;
		});
		if (stands == null) {
			check("a shrine in this land", false);
			return;
		}
		on(p -> {
			p.teleportTo(stands.getX() + 0.5, stands.getY() + 2, stands.getZ() + 0.5);
			return null;
		});
		ctx.waitTicks(40); // on purpose: the land around has to be there; what is mined is asked, and there at once
		check("the real one being elsewhere, a shrine only had its light", mined(stands, Phase1Blocks.TESSERACT_ITEM) == 0 && mined(null, StoryItems.TESSERACT_CELL) == 6);
		// Somebody lives there and set their own down.
		on(p -> {
			p.level().setBlockAndUpdate(stands, Phase1Blocks.TESSERACT.defaultBlockState());
			Phase1Blocks.TESSERACT.setPlacedBy(p.level(), stands, p.level().getBlockState(stands), p, new ItemStack(Phase1Blocks.TESSERACT_ITEM));
			return null;
		});
		check("but one set down there stays what it is", mined(stands, Phase1Blocks.TESSERACT_ITEM) == 1);
	}

	/** Mines that block, if any, and counts what lies around of that. */
	private int mined(BlockPos pos, Item item) {
		return on(p -> {
			if (pos != null) {
				p.getInventory().clearContent();
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
				p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).forEach(ItemEntity::discard);
				p.gameMode.destroyBlock(pos);
			}
			return p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
		});
	}
}
