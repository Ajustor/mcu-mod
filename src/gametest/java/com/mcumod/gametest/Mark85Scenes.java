package com.mcumod.gametest;

import com.mcumod.client.gui.SuitPartsScreen;
import com.mcumod.client.gui.SuitStonesScreen;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mcumod.phases.stark.StarkItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;

/** The Mark 85: what it looks like, its weapons of energy, lightning, an empty reactor, death, other worlds, the game opened again. */
final class Mark85Scenes extends HydraFights {

	private static final KeyMapping FIRE = Keys.PRIMARY, BLADE = Keys.SECONDARY;
	private static final ActionSlot SHIELD = ActionSlot.SLOT_6, REPAIR = ActionSlot.SLOT_7, COLLECTOR = ActionSlot.SLOT_8;

	Mark85Scenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("look".equals(Played.part())) twice(ctx, Mark85Scenes::new, Mark85Scenes::look, null);
		else if ("stones".equals(Played.part())) twice(ctx, Mark85Scenes::new, Mark85Scenes::stones, Mark85Scenes::stonesAgain);
		else twice(ctx, Mark85Scenes::new, Mark85Scenes::all, Mark85Scenes::openedAgain);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void camera(CameraType camera, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(camera);
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			if (mc.gui.hud.isHidden() == (camera == CameraType.FIRST_PERSON)) mc.gui.hud.toggle(); // the hand goes with it
		});
		ctx.waitTicks(3);
	}

	@Override
	void view(CameraType camera, float yaw, float pitch) {
		super.view(camera, yaw, pitch);
		camera(camera, yaw, pitch);
	}

	private String now(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot));
	}

	private void ready() {
		refill();
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100)));
	}

	/** Whatever was fired before no longer has to be waited for. */
	private void rested() {
		clearTargets();
		ctx.waitTicks(20);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ready();
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private boolean suited() {
		return test(p -> NanoSuit.suit(p) == Phase3Suits.MARK_85 && NanoSuit.worn(p).size() == SuitPart.values().length);
	}

	private void housed(SuitDefinition under) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				pieces.add(new ItemStack(Phase1Items.piece(Phase3Suits.MARK_85, piece)));
				if (under != null) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(under, piece)));
			}
			ItemStack housing = new ItemStack(Phase3Items.MARK_85_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(5, housing);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
		});
		ready();
		ctx.waitTicks(15);
	}

	/** What a golem standing there does to them, as the game deals it. */
	private float blow(double x, double z, float damage) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			LivingEntity golem = EntityTypes.IRON_GOLEM.create(p.level(), EntitySpawnReason.COMMAND);
			golem.setPos(x, y, z);
			float before = p.getHealth();
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(golem), damage);
			return before - p.getHealth();
		});
	}

	private void hold(ActionSlot place, int ticks) {
		hold(Reserve.key(ctx, place), ticks);
	}

	private void release(ActionSlot place) {
		release(Reserve.last(place));
	}

	private void hold(KeyMapping key, int ticks) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(ticks);
	}

	private void release(KeyMapping key) {
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(3);
	}

	private boolean overcharged() {
		return test(Mark85Weapons::isOvercharged) && ctx.computeOnClient(mc -> Mark85Weapons.isOvercharged(mc.player));
	}

	private void lightning() {
		command("execute at @a run summon minecraft:lightning_bolt ~ ~ ~");
	}

	// ------------------------------------------------------------------------------------------------ the stones

	private float strain() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(StoneAbilities.OVERLOAD));
	}

	private int set() {
		return sp.getServer().computeOnServer(s -> InfinityGauntletItem.stones(s.getPlayerList().getPlayers().getFirst().getItemBySlot(EquipmentSlot.CHEST)).set());
	}

	private int worn(SuitPiece piece) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getDamageValue());
	}

	/** No part is still on its way back: until then it cannot be called. */
	private boolean settled() {
		return test(p -> p.getAttachedOrElse(McuAttachments.NANO_FOLDING, 0) == 0);
	}

	private void crouched(KeyMapping key) {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		tap(key, 3);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(3);
	}

	/** From the panel, by the same key. */
	private void make() {
		crouched(Keys.SLOT_6);
		tap(Keys.SLOT_6, 3);
	}

	private boolean shows(Class<?> screen) {
		return ctx.computeOnClient(mc -> screen.isInstance(mc.gui.screen()));
	}

	private void close() {
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		ctx.waitTicks(3);
	}

	private void calm() {
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(StoneAbilities.OVERLOAD, -100f));
		});
	}

	private static int slot(ServerPlayer p, int place) {
		return java.util.stream.IntStream.range(0, p.inventoryMenu.slots.size()).filter(i -> p.inventoryMenu.slots.get(i).container == p.getInventory() && p.inventoryMenu.slots.get(i).getContainerSlot() == place).findFirst().orElseThrow();
	}

	private static com.mcumod.phases.phase2.stone.GauntletStones held(ServerPlayer p, int place) {
		return com.mcumod.phases.phase3.ability.StonePouch.stones(p.getInventory().getItem(place));
	}

	/** The mouse over that place of the first row of the bag. */
	private void over(int place) {
		double[] at = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			return new double[] {((mc.gui.screen().width - 176) / 2 + 16 + 18 * (place - 9)) * scale, ((mc.gui.screen().height - 166) / 2 + 92) * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(3);
	}

	/** What is under the hand after a right click with nothing in it on that place of the bag. */
	private ItemStack clicked(ServerPlayer p, int place) {
		p.inventoryMenu.setCarried(ItemStack.EMPTY);
		p.inventoryMenu.clicked(slot(p, place), 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
		ItemStack out = p.inventoryMenu.getCarried().copy();
		p.inventoryMenu.setCarried(ItemStack.EMPTY);
		return out;
	}

	/** Left in the suit by somebody who cannot wear it any more: they live on in a synthetic body, or have another path. */
	private void forgotten() {
		server(p -> {
			reset(p);
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(Phase3Suits.MARK_85, piece)));
			com.mcumod.phases.phase2.stone.InfinityGauntletItem.put(pieces.get(SuitPiece.CHEST.ordinal()), com.mcumod.phases.phase2.stone.GauntletStones.of(0b101));
			p.getInventory().setItem(9, pieces.get(SuitPiece.CHEST.ordinal()).copy());
			ItemStack housing = new ItemStack(Phase3Items.MARK_85_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(10, housing);
		});
		for (int place : new int[] {9, 10}) {
			String in = place == 9 ? "the breastplate" : "the housing";
			check("no Iron Man: a right click takes one out of " + in, test(p -> clicked(p, place).is(InfinityStone.SPACE.bare()) && UniqueStones.in(p.getInventory().getItem(place)).equals(java.util.Set.of(InfinityStone.REALITY))));
			check("and then the other", test(p -> clicked(p, place).is(InfinityStone.REALITY.bare()) && UniqueStones.in(p.getInventory().getItem(place)).isEmpty()));
		}
		// With the mouse, as in a bundle: the gauntlet, the breastplate, the housing.
		ItemStack full = com.mcumod.phases.phase2.stone.InfinityGauntletItem.complete();
		server(p -> {
			p.getInventory().setItem(11, full.copy());
			for (InfinityStone stone : List.of(InfinityStone.SPACE, InfinityStone.MIND, InfinityStone.SOUL)) for (int place : new int[] {9, 10}) {
				p.inventoryMenu.setCarried(new ItemStack(stone.bare()));
				p.inventoryMenu.clicked(slot(p, place), 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
			}
			p.inventoryMenu.setCarried(ItemStack.EMPTY);
		});
		check("a click with a stone puts it in, in the breastplate as in the housing", test(p -> held(p, 9).set() == 0b100011 && held(p, 10).set() == 0b100011));
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.setScreenAndShow(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
		ctx.waitTicks(5);
		for (int place : new int[] {9, 10, 11}) {
			over(place);
			int before = sp.getServer().computeOnServer(s -> held(s.getPlayerList().getPlayers().getFirst(), place).selected());
			ctx.getInput().scroll(-1);
			check("the wheel chooses the following one, in " + place, until(40, () -> test(p -> held(p, place).selected() != before)));
			int chosen = sp.getServer().computeOnServer(s -> held(s.getPlayerList().getPlayers().getFirst(), place).selected());
			check("and it is shown so", ctx.computeOnClient(mc -> com.mcumod.phases.phase3.ability.StonePouch.stones(mc.player.getInventory().getItem(place)).selected()) == chosen);
			shot("22_pouch_" + place);
			ctx.getInput().scroll(1);
			check("the other way, the one before", until(40, () -> test(p -> held(p, place).selected() == before)));
			ctx.getInput().scroll(-1);
			until(40, () -> test(p -> held(p, place).selected() == chosen));
			ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
			check("a right click takes that one out", until(40, () -> test(p -> p.containerMenu.getCarried().is(InfinityStone.values()[chosen].bare()) && !held(p, place).has(chosen))));
			ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			check("a left one puts it back", until(40, () -> test(p -> p.containerMenu.getCarried().isEmpty() && held(p, place).has(chosen))));
		}
		close();
		check("the suit is whole in its housing", test(p -> com.mcumod.phases.phase2.item.SuitCarrierItem.contents(p.getInventory().getItem(10)).size() == SuitPiece.values().length));
		server(p -> p.getInventory().clearContent());
	}

	private void stones() {
		forgotten();
		command("gamemode survival @a");
		command("gamerule send_command_feedback false");
		housed(null);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(Keys.SLOT_5, 4);
		check("the suit is on", until(100, () -> suited()));

		crouched(Keys.SLOT_6);
		check("no stone yet: the panel opens", shows(SuitStonesScreen.class) && test(p -> NanoGauntlet.worn(p).isEmpty()));
		server(p -> {
			for (InfinityStone stone : InfinityStone.values()) if (stone != InfinityStone.SOUL) p.getInventory().setItem(10 + stone.ordinal(), new ItemStack(stone.bare()));
		});
		ctx.waitTicks(3);
		int[] at = ctx.computeOnClient(mc -> new int[]{mc.gui.screen().width / 2, Math.max(4, (mc.gui.screen().height - 192) / 2) + 26 + 11});
		ctx.runOnClient(mc -> mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(at[0], at[1], new net.minecraft.client.input.MouseButtonInfo(0, 0)), false));
		check("a click sets one", until(100, () -> set() == 1 && test(p -> p.getInventory().getItem(10).isEmpty())));
		press(1);
		press(2);
		shot("20_panel_half");
		press(3);
		press(4);
		press(5);
		check("five of them, not the one that is missing", set() == 0b11111 && test(p -> !InfinityStone.carriesBare(p)));
		check("the world knows where they are", test(p -> UniqueStones.onThem(p).size() == 5));
		press(4);
		check("one comes out again", set() == 0b01111 && test(p -> p.getInventory().contains(s -> s.is(InfinityStone.TIME.bare()))));
		press(4);
		check("and goes back", set() == 0b11111);
		close();
		calm();
		ctx.waitTicks(40); // on purpose: long enough for a bare stone to strain them
		check("in the suit they burn nobody", strain() == 0);

		crouched(Keys.SLOT_5);
		check("the panel of the parts", shows(SuitPartsScreen.class));
		shot("21_parts");
		close();

		crouched(Keys.SLOT_6);
		check("with stones in it, the panel opens again", shows(SuitStonesScreen.class) && test(p -> NanoGauntlet.worn(p).isEmpty()));
		press(1);
		check("to take one out", set() == 0b11101);
		press(1);
		check("or put it back", set() == 0b11111);
		shot("21b_panel_again");
		tap(Keys.SLOT_6, 3);
		check("and the same key closes it", !shows(SuitStonesScreen.class));
		check("the gauntlet is made, on both sides", until(100, () -> test(p -> !NanoGauntlet.worn(p).isEmpty()) && ctx.computeOnClient(mc -> !NanoGauntlet.worn(mc.player).isEmpty())));
		check("its keys (" + now(ActionSlot.PRIMARY) + ", " + now(ActionSlot.SECONDARY) + ")", now(ActionSlot.UTILITY).equals("next_stone") && now(ActionSlot.PRIMARY).equals("mind_ray") && now(ActionSlot.SLOT_5).equals("mind_legion") && now(ActionSlot.ULTIMATE).equals("mind_wave"));
		ctx.waitTicks(15); // the stones are down for the pictures
		int fov = ctx.computeOnClient(mc -> mc.options.fov().get());
		ctx.runOnClient(mc -> mc.options.fov().set(30));
		ctx.getInput().resizeWindow(1600, 900);
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("22_front");
		ctx.runOnClient(mc -> {
			mc.player.setYBodyRot(270);
			mc.player.yBodyRotO = mc.player.yBodyRot;
		});
		shot("22_side");
		ctx.runOnClient(mc -> {
			mc.player.setYBodyRot(90);
			mc.player.yBodyRotO = mc.player.yBodyRot;
		});
		shot("22_other_side");
		ctx.runOnClient(mc -> mc.options.fov().set(fov));
		camera(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(5);
		shot("23_eyes");

		crouched(Keys.SLOT_6);
		check("the same key gives the suit its weapons back", until(100, () -> test(p -> NanoGauntlet.worn(p).isEmpty())) && now(ActionSlot.SLOT_6).equals("forearm_shield"));
		ctx.waitTicks(15);
		make();
		check("and makes it again", until(100, () -> test(p -> !NanoGauntlet.worn(p).isEmpty())));

		// A power: half of the strain for the body, the rest for the suit.
		ctx.getInput().moveCursor(3, 0); // the game takes no notice of the first one
		openStones();
		pointAt(InfinityStone.POWER.ordinal());
		ctx.getInput().releaseKey(Keys.UTILITY);
		until(20, () -> test(p -> InfinityGauntletItem.selected(p) == InfinityStone.POWER));
		check("the Power in use", test(p -> InfinityGauntletItem.selected(p) == InfinityStone.POWER) && now(ActionSlot.PRIMARY).equals("power_blast"));
		calm();
		target(-5);
		float whole = health();
		int before = worn(SuitPiece.CHEST);
		tap(Keys.PRIMARY, 3);
		float suited = strain();
		int cost = worn(SuitPiece.CHEST) - before;
		check("it strikes (" + (whole - health()) + "), the suit wears out (" + cost + ")", health() < whole && cost > 10);
		clearTargets();
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, InfinityGauntletItem.put(new ItemStack(Phase2Items.INFINITY_GAUNTLET), new GauntletStones(GauntletStones.ALL, InfinityStone.POWER.ordinal()))));
		calm();
		ctx.waitTicks(3);
		before = worn(SuitPiece.CHEST);
		tap(Keys.PRIMARY, 3);
		check("the real one strains twice as much (" + strain() + " for " + suited + ") and leaves the suit alone", strain() > suited * 1.7f && worn(SuitPiece.CHEST) <= before);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		calm();

		// Without the arm, no gauntlet; the stones follow the torso.
		server(p -> NanoSuit.toggle(p, SuitPart.RIGHT_GLOVE.ordinal()));
		check("no hand, no gauntlet", until(100, () -> test(p -> NanoGauntlet.worn(p).isEmpty()) && set() == 0b11111 && settled()));
		ready();
		server(p -> NanoSuit.toggle(p, SuitPart.TORSO.ordinal()));
		check("the torso takes them to its housing", until(100, () -> set() == 0 && test(p -> UniqueStones.onThem(p).size() == 5) && settled()));
		ready();
		server(p -> NanoSuit.toggle(p, SuitPart.TORSO.ordinal()));
		ctx.waitTicks(25);
		ready();
		server(p -> NanoSuit.toggle(p, SuitPart.RIGHT_GLOVE.ordinal()));
		check("and brings them back", until(100, () -> suited() && set() == 0b11111 && settled()));

		// The snap, with the sixth.
		server(p -> {
			p.getInventory().setItem(20, new ItemStack(InfinityStone.SOUL.bare()));
			NanoGauntlet.toggle(p, InfinityStone.SOUL.ordinal());
			p.setHealth(p.getMaxHealth());
			for (SuitPiece piece : SuitPiece.values()) p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).setDamageValue(0);
		});
		make();
		calm();
		check("complete: the snap", set() == GauntletStones.ALL && now(ActionSlot.UTILITY).equals("next_stone"));
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(10);
		shot("24_six");
		ctx.getInput().moveCursor(3, 0);
		clickSnap();
		ctx.waitTicks(40);
		shot("24_fingers");
		ctx.waitTicks(35);
		check("the bearer keeps three hearts at most (" + ownHealth() + ")", test(p -> p.isAlive() && p.getHealth() <= 8 && p.getHealth() > 2));
		check("the suit is nearly gone", worn(SuitPiece.CHEST) > 1000 && worn(SuitPiece.HELMET) > 500 && suited());

		// Struck until it breaks: nothing is lost.
		server(p -> {
			ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
			chest.hurtAndBreak(5000, p, EquipmentSlot.CHEST);
		});
		check("the breastplate broken, the six are in the bag", until(100, () -> test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && UniqueStones.onThem(p).size() == 6 && InfinityStone.carriesBare(p))));

		// Bodies of metal.
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.ULTRON);
			p.getInventory().setItem(10, new ItemStack(InfinityStone.POWER.bare()));
			p.setHealth(p.getMaxHealth());
		});
		calm();
		ctx.waitTicks(140); // on purpose: long enough for a bare stone to burst
		check("a bare stone does nothing to Ultron", strain() == 0 && test(p -> p.getHealth() >= p.getMaxHealth()));
		server(p -> {
			p.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.VISION);
			p.setItemInHand(InteractionHand.MAIN_HAND, InfinityGauntletItem.complete());
		});
		calm();
		ctx.waitTicks(5);
		tap(Keys.SECONDARY, 4);
		check("nor the powers to Vision", strain() == 0);
		clickSnap();
		ctx.waitTicks(75);
		check("nor the snap (" + ownHealth() + ")", test(p -> !p.getAttachedOrCreate(McuAttachments.COOLDOWNS).isReady(GauntletAbilities.SNAP.toString(), p.level().getGameTime() + 6000) && p.getHealth() >= p.getMaxHealth()));

		// For the game opened again.
		server(p -> p.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.HUMAN));
		housed(null);
		tap(Keys.SLOT_5, 4);
		ctx.waitTicks(40);
		server(p -> {
			p.getInventory().setItem(20, new ItemStack(InfinityStone.MIND.bare()));
			NanoGauntlet.toggle(p, InfinityStone.MIND.ordinal());
		});
		check("one for later", set() == 1 << InfinityStone.MIND.ordinal());
	}

	private void press(int stone) {
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1 + stone);
		ctx.waitTicks(4);
	}

	private void stonesAgain() {
		check("saved with the suit", until(100, () -> set() == 1 << InfinityStone.MIND.ordinal() && test(p -> NanoGauntlet.worn(p).isEmpty())));
	}

	// ------------------------------------------------------------------------------------------------ the scene

	private void all() {
		look();
		weapons();
		collector();
		empty();
		gone();
		made();
	}

	private void line(String name, float yaw, SuitDefinition... suits) {
		server(p -> {
			for (int i = 0; i < suits.length; i++) {
				Mannequin m = EntityTypes.MANNEQUIN.create(p.level(), EntitySpawnReason.COMMAND);
				m.setPos(60.5 + (i - (suits.length - 1) / 2.0) * 1.5, y, -3.4);
				m.setYRot(yaw);
				m.setYHeadRot(yaw);
				m.setYBodyRot(yaw);
				for (SuitPiece piece : SuitPiece.values()) m.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suits[i], piece)));
				m.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
				p.level().addFreshEntity(m);
			}
		});
		view(CameraType.FIRST_PERSON, 180, 9);
		shot(name);
		server(p -> p.level().getEntities(EntityTypes.MANNEQUIN, e -> true).forEach(e -> e.discard()));
	}

	private void look() {
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> mc.options.fov().set(50));
		command("fill 45 " + (y - 1) + " -12 76 " + (y - 1) + " 12 minecraft:smooth_stone");
		line("01_line_front", 0, Phase3Suits.MARK_46, Phase3Suits.MARK_85, Phase3Suits.MARK_50);
		line("01_line_quarter", 40, Phase3Suits.MARK_46, Phase3Suits.MARK_85, Phase3Suits.MARK_50);
		line("01_line_side", 90, Phase3Suits.MARK_46, Phase3Suits.MARK_85, Phase3Suits.MARK_50);

		housed(null);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(Keys.SLOT_5, 4);
		for (int i = 1; i <= 4; i++) {
			shot("02_forming_" + i);
			ctx.waitTicks(5);
		}
		ctx.waitTicks(20);
		shot("03_front");
		check("it came out of its housing", suited() && test(p -> !SuitCarrierItem.isLoaded(p.getInventory().getItem(5))));
		check("lends health", test(p -> p.getMaxHealth() == 34));
		camera(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("03_back");
		camera(CameraType.THIRD_PERSON_BACK, 180, 40);
		shot("03_back_above");
		// The camera of the game is always in front or behind: only the body turns.
		for (int turned : new int[]{90, 45, 135}) {
			camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
			ctx.runOnClient(mc -> mc.player.setYBodyRot(180 + turned));
			ctx.runOnClient(mc -> mc.player.yBodyRotO = mc.player.yBodyRot);
			shot("03_turned_" + turned);
		}
		server(SuitTraits::toggleHelmet);
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(15);
		shot("03_helmet_open");
		check("not airtight without the helmet", !test(Vacuum::airtight));
		server(SuitTraits::toggleHelmet);
		ctx.waitTicks(15);
		check("airtight with it", test(Vacuum::airtight));
		camera(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(6);
		shot("03_eyes");
		check("its own keys", now(ActionSlot.PRIMARY).equals("energy_bolts") && now(ActionSlot.SECONDARY).equals("energy_blade") && now(ActionSlot.SLOT_6).equals("forearm_shield")
				&& now(ActionSlot.SLOT_7).equals("nano_repair") && now(ActionSlot.SLOT_8).equals("lightning_collector") && now(ActionSlot.ULTIMATE).equals("unibeam"));
		check("flies", test(p -> p.getAbilities().mayfly));
	}

	private void weapons() {
		// Two bolts at once, then the one that gathers.
		target(-8);
		view(CameraType.FIRST_PERSON, 180, 3);
		ready();
		float whole = health(), full = energy();
		// Right after the reactor gave its share: the next one makes up for two bolts.
		afterTheReactor();
		tap(FIRE, 1);
		float after = energy();
		shot("04_bolts_eyes");
		ctx.waitTicks(9);
		float pair = whole - health(), one = sp.getServer().computeOnServer(s -> HeroPowers.damage(s.getPlayerList().getPlayers().getFirst(), IronManAbilities.PATH, 5));
		check("both bolts count (" + pair + " for twice " + one + ")", Math.abs(pair - 2 * one) < 0.1f);
		check("and cost energy (" + (full - after) + ")", after < full);
		rested();
		target(-8);
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		hold(FIRE, 30);
		shot("04_gathering");
		whole = health(); // the pair has long landed
		camera(CameraType.THIRD_PERSON_BACK, 180, 8);
		release(FIRE);
		shot("04_charged");
		ctx.waitTicks(12);
		check("held, a stronger one (" + (whole - health()) + ")", whole - health() > pair * 1.3f);

		// The blade.
		rested();
		target(-2.6);
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		whole = health();
		tap(BLADE, 3);
		check("the blade cuts (" + (whole - health()) + ")", health() < whole - 10);
		clearTargets();
		ctx.waitTicks(8);
		tap(BLADE, 2);
		shot("05_blade");
		ctx.waitTicks(12);
		shot("05_blade_at_rest");
		camera(CameraType.THIRD_PERSON_BACK, 140, 8);
		shot("05_blade_back");
		camera(CameraType.FIRST_PERSON, 180, 5);
		shot("05_blade_eyes");
		check("still lit, on both sides", test(Mark85Weapons::isBladeLit) && ctx.computeOnClient(mc -> Mark85Weapons.isBladeLit(mc.player)));
		ctx.waitTicks(Mark85Weapons.LIT);
		check("then goes out", !test(Mark85Weapons::isBladeLit) && !ctx.computeOnClient(mc -> Mark85Weapons.isBladeLit(mc.player)));

		// The shield.
		rested();
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		hold(SHIELD, 14);
		shot("06_shield");
		check("up", test(EnergyShields::up));
		float front = blow(60.5, -2, 14);
		check("stops a blow from the front (" + front + ")", front == 0);
		float left = sp.getServer().computeOnServer(s -> EnergyShields.left(s.getPlayerList().getPlayers().getFirst()));
		check("which it feels (" + left + ")", left < 0.9f);
		float behind = blow(60.5, 3, 14);
		check("not one in the back (" + behind + ")", behind > 0);
		ctx.waitTicks(2);
		camera(CameraType.THIRD_PERSON_BACK, 150, 8);
		shot("06_shield_back");
		camera(CameraType.FIRST_PERSON, 180, 0);
		shot("06_shield_eyes");
		release(SHIELD);
		ctx.waitTicks(4);
		check("down with the key", !test(EnergyShields::up));
		ctx.waitTicks(80);
		float again = sp.getServer().computeOnServer(s -> EnergyShields.left(s.getPlayerList().getPlayers().getFirst()));
		check("recharges by itself (" + again + ")", again > left);
		server(p -> p.setHealth(p.getMaxHealth()));

		// The unibeam and the repairs, as the others have them.
		rested();
		target(-8);
		whole = health();
		hold(Keys.ULTIMATE, 40);
		release(Keys.ULTIMATE);
		check("unibeam (" + (whole - health()) + ")", health() < whole - 5);
		rested();
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).setDamageValue(300);
		});
		tap(Reserve.key(ctx, REPAIR), 6);
		check("mends itself", test(p -> p.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST)).getDamageValue() < 200));

		// Without the left arm no shield, without the right one no blade.
		rested();
		server(p -> NanoSuit.toggle(p, SuitPart.LEFT_GLOVE.ordinal()));
		check("no shield without the whole left arm", until(40, () -> ActionSlot.keys().stream().noneMatch(key -> now(key).equals("forearm_shield"))));
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("07_without_a_gauntlet");
		ready();
		server(p -> NanoSuit.toggle(p, SuitPart.LEFT_GLOVE.ordinal()));
		ctx.waitTicks(25);
		check("whole again", suited());
	}

	private float beam(String name) {
		rested();
		golem(60.5, -9);
		golem(60.5, -14);
		camera(CameraType.THIRD_PERSON_BACK, 180, 3);
		ready();
		float whole = health();
		hold(COLLECTOR, 21);
		check("nothing yet, " + name, health() == whole);
		shot("08_" + name + "_gathers_back");
		camera(CameraType.THIRD_PERSON_FRONT, 180, 3);
		shot("08_" + name + "_gathers_front");
		ctx.waitTicks(12);
		shot("08_" + name + "_front");
		camera(CameraType.THIRD_PERSON_BACK, 180, 3);
		shot("08_" + name + "_back");
		ctx.waitTicks(16);
		check("it ends by itself, " + name, !channelling());
		release(COLLECTOR);
		return whole - health();
	}

	private void collector() {
		float usual = beam("beam");
		check("through a whole line (" + usual + ")", usual > 110);

		// The sky.
		rested();
		camera(CameraType.THIRD_PERSON_FRONT, 180, 5);
		server(p -> p.setHealth(p.getMaxHealth()));
		float own = ownHealth();
		lightning();
		ctx.waitTicks(4);
		shot("09_struck");
		ctx.waitTicks(26);
		check("lightning does nothing to it (" + (own - ownHealth()) + ")", ownHealth() >= own && test(p -> !p.isOnFire()));
		check("it keeps it, on both sides", overcharged());
		shot("09_overcharged");

		// Let go too early: nothing leaves, nothing is lost.
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		hold(COLLECTOR, 12);
		release(COLLECTOR);
		check("let go too early, it is kept", overcharged());
		camera(CameraType.FIRST_PERSON, 180, 3);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		float strong = beam("struck");
		check("far stronger with lightning in it (" + usual + " then " + strong + ")", strong > usual * 1.5f);
		ctx.waitTicks(4);
		check("and that is spent", !overcharged() && !test(Mark85Weapons::isOvercharged));

		// Through its eyes, and against a wall.
		rested();
		command("fill 58 " + y + " -7 63 " + (y + 4) + " -7 minecraft:oak_planks");
		golem(60.5, -10);
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		float whole = health();
		hold(COLLECTOR, 24);
		shot("10_eyes_gathers");
		ctx.waitTicks(14);
		shot("10_eyes_beam");
		ctx.waitTicks(12);
		release(COLLECTOR);
		check("stops at a wall and breaks nothing", health() == whole && sp.getServer().computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(60, y + 1, -7)).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)));
		command("fill 58 " + y + " -7 63 " + (y + 4) + " -7 minecraft:air");
	}

	/** A reactor with nothing left. */
	private void empty() {
		rested();
		target(-3);
		camera(CameraType.FIRST_PERSON, 180, 3);
		tap(BLADE, 6);
		check("lit", test(Mark85Weapons::isBladeLit));
		for (int i = 0; i < 40 && test(Mark85Weapons::isBladeLit); i++) drained(1); // that is looked at once in a while
		check("the blade goes out with the energy", !test(Mark85Weapons::isBladeLit));
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		float whole = health();
		dry(true);
		for (ActionSlot place : List.of(ActionSlot.PRIMARY, ActionSlot.SECONDARY, SHIELD, COLLECTOR)) {
			KeyMapping key = place.isKey() ? Keys.of(place) : Reserve.key(ctx, place);
			drain();
			ctx.getInput().holdKey(key);
			drained(5);
			check("nothing without energy, " + place, !test(EnergyShields::up) && !channelling() && !test(Mark85Weapons::isBladeLit));
			release(key);
		}
		ctx.waitTicks(10);
		dry(false);
		check("and nobody is hurt", health() == whole);
		rested();
		hold(SHIELD, 8);
		check("up again with energy", test(EnergyShields::up));
		drained(10);
		check("falls when there is none left", !test(EnergyShields::up));
		release(SHIELD);
	}

	/** So long with nothing at all: the reactor goes on giving some back. */
	private void drained(int ticks) {
		for (int i = 0; i < ticks; i++) {
			drain();
			server(Mark85Weapons::update); // before the reactor gives some back: that is enough for the blade
			ctx.waitTicks(1);
		}
	}

	private static volatile boolean dry, listening;

	/** Nothing left whenever a key is heard: on a slow machine, the reactor gives some back before that. */
	private void dry(boolean on) {
		if (!listening) {
			listening = true;
			net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
				if (dry) server.getPlayerList().getPlayers().forEach(Mark85Scenes::drain);
			});
		}
		dry = on;
	}

	private static void drain(ServerPlayer p) {
		p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0));
	}

	private void drain() {
		server(Mark85Scenes::drain);
	}

	/** Another world, then death, shield up and lightning kept. */
	private void gone() {
		rested();
		server(p -> Mark85Weapons.absorbs(p));
		tap(BLADE, 4);
		hold(SHIELD, 6);
		command("execute in minecraft:the_nether run tp @a 60.5 128 0.5 180 0");
		ctx.waitTicks(60);
		check("whole in another world, lightning kept", suited() && test(Mark85Weapons::isOvercharged) && ctx.computeOnClient(mc -> Mark85Weapons.isOvercharged(mc.player)));
		release(SHIELD);
		ctx.waitTicks(8);
		check("the shield did not stay up", !test(EnergyShields::up));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(60);

		command("gamerule keep_inventory true");
		ready();
		tap(BLADE, 4);
		hold(SHIELD, 6);
		server(p -> p.kill(p.level()));
		ctx.waitTicks(5);
		release(SHIELD);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		check("nothing outlives its wearer", test(p -> !EnergyShields.up(p) && !Mark85Weapons.isBladeLit(p) && !Mark85Weapons.isOvercharged(p)) && !channelling());
		check("the suit is there", suited());
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ready();
		server(p -> Mark85Weapons.absorbs(p));
		tap(Keys.SLOT_5, 55);
		check("folded away, whole; the lightning is lost with it", !suited() && test(p -> NanoSuit.worn(p).isEmpty() && SuitCarrierItem.contents(p.getInventory().getItem(5)).size() == 4 && !Mark85Weapons.isOvercharged(p)));
		ctx.waitTicks(60);
		ready();
		tap(Keys.SLOT_5, 45);
		check("and out again", suited());
	}

	/** Out of the Mark 50, on a smithing table. */
	private void made() {
		check("a worn piece of the Mark 50 becomes one of the Mark 85, as worn as it was", test(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack base = new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, piece));
				base.setDamageValue(123);
				var input = new SmithingRecipeInput(new ItemStack(StarkItems.STARK_CIRCUIT), base, new ItemStack(Phase3Items.ENERGY_CONDENSER));
				var recipe = p.level().getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, p.level()).orElse(null);
				if (recipe == null) return false;
				ItemStack made = recipe.value().assemble(input);
				if (!made.is(Phase1Items.piece(Phase3Suits.MARK_85, piece)) || made.getDamageValue() != 123) return false;
			}
			return true;
		}));
		check("the housings do not mix", test(p -> {
			ItemStack other = new ItemStack(Phase3Items.NANO_HOUSING);
			other.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST)))));
			p.getInventory().setItem(8, other);
			boolean refused = !SuitCarrierItem.toggle(p, other) && SuitCarrierItem.isLoaded(other);
			p.getInventory().setItem(8, ItemStack.EMPTY);
			return refused;
		}) && suited());
		server(p -> Mark85Weapons.absorbs(p));
		tap(BLADE, 4);
	}

	private void openedAgain() {
		ctx.waitTicks(20);
		check("worn in the game opened again", suited() && now(ActionSlot.SLOT_8).equals("lightning_collector"));
		check("neither lit nor charged", test(p -> !Mark85Weapons.isBladeLit(p) && !Mark85Weapons.isOvercharged(p) && !EnergyShields.up(p)));
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ready();
		hold(SHIELD, 8);
		check("and it works", test(EnergyShields::up));
		release(SHIELD);
		shot("12_opened_again");
		replaced(ActionSlot.SECONDARY, "weapon is", CameraType.FIRST_PERSON);
	}
}
