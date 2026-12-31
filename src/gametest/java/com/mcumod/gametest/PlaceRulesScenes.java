package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.gametest.FirstPlacesScenes.Found;
import com.mcumod.phases.phase1.block.MjolnirRockBlock;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.block.WorldTreeBlock;
import com.mcumod.phases.phase1.block.WorldTreeBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Apprentice;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.morag.LightFieldBlock;
import com.mcumod.phases.phase2.morag.LightRuneBlock;
import com.mcumod.phases.phase2.morag.MoragBlocks;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Keeper;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What lives in the first places, where the world put them: who is there and what they do, what one finds and reads, and what opens. Parts: crater, church, land, mystics, vault. */
final class PlaceRulesScenes extends HeroScenes {

	private static final List<String> HEARD = new CopyOnWriteArrayList<>();
	private static boolean listens;

	private PlaceRulesScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		super(ctx, sp, 0);
	}

	static void play(ClientGameTestContext ctx, String part) {
		if (!listens) ClientReceiveMessageEvents.GAME.register((message, overlay) -> HEARD.add((overlay ? "!" : "") + message.getString()));
		listens = true;
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			PlaceRulesScenes rules = new PlaceRulesScenes(ctx, sp);
			for (String c : List.of("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule natural_health_regeneration false", "difficulty normal", "time set noon", "weather clear", "gamemode survival @a")) rules.command(c);
			ctx.runOnClient(mc -> mc.options.renderDistance().set(6));
			// Until it has heard that they see the world, or three seconds later, the server ignores all they click on.
			int began = sp.getServer().computeOnServer(s -> s.getTickCount());
			rules.check("the server listens to them", rules.until(600, () -> rules.test(p -> p.connection.hasClientLoaded())));
			McuMod.LOGGER.info("[check] it did not for {} ticks", sp.getServer().computeOnServer(s -> s.getTickCount()) - began);
			if (part.equals("crater")) rules.crater();
			else if (part.equals("land")) rules.land();
			else if (part.equals("mystics")) rules.mystics();
			else if (part.equals("vault")) rules.vault();
			else rules.church();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", rules.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private Found place;

	/** The first of that name that is what one wants. */
	private void go(String name, Predicate<Found> wanted) {
		for (int i = 0; i < 80; i++) {
			double angle = i * 2.4, away = i * 500;
			Found found = FirstPlacesScenes.find(sp, name, BlockPos.containing(Math.cos(angle) * away, 0, Math.sin(angle) * away));
			if (found == null || !wanted.test(found)) continue;
			place = found;
			return;
		}
		throw new AssertionError("no such place: " + name);
	}

	private BlockPos block(int x, int up, int z) {
		return BlockPos.containing(place.at(x, up + 0.5, z));
	}

	/**
	 * Feet there, eyes towards that, and the ground under them: whoever lives there is sent before it, taken away when it is about to come, then
	 * sent again. Meanwhile nobody can be aimed at for long.
	 */
	private void stand(Vec3 feet, Vec3 at) {
		command("tp @a " + feet.x + " " + feet.y + " " + feet.z + " " + turned(feet, at));
		until(600, () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(feet) < 1.5
				&& mc.level.getChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z(), net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) != null));
	}

	/** {@code facing} would count from the feet. */
	static String turned(Vec3 feet, Vec3 at) {
		Vec3 way = at.subtract(feet.add(0, 1.62, 0));
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z)) + " " + (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z)));
	}

	private <T> T on(Function<ServerLevel, T> asked) {
		return sp.getServer().computeOnServer(s -> asked.apply(s.overworld()));
	}

	private void act(java.util.function.Consumer<ServerLevel> done) {
		sp.getServer().runOnServer(s -> done.accept(s.overworld()));
	}

	private AABB around() {
		return new AABB(place.middle()).inflate(40);
	}

	private <T extends Entity> List<T> all(EntityType<T> type) {
		return on(level -> new ArrayList<>(level.getEntities(type, e -> e.isAlive() && around().contains(e.position()))));
	}

	/** Every block of the place that answers to that. */
	private List<BlockPos> blocks(java.util.function.BiPredicate<ServerLevel, BlockPos> wanted) {
		return on(level -> {
			List<BlockPos> found = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-28, -14, -28), place.middle().offset(28, 26, 28))) if (wanted.test(level, pos)) found.add(pos.immutable());
			return found;
		});
	}

	/** What a click would go to, and who else is near. */
	private String aimed() {
		return ctx.computeOnClient(mc -> (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit ? hit.getEntity().getType().toShortString() : mc.hitResult instanceof BlockHitResult hit ? mc.level.getBlockState(hit.getBlockPos()).toString() : "nothing")
				+ mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(4)).stream().map(e -> e.getType().toShortString() + " " + e.position().subtract(mc.player.position())).toList()
				+ " " + mc.player.position() + " " + mc.player.getYRot() + " " + mc.player.getXRot() + " " + (mc.gui.screen() == null ? "" : mc.gui.screen().getClass().getSimpleName()));
	}

	private void loot(String... tables) {
		List<BlockPos> full = blocks((level, pos) -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity);
		List<String> held = on(level -> full.stream().map(pos -> ((RandomizableContainerBlockEntity) level.getBlockEntity(pos)).getLootTable()).map(table -> table == null ? "nothing" : table.identifier().getPath()).sorted().toList());
		check("so many to open, and nothing else: " + held, held.equals(java.util.Arrays.stream(tables).map(table -> "chests/" + table).sorted().toList()));
		String in = on(level -> {
			StringBuilder all = new StringBuilder();
			for (BlockPos pos : full) {
				RandomizableContainerBlockEntity box = (RandomizableContainerBlockEntity) level.getBlockEntity(pos);
				box.unpackLootTable(level.players().getFirst());
				int things = 0;
				for (ItemStack stack : box) if (!stack.isEmpty()) things++;
				all.append(things).append(' ');
			}
			return all.toString();
		});
		check("with something in each: " + in, !in.isEmpty() && !(" " + in).contains(" 0 "));
	}

	private void book(String name, int pages) {
		List<BlockPos> read = blocks((level, pos) -> level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && lectern.getBook().getHoverName().equals(Component.translatable("book.mcu." + name)));
		check("a book to read, " + name, read.size() == 1);
		if (read.isEmpty()) return;
		check("it is " + pages + " pages long", on(level -> {
			var text = ((LecternBlockEntity) level.getBlockEntity(read.getFirst())).getBook().get(DataComponents.WRITTEN_BOOK_CONTENT);
			return text != null && text.pages().size() == pages;
		}));
		BlockPos at = read.getFirst();
		Vec3 front = Vec3.atBottomCenterOf(at.relative(on(level -> level.getBlockState(at).getValue(net.minecraft.world.level.block.LecternBlock.FACING))));
		stand(front, Vec3.atCenterOf(at));
		until(100, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(at)));
		tap(Keys.USE, 1);
		check("it opens in the hands of whoever uses it", until(100, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.LecternScreen)));
		ctx.setScreen(() -> null);
	}

	// ------------------------------------------------------------------------------------------------ the crater

	private void crater() {
		go("mjolnir_crater", found -> found.kind().equals("camp"));
		Vec3 deck = place.at(-4, 2, 1);
		stand(deck, place.at(4, 3, 0));
		check("four agents guard it", until(2400, () -> all(StoryEntities.SHIELD_AGENT).size() == 4));
		check("they stand where they can: " + on(level -> level.getEntities(StoryEntities.SHIELD_AGENT, a -> true).stream().map(a -> a.blockPosition().subtract(place.middle()).toShortString()).toList()),
				all(StoryEntities.SHIELD_AGENT).stream().allMatch(a -> on(level -> level.noCollision(a)) && a.isPersistenceRequired()));
		until(400, () -> all(StoryEntities.SHIELD_AGENT).stream().allMatch(Entity::onGround));
		ShieldAgent near = all(StoryEntities.SHIELD_AGENT).stream().min(java.util.Comparator.comparingDouble(a -> a.position().distanceTo(place.at(4, 2, 0)))).orElseThrow();
		// Right in front of one, long enough for him to make up his mind.
		stand(near.position().add(place.at(-1.5, 0, 0).subtract(place.at(0, 0, 0))), near.getEyePosition());
		ctx.waitTicks(80); // on purpose: he must not take aim, however long one stands there
		check("nobody takes aim at a visitor", targets().equals("nobody"));

		HEARD.clear();
		Vec3 before = near.position();
		act(level -> near.interact(level.players().getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, before));
		check("he has a word for him: " + HEARD, until(40, () -> HEARD.stream().anyMatch(s -> s.startsWith("!"))));

		act(level -> near.hurtServer(level, level.damageSources().playerAttack(level.players().getFirst()), 2));
		check("the one who was hit answers, and only him: " + targets(), soon(60, () -> targets().equals("one")));
		server(p -> p.setHealth(p.getMaxHealth()));
		check("and shoots", until(600, () -> ownHealth() < 20));
		server(p -> p.setHealth(p.getMaxHealth()));
		command("gamemode creative @a");
		// A target in creative mode is none, but he only lets go when he thinks again.
		check("he does not bear a grudge", until(900, () -> targets().equals("nobody") && on(level -> near.getLastHurtByMob() == null)));
		// He has no target the very moment the mode changes, and the game may have forgotten the blow by itself: leave him the time to think of it.
		ctx.waitTicks(10);
		command("gamemode survival @a");
		ctx.waitTicks(60); // on purpose: the grudge must not come back
		check("not even once one could be hit again", targets().equals("nobody"));

		loot("shield_camp", "shield_camp");
		book("camp_log", 5);
		storm();
		hammer();

		act(level -> level.getEntities(StoryEntities.SHIELD_AGENT, a -> true).forEach(Entity::discard));
		away();
		stand(deck, place.at(4, 3, 0));
		until(2400, () -> on(level -> level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.containing(place.middle()).pack()) && level.isPositionEntityTicking(place.middle())));
		ctx.waitTicks(40); // on purpose: nobody must come back
		check("those who are gone are not made again", all(StoryEntities.SHIELD_AGENT).isEmpty());
	}

	/** So far that nothing is left of it in the memory of the game. */
	private void away() {
		command("tp @a " + (place.middle().getX() + 3000) + " 200 " + place.middle().getZ());
		command("effect give @a minecraft:slow_falling infinite 0 true");
		check("left behind", until(3000, () -> on(level -> !level.hasChunkAt(place.middle()))));
	}

	private String targets() {
		List<ShieldAgent> angry = all(StoryEntities.SHIELD_AGENT).stream().filter(a -> a.getTarget() instanceof net.minecraft.world.entity.player.Player).toList();
		return angry.isEmpty() ? "nobody" : angry.size() == 1 ? "one" : angry.size() + " of them";
	}

	private void storm() {
		BlockPos rock = blocks((level, pos) -> level.getBlockState(pos).is(Phase1Blocks.MJOLNIR_ROCK)).getFirst();
		check("the hammer is at the bottom of the hole", rock.getY() < place.middle().getY() - 4);
		stand(place.at(1.4, rock.getY() - place.middle().getY() - 1, 1.4), Vec3.atCenterOf(rock));
		until(100, () -> test(Entity::onGround));
		server(p -> p.setHealth(p.getMaxHealth()));
		List<BlockPos> burning = blocks((level, pos) -> level.getBlockState(pos).getBlock() instanceof BaseFireBlock);
		act(level -> ((MjolnirRockBlock) Phase1Blocks.MJOLNIR_ROCK).storm(level, rock));
		check("a storm gathers", on(level -> level.getBlockTicks().hasScheduledTick(rock, Phase1Blocks.MJOLNIR_ROCK)));
		List<? extends LightningBolt>[] bolts = new List[] {List.of()};
		check("lightning strikes the hammer", soon(6000, () -> !(bolts[0] = all(EntityTypes.LIGHTNING_BOLT)).isEmpty()) && bolts[0].stream().allMatch(b -> b.blockPosition().closerThan(rock, 2)));
		check("it is over one day", soon(12000, () -> !on(level -> level.getBlockTicks().hasScheduledTick(rock, Phase1Blocks.MJOLNIR_ROCK)) && all(EntityTypes.LIGHTNING_BOLT).isEmpty()));
		check("nothing burns", blocks((level, pos) -> level.getBlockState(pos).getBlock() instanceof BaseFireBlock).equals(burning));
		check("and whoever stood there is well (" + ownHealth() + ")", ownHealth() == 20);
	}

	/** As it always was. */
	private void hammer() {
		BlockPos rock = blocks((level, pos) -> level.getBlockState(pos).is(Phase1Blocks.MJOLNIR_ROCK)).getFirst();
		stand(place.at(1.4, rock.getY() - place.middle().getY() - 1, 1.4), Vec3.atCenterOf(rock));
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(0));
		});
		until(100, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(rock)));
		tap(Keys.USE, 10);
		check("the unworthy leave it there", on(level -> level.getBlockState(rock).is(Phase1Blocks.MJOLNIR_ROCK)) && !holds(Phase1Items.MJOLNIR));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000)));
		String before = aimed();
		tap(Keys.USE, 1);
		check("the worthy lift it, from " + before, until(60, () -> test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1)) && on(level -> !level.getBlockState(rock).is(Phase1Blocks.MJOLNIR_ROCK)));
	}

	// ------------------------------------------------------------------------------------------------ where they stand

	/** One the land pushed away from the spot the world drew for it: whoever looks for it must not be sent to the spot. */
	private void land() {
		String id = "mcu:sanctum", reached = com.mcumod.phases.story.Goal.deed(com.mcumod.phases.story.Goal.Kind.REACH, id);
		go("sanctum", found -> Math.hypot(found.middle().getX() - drawn(found).getX(), found.middle().getZ() - drawn(found).getZ()) > 30);
		BlockPos drawn = drawn(place), middle = place.middle();
		McuMod.LOGGER.info("[check] drawn at {}, stands at {}", drawn.toShortString(), middle.toShortString());
		command("gamemode creative @a");
		command("effect give @a minecraft:slow_falling infinite 0 true");
		HEARD.clear();
		command("tp @a " + (middle.getX() + 40) + " 200 " + middle.getZ());
		// Only from there on does the journal look for the nearest.
		command("execute as @a run mcu story skip mcu:darkness/hela");
		server(p -> p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS), "locate structure " + id));
		boolean told = until(1200, () -> HEARD.stream().anyMatch(line -> line.contains(middle.getX() + ", ~, " + middle.getZ())));
		check("the command leads to it: " + HEARD, told);
		check("and so does the journal", until(1200, () -> on(level -> known(level, id)).equals(middle.atY(0))));

		// What the journal of an older version told.
		act(level -> {
			var player = level.players().getFirst();
			player.setAttached(McuAttachments.STORY, Stories.progress(player).found(id, new com.mcumod.phases.story.StoryProgress.Place("minecraft:overworld", drawn.getX(), drawn.getZ())));
		});
		command("tp @a " + drawn.getX() + " 200 " + drawn.getZ());
		check("whoever was sent to the spot is told where it stands", until(1200, () -> on(level -> known(level, id)).equals(middle.atY(0))));
		check("but is not there yet", on(level -> Stories.progress(level.players().getFirst()).deed(reached)) == 0);
		command("tp @a " + (middle.getX() + 24) + " 200 " + middle.getZ());
		check("a few steps from its middle, they are", until(200, () -> on(level -> Stories.progress(level.players().getFirst()).deed(reached)) == 1));
		check("and the place is really there", !blocks((level, pos) -> level.getBlockState(pos).is(Blocks.GOLD_BLOCK)).isEmpty());
	}

	private BlockPos drawn(Found found) {
		return on(level -> level.structureManager().startsForStructure(found.middle().getX() >> 4, found.middle().getZ() >> 4, structure -> structure instanceof LaidStructure).stream()
				.filter(start -> LaidStructure.feet(start.getBoundingBox().getCenter()).equals(found.middle())).findFirst().orElseThrow().getChunkPos().getMiddleBlockPosition(0));
	}

	private static BlockPos known(ServerLevel level, String id) {
		var at = Stories.progress(level.players().getFirst()).places().get(id);
		return at == null ? BlockPos.ZERO : new BlockPos(at.x(), 0, at.z());
	}

	// ------------------------------------------------------------------------------------------------ Kamar-Taj

	private void mystics() {
		go("sanctum", found -> true);
		Vec3 court = place.at(0, 1, 6), over = place.at(0, 2, -4);
		stand(court, over);
		check("two or three learn there", until(2400, () -> all(Phase2Entities.APPRENTICE).size() >= 2) && all(Phase2Entities.APPRENTICE).size() <= 3);
		int learn = all(Phase2Entities.APPRENTICE).size();
		var master = net.minecraft.world.entity.EntityTypes.VILLAGER;
		// Not in the same chunk as they are.
		check("one master, who is of the trade", until(400, () -> all(master).size() == 1) && on(level -> all(master).getFirst().getVillagerData().profession().is(com.mcumod.village.McuVillagers.MYSTIC_MASTER.key())));
		check("each has room: " + on(level -> level.getEntities(Phase2Entities.APPRENTICE, a -> true).stream().map(a -> a.blockPosition().subtract(place.middle()).toShortString()).toList()),
				all(Phase2Entities.APPRENTICE).stream().allMatch(a -> on(level -> level.noCollision(a)) && a.isPersistenceRequired()));
		check("by day they train", soon(2400, () -> all(Phase2Entities.APPRENTICE).stream().anyMatch(a -> a.action() == Trooper.SWAY)));
		check("the master stands in his library", on(level -> all(master).getFirst().position().distanceTo(place.at(2, 4, -22)) < 12));

		Apprentice one = all(Phase2Entities.APPRENTICE).getFirst();
		HEARD.clear();
		act(level -> one.interact(level.players().getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, one.position()));
		check("one of them has a word: " + HEARD, until(40, () -> HEARD.stream().anyMatch(s -> s.startsWith("!"))));
		act(level -> one.hurtServer(level, level.damageSources().playerAttack(level.players().getFirst()), 100));
		check("a shield of sparks turns the blow away", on(level -> one.isAlive() && one.getHealth() == one.getMaxHealth() && one.getTarget() == null));

		java.util.Map<java.util.UUID, BlockPos> spots = homes();
		command("time set midnight");
		check("at night they go in", until(3600, () -> all(Phase2Entities.APPRENTICE).stream().allMatch(a -> !a.getHomePosition().equals(spots.get(a.getUUID())) && a.blockPosition().closerThan(a.getHomePosition(), 3))));
		check("under a roof", on(level -> all(Phase2Entities.APPRENTICE).stream().noneMatch(a -> level.canSeeSky(a.blockPosition()))));
		command("time set noon");
		check("and come out again in the morning", until(3600, () -> homes().equals(spots) && all(Phase2Entities.APPRENTICE).stream().allMatch(a -> a.blockPosition().closerThan(a.getHomePosition(), 3))));

		loot("sanctum", "kamar_taj");
		book("kamar_taj", 5);
		book("cagliostro", 3);
		List<BlockPos> signs = blocks((level, pos) -> level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.isWaxed() && sign.getText(SignTextSlot.FRONT).hasMessage(false));
		check("and a word at the gate", signs.size() == 1);

		act(level -> one.discard());
		away();
		stand(court, over);
		until(2400, () -> on(level -> level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.containing(place.middle()).pack()) && level.isPositionEntityTicking(place.middle())));
		check("nobody is made again, nobody is lost", until(400, () -> all(master).size() == 1 && all(Phase2Entities.APPRENTICE).size() == learn - 1));
	}

	private java.util.Map<java.util.UUID, BlockPos> homes() {
		return all(Phase2Entities.APPRENTICE).stream().collect(java.util.stream.Collectors.toMap(Entity::getUUID, net.minecraft.world.entity.Mob::getHomePosition));
	}

	// ------------------------------------------------------------------------------------------------ Morag

	private List<BlockPos> field;

	private boolean dark() {
		return on(level -> field.stream().allMatch(at -> level.getBlockState(at).is(MoragBlocks.FIELD) && level.getBlockState(at).getValue(LightFieldBlock.OPEN)));
	}

	private boolean lit() {
		return on(level -> field.stream().allMatch(at -> level.getBlockState(at).is(MoragBlocks.FIELD) && !level.getBlockState(at).getValue(LightFieldBlock.OPEN)));
	}

	/** Whether somebody fits in the door of the Orb, for whoever plays and for the world. */
	private boolean goesThrough() {
		AABB there = net.minecraft.world.entity.EntityTypes.PLAYER.getDimensions().makeBoundingBox(place.at(0, 0, -10));
		return on(level -> level.noCollision(there)) && ctx.computeOnClient(mc -> mc.level.noCollision(there));
	}

	private void vault() {
		go("morag_vault", found -> true);
		Vec3 hall = place.at(0, 0, -7), stone = place.at(7, 0, -6), door = place.at(0, 2, -10);
		stand(hall, door);
		check("vermin lives there", until(2400, () -> all(Phase2Entities.ORLONI).size() == 4));
		field = blocks((level, pos) -> level.getBlockState(pos).is(MoragBlocks.FIELD));
		check("a field of light shuts the room of the Orb", field.size() == 25 && lit() && !goesThrough());
		check("and one sees through it", until(100, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(field.getFirst()).is(MoragBlocks.FIELD))));

		// One of them on the stone, for as long as it takes a plate to notice.
		var light = all(Phase2Entities.ORLONI).getFirst();
		act(level -> {
			light.setNoAi(true);
			light.snapTo(stone.x, stone.y, stone.z);
		});
		ctx.waitTicks(30); // on purpose: the stone must not go down
		check("the vermin is too light for the stones", lit());
		act(level -> light.discard());

		stand(stone, door);
		check("the stone the signs lead to puts it out", until(100, this::dark));
		check("with all its signs", on(level -> blocks((l, pos) -> l.getBlockState(pos).is(MoragBlocks.RUNE) && l.getBlockState(pos).getValue(LightRuneBlock.OPEN)).size() > 10));
		check("one goes through", until(40, this::goesThrough));
		ctx.waitTicks(LightFieldBlock.HOLD + 40);
		check("as long as somebody stands on the stone", dark());
		stand(hall, door);
		check("then it lets one go through", dark());
		check("and comes back", until(400, this::lit) && !goesThrough());

		stand(stone, door);
		until(100, this::dark);
		stand(place.at(0, 0, -10), place.at(0, 2, -18));
		ctx.waitTicks(LightFieldBlock.HOLD * 2);
		check("never on somebody", dark() && test(p -> p.isAlive() && p.getHealth() == p.getMaxHealth()));
		stand(place.at(0, 0, -14.5), place.at(0, 1, -18));
		check("behind them, it does", until(400, this::lit) && !goesThrough());
		stand(place.at(2, 0, -13), door);
		check("whoever is in has a stone as well", until(100, this::dark));

		// A world left with the light out.
		away();
		stand(hall, door);
		until(2400, () -> on(level -> level.isPositionEntityTicking(field.getFirst())));
		check("a world left meanwhile finds it lit again", until(600, this::lit));
		stand(stone, door);
		check("and the stone still answers", until(100, this::dark));

		check("the vermin is not made again: " + all(Phase2Entities.ORLONI).size(), all(Phase2Entities.ORLONI).size() == 3);
		loot("morag_vault", "morag_looter");
		check("the Orb is where it always was", on(level -> blocks((l, pos) -> l.getBlockState(pos).is(Blocks.CHEST)).stream().anyMatch(pos -> ((RandomizableContainerBlockEntity) level.getBlockEntity(pos)).hasAnyMatching(stack -> stack.is(com.mcumod.phases.phase2.item.Phase2Items.POWER_ORB)))));
		book("morag_log", 5);
		check("a word by the field", blocks((level, pos) -> level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.isWaxed() && sign.getText(SignTextSlot.FRONT).hasMessage(false)).size() == 1);
		check("a pickaxe goes through the light", mined(field.getFirst()));
		field.removeFirst();
		stand(hall, door);
		check("what is left of it still comes back", until(600, this::lit));
		stand(stone, door);
		check("and still obeys", until(100, this::dark));
		check("nobody was bitten", test(p -> p.getHealth() == p.getMaxHealth()));
	}

	// ------------------------------------------------------------------------------------------------ the church

	/** Before him, wherever he is by now: on the ground, with neither a door nor a wall in between. */
	private Vec3 beside(Keeper keeper) {
		Vec3 eyes = keeper.getEyePosition();
		return on(level -> java.util.stream.IntStream.range(0, 48).mapToObj(i -> keeper.position().add(new Vec3(1.2 + i / 16 * 0.4, 0, 0).yRot((float) (i % 16 * Math.PI / 8))))
				.filter(at -> level.noCollision(net.minecraft.world.entity.EntityTypes.PLAYER.getDimensions().makeBoundingBox(at)) && !level.noCollision(net.minecraft.world.entity.EntityTypes.PLAYER.getDimensions().makeBoundingBox(at.add(0, -0.2, 0))))
				.filter(at -> level.clip(new net.minecraft.world.level.ClipContext(at.add(0, 1.62, 0), eyes, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, keeper)).getType() == net.minecraft.world.phys.HitResult.Type.MISS)
				.findFirst().orElse(keeper.position().add(1.2, 0, 0)));
	}

	private BlockPos eye, low, upper;

	private void church() {
		noteHurt();
		go("tesseract_shrine", found -> found.kind().equals("kept"));
		stand(place.at(0, 1, 3), place.at(0, 3, -8));
		check("somebody keeps it", until(2400, () -> all(StoryEntities.KEEPER).size() == 1));
		Keeper keeper = all(StoryEntities.KEEPER).getFirst();
		check("in the church: " + keeper.blockPosition().subtract(place.middle()).toShortString(), on(level -> level.noCollision(keeper)));
		// Still, for a talk.
		act(level -> keeper.setNoAi(true));
		stand(keeper.position().add(place.at(-1.2, 0, 0.3).subtract(place.at(0, 0, 0))), keeper.getEyePosition());
		check("one stands before him", until(200, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof Keeper)));
		HEARD.clear();
		for (int i = 0; i < Keeper.LINES; i++) {
			int said = i;
			String before = aimed();
			tap(Keys.USE, 1);
			String after = aimed();
			check("he says something, " + (i + 1) + ", from " + before + " to " + after, until(60, () -> HEARD.size() > said));
			ctx.waitTicks(4);
		}
		check("each time something else, and in the end where to put one's hand: " + HEARD, HEARD.stream().distinct().count() == Keeper.LINES
				&& HEARD.getLast().contains(ctx.computeOnClient(mc -> Component.translatable("message.mcu.keeper." + (Keeper.LINES - 1)).getString())));
		act(level -> keeper.hurtServer(level, level.damageSources().playerAttack(level.players().getFirst()), 1000));
		check("nobody can silence him", keeper.isAlive() && keeper.getHealth() == keeper.getMaxHealth());
		act(level -> keeper.setNoAi(false));

		loot("tonsberg_sacristy");
		book("parish", 4);
		List<BlockPos> signs = blocks((level, pos) -> level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.isWaxed() && sign.getText(SignTextSlot.FRONT).hasMessage(false));
		check("and what nobody can carry away, by the wall", signs.size() == 1);

		bell(keeper);
		wall();
	}

	private void bell(Keeper keeper) {
		BlockPos bell = blocks((level, pos) -> level.getBlockState(pos).is(Blocks.BELL)).getFirst();
		stand(place.at(0, 1, 6), place.at(0, 2, 11));
		check("quiet all day", !on(level -> ((BellBlockEntity) level.getBlockEntity(bell)).shaking));
		command("time set midnight");
		check("he goes to the rope", until(1500, () -> keeper.action() == Trooper.SWAY));
		check("the bell rings when night falls", soon(200, () -> on(level -> ((BellBlockEntity) level.getBlockEntity(bell)).shaking)));
		boolean home = until(2400, () -> keeper.action() == Trooper.NONE && keeper.blockPosition().closerThan(keeper.getHomePosition(), 3) && keeper.getHomeRadius() < 4);
		check("then he keeps to his room: " + on(level -> keeper.position().subtract(Vec3.atBottomCenterOf(place.middle())) + ", his home " + keeper.getHomePosition().subtract(place.middle()).toShortString() + " within " + keeper.getHomeRadius()
				+ ", he does " + keeper.action() + ", his way " + keeper.getNavigation().getPath()), home);
		command("time set noon");
		check("and again in the morning", until(1500, () -> keeper.action() == Trooper.SWAY) && soon(200, () -> on(level -> ((BellBlockEntity) level.getBlockEntity(bell)).shaking)));
	}

	private BlockPos part(int part) {
		return blocks((level, pos) -> level.getBlockState(pos).is(Phase1Blocks.WORLD_TREE) && level.getBlockState(pos).getValue(WorldTreeBlock.PART) == part).stream().findFirst().orElse(null);
	}

	private boolean open(BlockPos pos) {
		return on(level -> level.getBlockState(pos).is(Phase1Blocks.WORLD_TREE) && level.getBlockState(pos).getValue(WorldTreeBlock.OPEN));
	}

	private boolean still() {
		return on(level -> !level.getBlockTicks().hasScheduledTick(low, Phase1Blocks.WORLD_TREE) && !level.getBlockTicks().hasScheduledTick(upper, Phase1Blocks.WORLD_TREE));
	}

	private void face(BlockPos at) {
		Vec3 feet = place.at(0, -6, -5.6);
		java.util.function.BooleanSupplier faces = () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(feet) < 0.3 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(at));
		// Moved to where they are already, nothing tells when they have been: until then the server does not listen to their hand.
		if (faces.getAsBoolean()) return;
		stand(feet, Vec3.atCenterOf(at));
		until(100, faces);
	}

	/** Until something comes of it: before that, all looks as still as it will be in the end. */
	private void touch() {
		face(eye);
		tap(Keys.USE, 0);
		check("the eye answers", soon(60, () -> !still()));
	}

	private float out() {
		return ctx.computeOnClient(mc -> mc.level.getBlockEntity(low) instanceof WorldTreeBlockEntity half ? half.out(0) : -1f);
	}

	private boolean holds(BlockPos pos, net.minecraft.world.level.block.Block block) {
		return on(level -> level.getBlockState(pos).is(block));
	}

	/** The last that hurt somebody who plays, and where. */
	private static volatile String hurt = "";

	private static void noteHurt() {
		if (hurt.isEmpty()) net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((who, source, before, taken, blocked) -> {
			if (who instanceof net.minecraft.server.level.ServerPlayer) com.mcumod.McuMod.LOGGER.info("[check] note: {} felt {} at {}, {}, fell {}, tick {}", source, taken, who.position(), who.level().getBlockState(who.blockPosition()), who.fallDistance, who.level().getGameTime());
		});
		hurt = "listens";
	}

	private void wall() {
		noteHurt();
		eye = part(WorldTreeBlock.EYE);
		low = part(WorldTreeBlock.LOW);
		upper = part(WorldTreeBlock.UPPER);
		BlockPos hidden = block(0, -5, -9);
		check("the whole wall is there, and the Tesseract behind it", eye != null && low != null && upper != null && holds(hidden, Phase1Blocks.TESSERACT)
				&& blocks((level, pos) -> level.getBlockState(pos).is(Phase1Blocks.WORLD_TREE)).size() == WorldTreeBlock.WIDE * WorldTreeBlock.HIGH);
		face(low);
		tap(Keys.USE, 10);
		check("the tree itself does nothing", !open(low) && !open(upper));
		check("seen from there, the wall hides it", ctx.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(low)));

		face(eye);
		tap(Keys.USE, 0);
		check("the eye of the serpent opens it", soon(40, () -> open(low) && open(upper)));
		check("its halves slide, they do not jump", soon(40, () -> out() > 0.05f && out() < 0.95f));
		tap(Keys.USE, 2);
		check("an impatient hand changes nothing", soon(200, this::still) && open(low) && open(upper));
		check("both halves are gone into the stones", soon(60, () -> out() == 1));
		stand(place.at(0, -6, -6), Vec3.atCenterOf(hidden));
		check("one sees the Tesseract, and reaches it", until(100, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(hidden))));

		// Somebody in the way.
		Vec3 within = Vec3.atBottomCenterOf(low);
		touch();
		command("tp @a " + within.x + " " + within.y + " " + within.z);
		boolean stopped = soon(200, this::still);
		check("it shuts on nobody " + List.of(stopped, open(low), open(upper), sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()).getHealth()), stopped && open(low) && open(upper) && test(p -> p.isAlive() && p.getHealth() == p.getMaxHealth()));
		check("and opens again for the eyes too", soon(100, () -> out() == 1));
		touch();
		check("touched again, it shuts", soon(300, () -> !open(low) && !open(upper)));
		check("for the eyes too", soon(40, () -> out() == 0));

		// A world left half way.
		touch();
		soon(200, () -> open(low) && still());
		touch();
		check("on its way back", soon(20, () -> out() < 0.95f));
		away();
		stand(place.at(0, -6, -5.6), Vec3.atCenterOf(eye));
		until(2400, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(eye).is(Phase1Blocks.WORLD_TREE)) && on(level -> level.isPositionEntityTicking(eye)));
		check("whatever happened meanwhile, it stands still", until(200, this::still) && open(low) == open(upper));
		check("and what one sees is what there is", soon(60, () -> out() == (open(low) ? 1 : 0)));
		if (open(low)) {
			touch();
			until(300, () -> !open(low));
		}

		// Whoever knows the old way: a pickaxe.
		check("a pickaxe goes through", mined(low) && holds(hidden, Phase1Blocks.TESSERACT));
		stand(place.at(0, -6, -6), Vec3.atCenterOf(hidden));
		check("and one reaches it by that hole", until(100, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(hidden))));
		touch();
		check("what is left of the wall still answers", soon(40, () -> open(upper)));
		soon(200, this::still);
		check("without its eye", mined(eye));
		check("nothing falls, nothing else moves", holds(upper, Phase1Blocks.WORLD_TREE) && open(upper));
		check("and the rest can be dug as well", mined(upper) && mined(part(0)));
		check("the Tesseract is dug out as it always was", mined(hidden) && until(200, () -> test(p -> p.getInventory().countItem(Phase1Blocks.TESSERACT_ITEM) == 1 || !p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(hidden).inflate(4), e -> e.getItem().is(Phase1Blocks.TESSERACT_ITEM)).isEmpty())));
	}

	/** By hand, with a pickaxe. */
	private boolean mined(BlockPos pos) {
		server(p -> {
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
			p.gameMode.destroyBlock(pos);
		});
		return on(level -> level.getBlockState(pos).isAir());
	}
}
