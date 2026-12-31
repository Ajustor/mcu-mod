package com.mcumod.gametest;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Vacuum;
import com.mcumod.phases.stark.StarkItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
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
		check("lends health", test(p -> p.getMaxHealth() == 50));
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
		tap(FIRE, 1);
		shot("04_bolts_eyes");
		ctx.waitTicks(9);
		float pair = whole - health(), one = sp.getServer().computeOnServer(s -> HeroPowers.damage(s.getPlayerList().getPlayers().getFirst(), IronManAbilities.PATH, 5));
		check("both bolts count (" + pair + " for twice " + one + ")", Math.abs(pair - 2 * one) < 0.1f);
		check("and cost energy (" + (full - energy()) + ")", energy() < full - 10);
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
		check("no shield without the whole left arm", until(40, () -> now(SHIELD).isEmpty() && ActionSlot.keys().stream().noneMatch(key -> now(key).equals("forearm_shield"))));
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
		for (ActionSlot place : List.of(ActionSlot.PRIMARY, ActionSlot.SECONDARY, SHIELD, COLLECTOR)) {
			KeyMapping key = place.isKey() ? Keys.of(place) : Reserve.key(ctx, place);
			drain();
			ctx.getInput().holdKey(key);
			drained(5);
			check("nothing without energy, " + place, !test(EnergyShields::up) && !channelling() && !test(Mark85Weapons::isBladeLit));
			release(key);
		}
		ctx.waitTicks(10);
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
			ctx.waitTicks(1);
		}
	}

	private void drain() {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0)));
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
