package com.mcumod.gametest;

import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.SkillActionPayload;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.phases.RenounceRules.Obstacle;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.loki.LokiModule;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.octopus.ArmsLift;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.entity.WebTrap;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.skull.SkullModule;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.Loki;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Giving a power up: by the mouse, refused when it has to be, what stays, what ends; then each of the twelve again, by the means there are in the game. */
final class RenounceScenes extends HydraFights {

	private RenounceScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, RenounceScenes::new, RenounceScenes::all, RenounceScenes::openedAgain);
	}

	private void all() {
		question();
		refusals();
		ongoing();
		owned();
		oneByOne();
		hammer();
		pictures();
		beforeLeaving();
	}

	// ------------------------------------------------------------------------------------------------ means

	private boolean has(String path) {
		return test(p -> HeroPowers.has(p, path));
	}

	private HeroProgress progress() {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()));
	}

	/** Nothing left of anybody. */
	private void clean() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.GEAR, GearContents.EMPTY);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			p.setAttached(McuAttachments.STORY, StoryProgress.NEW);
			p.setAttached(McuAttachments.PYM_SIZE, PymSize.NORMAL);
			p.removeAttached(McuAttachments.HAMMER_LAID_DOWN);
			p.removeAttached(McuAttachments.HAD_REACTOR);
			p.removeAttached(McuAttachments.FIGHTING);
			p.removeAllEffects();
		});
		command("kill @e[type=!player]");
		view(CameraType.FIRST_PERSON, 180, 5);
	}

	private void screen(String path) {
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((SkillScreen) mc.gui.screen()).select(path));
		ctx.waitTicks(2);
	}

	private void closed() {
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	private String asked() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof SkillScreen skills ? skills.asked() : "no screen");
	}

	private String refusal() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof SkillScreen skills && skills.refusal() != null ? skills.refusal().getString() : "");
	}

	private String said(Obstacle why) {
		return ctx.computeOnClient(mc -> Component.translatable(why.key()).getString());
	}

	private void ask() {
		click(SkillScreen::centreOfRenounce, InputConstants.MOUSE_BUTTON_LEFT);
	}

	/** Once it answers. */
	private void confirm() {
		// The question lasts a second of the clock, whatever the pace of the game.
		ctx.waitFor(mc -> mc.gui.screen() instanceof SkillScreen skills && skills.isAnswerable(), 6000);
		click(SkillScreen::centreOfConfirm, InputConstants.MOUSE_BUTTON_LEFT);
	}

	/** By the mouse, from beginning to end. */
	private boolean renounce(String path) {
		screen(path);
		ask();
		confirm();
		boolean gone = within(40, p -> !HeroPowers.has(p, path));
		closed();
		return gone;
	}

	/** Several looks of whatever could bring it back by itself. */
	private boolean stays(String path) {
		return !within(45, p -> HeroPowers.has(p, path));
	}

	/** Out of the inventory, where it has to be, and into the hand. */
	private boolean take(Item item) {
		boolean there = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack stack = p.getInventory().getItem(i);
				if (!stack.is(item)) continue;
				p.getInventory().setItem(i, ItemStack.EMPTY);
				p.getInventory().setSelectedSlot(0);
				ItemStack held = p.getMainHandItem();
				p.setItemInHand(InteractionHand.MAIN_HAND, stack);
				if (!held.isEmpty()) p.getInventory().setItem(i, held);
				return true;
			}
			return false;
		});
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(4);
		return there;
	}

	private void give(Item item) {
		server(p -> p.getInventory().add(new ItemStack(item)));
	}

	/** Right click, for as long as a drink takes when there is one. */
	private void use(boolean drinks) {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(drinks ? 45 : 2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ the question

	private void question() {
		clean();
		server(p -> {
			StartingPower.give(p, IronManAbilities.PATH);
			StartingPower.give(p, SpiderAbilities.PATH);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.PALLADIUM.ordinal());
			maxOut(p, IronManAbilities.PATH);
			maxOut(p, SpiderAbilities.PATH);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "mcu:unibeam"));
		});
		HeroProgress before = progress();
		screen(IronManAbilities.PATH);
		ask();
		check("it is asked first", IronManAbilities.PATH.equals(asked()) && has(IronManAbilities.PATH));
		ctx.runOnClient(mc -> {
			SkillScreen skills = (SkillScreen) mc.gui.screen();
			int[] at = skills.centreOfConfirm();
			for (int i = 0; i < 2; i++) skills.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(at[0], at[1], new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), i > 0);
		});
		check("a double click does nothing", !within(10, p -> !HeroPowers.has(p, IronManAbilities.PATH)) && IronManAbilities.PATH.equals(asked()));
		tap(InputConstants.KEY_RETURN, 2);
		check("the key of whoever is in a hurry says no", asked() == null && has(IronManAbilities.PATH));
		ask();
		tap(InputConstants.KEY_ESCAPE, 2);
		check("so does Escape, and the screen stays", asked() == null && has(IronManAbilities.PATH));
		ask();
		click(SkillScreen::centreOfCancel, InputConstants.MOUSE_BUTTON_LEFT);
		check("so does the first button", asked() == null && has(IronManAbilities.PATH));
		ask();
		confirm();
		check("then the power goes", within(40, p -> !HeroPowers.has(p, IronManAbilities.PATH)));
		check("the reactor is in the inventory", within(10, p -> p.getInventory().countItem(Phase1Items.ARC_REACTOR) == 1));
		check("all that was learnt is kept, keys and all", progress().equals(before));
		check("the other power stays", has(SpiderAbilities.PATH));
		check("the screen shows what is left", ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).paths().stream().map(HeroPath::id).toList()).equals(List.of(SpiderAbilities.PATH)) && asked() == null);
		ask();
		confirm();
		check("and the last one", within(40, p -> !HeroPowers.has(p, SpiderAbilities.PATH)));
		ctx.waitTicks(4); // on purpose: a picture
		check("an ordinary human again", ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).paths().isEmpty()));
		shot("a_human");
		closed();
		// A game that was changed asks for a power it has not got.
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new SkillActionPayload(SkillActionPayload.RENOUNCE, ThorAbilities.PATH, 0)));
		check("asked for nothing, nothing happens", !within(10, p -> !HeroPowers.profile(p).paths().isEmpty() || p.hasAttached(McuAttachments.HAMMER_LAID_DOWN)));

		server(p -> {
			p.getInventory().clearContent();
			for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
			HeroPowers.grantPath(p, IronManAbilities.PATH);
		});
		command("mcu renounce iron_man @p");
		check("without any room, the reactor is at their feet", within(20, p -> !HeroPowers.has(p, IronManAbilities.PATH)
				&& p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(Phase1Items.ARC_REACTOR) && e.distanceTo(p) < 4).size() == 1));
	}

	// ------------------------------------------------------------------------------------------------ not now

	private void refusals() {
		clean();
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			var husk = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND);
			husk.setNoAi(true);
			husk.snapTo(60.5, y, -2.5);
			p.level().addFreshEntity(husk);
			p.hurtServer(p.level(), p.damageSources().mobAttack(husk), 1);
		});
		screen(IronManAbilities.PATH);
		ask();
		confirm();
		check("not in a fight, and it says why: " + refusal(), soon(40, () -> refusal().equals(said(Obstacle.FIGHTING))) && has(IronManAbilities.PATH));
		shot("b_fight");
		confirm();
		check("asked again, the same answer", soon(40, () -> refusal().equals(said(Obstacle.FIGHTING))) && has(IronManAbilities.PATH));
		closed();
		command("kill @e[type=!player]");
		server(p -> p.removeAttached(McuAttachments.FIGHTING));

		server(p -> dress(p, Phase1Suits.MARK_III));
		refused("in a suit that runs on it", IronManAbilities.PATH, Obstacle.SUIT);
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			var pig = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
			pig.setNoAi(true);
			pig.snapTo(60.5, y, 0.5);
			p.level().addFreshEntity(pig);
			p.startRiding(pig, true, false);
		});
		refused("riding", IronManAbilities.PATH, Obstacle.RIDING);
		server(net.minecraft.world.entity.Entity::stopRiding);
		command("kill @e[type=!player]");
		server(p -> p.setNoGravity(true));
		command("tp @a 60.5 " + (y + 6) + " 0.5");
		refused("in the air", IronManAbilities.PATH, Obstacle.AIR);
		server(p -> p.setNoGravity(false));

		clean();
		server(p -> {
			HeroPowers.grantPath(p, MysticAbilities.PATH);
			maxOut(p, MysticAbilities.PATH);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "mcu:astral_form"));
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		refill();
		// On their feet again after the test before, and their own game knowing what that key does.
		soon(100, () -> test(ServerPlayer::onGround) && ctx.computeOnClient(mc -> mc.player.onGround()
) && does(ActionSlot.PRIMARY, "astral_form"));
		// One key goes out and comes back: never pressed again before it is known which it did. And whoever kills a body kills its owner.
		out(true);
		refused("out of their body", MysticAbilities.PATH, Obstacle.ASTRAL);
		out(false);
		check("back in it, they may", within(40, p -> !Astral.is(p) && Renunciation.refusal(p, MysticAbilities.PATH) == null));
	}

	private void out(boolean out) {
		for (int i = 0; i < 4 && test(Astral::is) != out; i++) {
			tap(Keys.PRIMARY, 3);
			within(40, p -> Astral.is(p) == out);
		}
	}

	private void refused(String how, String path, Obstacle why) {
		check("not " + how, within(40, p -> {
			Component said = Renunciation.refusal(p, path);
			return said != null && said.equals(Component.translatable(why.key()));
		}));
	}

	// ------------------------------------------------------------------------------------------------ what was going on

	private void ongoing() {
		clean();
		server(p -> {
			HeroPowers.grantPath(p, HulkAbilities.PATH);
			maxOut(p, HulkAbilities.PATH);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withTransformed(true));
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(HulkAbilities.RAGE, true).with(HulkAbilities.RAGE, 100f));
		});
		check("the Hulk is there", within(60, p -> HulkAbilities.isHulk(p) && p.getScale() > 1.3f));
		check("the Hulk goes", renounce(HulkAbilities.PATH));
		check("calmed, of an ordinary size, without his rage", within(60, p -> !HeroPowers.profile(p).transformed() && p.getScale() < 1.01f && !p.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(HulkAbilities.RAGE)));

		clean();
		server(p -> {
			StartingPower.give(p, AntAbilities.PATH);
			maxOut(p, AntAbilities.PATH);
			p.setAttached(McuAttachments.PYM_SIZE, PymSize.SMALL);
		});
		check("Ant-Man is small", within(60, p -> p.getScale() < 0.3f));
		check("Ant-Man goes", renounce(AntAbilities.PATH));
		check("of an ordinary size", within(60, p -> p.getScale() > 0.99f && PymSize.of(p) == PymSize.NORMAL));
		check("his chestplate is in the inventory, nothing else is", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && p.getInventory().contains(AntAbilities::isPym) && !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty()));

		server(p -> {
			p.getInventory().clearContent();
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			HeroPowers.grantPath(p, AntAbilities.PATH);
			p.setAttached(McuAttachments.UNDER_SUIT, GearContents.EMPTY.with(SuitPiece.CHEST.ordinal(), new ItemStack(Phase1Items.piece(Phase3Suits.ANT_MAN, SuitPiece.CHEST))));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, SuitPiece.CHEST)));
			Renunciation.renounce(p, AntAbilities.PATH);
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		});
		check("nor does the one under a suit come back when that is off", stays(AntAbilities.PATH) && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && p.getInventory().contains(AntAbilities::isPym)));

		clean();
		server(p -> {
			StartingPower.give(p, Octopus.PATH);
			ItemStack arms = Gear.get(p, GearSlot.BACK);
			com.mcumod.phases.octopus.OctopusCharge.set(arms, com.mcumod.phases.octopus.OctopusCharge.CAPACITY);
			Gear.set(p, GearSlot.BACK, arms);
			maxOut(p, Octopus.PATH);
		});
		within(60, Octopus::isReady);
		tap(Reserve.key(ctx, ActionSlot.UTILITY), 4);
		check("carried by the arms", within(60, p -> ArmsLift.isLifted(p) && !p.onGround()));
		refused("up there", Octopus.PATH, Obstacle.AIR);
		ctx.waitTicks(20); // on purpose: the key rests for eight
		tap(Reserve.key(ctx, ActionSlot.UTILITY), 4);
		check("put down", within(100, p -> !ArmsLift.isLifted(p) && p.onGround()));
		check("Octopus goes", renounce(Octopus.PATH));
		check("the arms are off his back, in the inventory, and still charged", within(20, p -> !OctopusArms.wears(p) && Gear.get(p, GearSlot.BACK).isEmpty()
				&& p.getInventory().contains(s -> s.is(OctopusItems.ARMS) && com.mcumod.phases.octopus.OctopusCharge.get(s) > 0)));

		clean();
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(p.level(), Phase2Suits.MARK_43, piece, 180_000));
			SuitSentry.stand(p.level(), p.getUUID(), pieces, new net.minecraft.world.phys.Vec3(64.5, y, 0.5), 180, SuitTask.guard(new net.minecraft.world.phys.Vec3(64.5, y, 0.5)));
		});
		ctx.waitTicks(4);
		server(p -> SuitOrders.give(p.level(), p.getUUID(), p.position(), Phase2Suits.MARK_43, SuitTask.Kind.FOLLOW, p));
		check("a suit follows him, as ordered", within(60, p -> ordered(p) == 1));
		check("Iron Man goes", renounce(IronManAbilities.PATH));
		check("and the suit has no more orders", within(60, p -> ordered(p) == 0 && !p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).isEmpty()));

		clean();
		server(p -> {
			HeroPowers.grantPath(p, AgentAbilities.PATH);
			p.setAttached(McuAttachments.STEALTH, true);
			com.mcumod.phases.phase2.entity.ShieldTurret.set(p.level(), p);
		});
		check("an agent out of sight, his turret out", within(20, p -> AgentAbilities.isHidden(p) && !p.level().getEntities(Phase2Entities.SHIELD_TURRET, e -> true).isEmpty()));
		check("the agent goes", renounce(AgentAbilities.PATH));
		check("seen, without a turret", within(5, p -> !AgentAbilities.isHidden(p) && p.level().getEntities(Phase2Entities.SHIELD_TURRET, e -> !e.isRemoved()).isEmpty()));
	}

	/** What looks by itself for the power it comes from: traps, guards and prey. */
	private void owned() {
		clean();
		server(p -> {
			HeroPowers.grantPath(p, SpiderAbilities.PATH);
			maxOut(p, SpiderAbilities.PATH);
			p.getInventory().add(new ItemStack(Phase3Items.WEB_SHOOTERS));
			knows(p, SpiderTactics.TRAP.path());
			for (int x : new int[]{58, 63}) for (int up = 0; up < 3; up++) for (int z = -5; z < -1; z++) p.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y + up, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		});
		view(CameraType.FIRST_PERSON, 180, 25);
		server(p -> {
			WebTrap trap = WebTrap.between(p, p.level());
			if (trap != null) p.level().addFreshEntity(trap);
		});
		ctx.waitTicks(10); // on purpose: it has to stay while they are Spider-Man
		check("a web across the way", test(p -> !p.level().getEntities(Phase3Entities.WEB_TRAP, e -> !e.isRemoved()).isEmpty()));
		check("Spider-Man goes, his web with him", renounce(SpiderAbilities.PATH) && within(10, p -> p.level().getEntities(Phase3Entities.WEB_TRAP, e -> !e.isRemoved()).isEmpty()));
		server(p -> {
			for (int x : new int[]{58, 63}) for (int up = 0; up < 3; up++) for (int z = -5; z < -1; z++) p.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y + up, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		});

		clean();
		server(p -> {
			HeroPowers.grantPath(p, PantherAbilities.PATH);
			knows(p, PantherTactics.ROYAL_GUARD.path());
			knows(p, PantherTactics.HUNT.path());
			dress(p, Phase3Suits.BLACK_PANTHER);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(PantherAbilities.KINETIC, true).with(PantherAbilities.KINETIC, 80f));
			Wakandan.called(p.level(), p, 2000);
			var husk = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND);
			husk.setNoAi(true);
			husk.snapTo(60.5, y, -7.5);
			p.level().addFreshEntity(husk);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "mcu:" + PantherTactics.HUNT.path()));
		});
		refill();
		view(CameraType.FIRST_PERSON, 180, 0);
		soon(100, () -> does(ActionSlot.PRIMARY, PantherTactics.HUNT.path()));
		tap(Keys.PRIMARY, 3);
		check("two guards, and a prey", within(20, p -> guards(p) == 2 && p.hasAttached(McuAttachments.PREY)));
		command("kill @e[type=minecraft:husk]");
		server(p -> p.removeAttached(McuAttachments.FIGHTING));
		check("Black Panther goes, his guards with him", renounce(PantherAbilities.PATH) && within(40, p -> guards(p) == 0));
		check("nobody to hunt any more, and nothing left in the suit", within(20, p -> !p.hasAttached(McuAttachments.PREY) && !p.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(PantherAbilities.KINETIC)));
	}

	/** Whatever it takes to learn it: here both ways of a path at once. */
	private static void knows(ServerPlayer p, String skill) {
		HeroProgress before = HeroPowers.progress(p);
		java.util.Map<String, Integer> ranks = new java.util.HashMap<>(before.ranks());
		ranks.put(skill, 1);
		p.setAttached(McuAttachments.HERO_PROGRESS, new HeroProgress(before.xp(), ranks, before.loadout(), before.known(), before.serum()));
	}

	private static long guards(ServerPlayer p) {
		return p.level().getEntities(WakandaEntities.SPEAR_GUARD, e -> !e.isRemoved()).size() + p.level().getEntities(WakandaEntities.SHIELD_GUARD, e -> !e.isRemoved()).size();
	}

	/** Their own game knows that this key does that. */
	private boolean does(ActionSlot slot, String ability) {
		return ctx.computeOnClient(mc -> com.mcumod.client.hud.HeroHud.shown(mc.player).getOrDefault(slot, com.mcumod.core.abilities.AbilityId.mcu("none")).path().equals(ability));
	}

	private static long ordered(ServerPlayer p) {
		return p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved() && e.task().isOrdered()).size();
	}

	// ------------------------------------------------------------------------------------------------ each of the twelve

	private void oneByOne() {
		again(IronManAbilities.PATH, () -> {
			boolean there = take(Phase1Items.ARC_REACTOR);
			use(false);
			return there;
		});
		again(SoldierAbilities.PATH, () -> {
			give(Phase1Items.SUPER_SOLDIER_SERUM);
			boolean there = take(Phase1Items.SUPER_SOLDIER_SERUM);
			use(true);
			return there && test(p -> HeroPowers.has(p, Serum.ERSKINE));
		});
		redSkull();
		again(ThorAbilities.PATH, () -> {
			boolean there = take(Phase1Items.MJOLNIR);
			use(false);
			return there;
		});
		again(HulkAbilities.PATH, () -> {
			give(Phase1Items.GAMMA_SERUM);
			boolean there = take(Phase1Items.GAMMA_SERUM);
			use(true);
			return there;
		});
		again(MysticAbilities.PATH, () -> {
			boolean there = take(Phase2Items.SLING_RING);
			use(false);
			return there;
		});
		again(AgentAbilities.PATH, () -> {
			boolean there = take(Phase2Items.SHIELD_BADGE);
			use(false);
			return there;
		});
		again(PantherAbilities.PATH, () -> {
			give(Phase3Items.HEART_SHAPED_ELIXIR);
			boolean there = take(Phase3Items.HEART_SHAPED_ELIXIR);
			use(true);
			return there;
		});
		again(SpiderAbilities.PATH, () -> {
			give(Phase3Items.SPIDER_JAR);
			boolean there = take(Phase3Items.SPIDER_JAR);
			use(false);
			return there;
		});
		again(AntAbilities.PATH, () -> {
			boolean there = take(Phase1Items.piece(Phase3Suits.ANT_MAN, SuitPiece.CHEST));
			use(false); // the game puts on what is used
			return there && test(p -> AntAbilities.pym(p));
		});
		again(Octopus.PATH, () -> {
			boolean there = take(OctopusItems.ARMS);
			server(p -> { // as the panel of the hero equipment does
				Gear.set(p, GearSlot.BACK, p.getMainHandItem().copy());
				p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			});
			return there;
		});
		loki();
	}

	private void falls(net.minecraft.world.entity.Mob boss, ServerPlayer p) {
		boss.snapTo(60.5, y, -6.5, 0, 0);
		p.level().addFreshEntity(boss);
		boss.die(p.damageSources().playerAttack(p));
	}

	/** With everything of it, given up, away for as long as nothing is done, and back whole. */
	private void again(String path, java.util.function.BooleanSupplier means) {
		clean();
		server(p -> {
			StartingPower.give(p, path);
			maxOut(p, path);
		});
		ctx.waitTicks(25); // on purpose: worn for a while, so that all that looks at it from time to time has seen it
		HeroProgress had = progress();
		int points = had.points(path);
		boolean gone = has(path) && test(p -> {
			if (Renunciation.refusal(p, path) != null) return false;
			Renunciation.renounce(p, path);
			return !HeroPowers.has(p, path);
		});
		boolean kept = test(p -> StartingPower.needs(path).stream().allMatch(item -> p.getInventory().contains(s -> s.is(item.getItem())) || Gear.wears(p, item.getItem())
				|| java.util.Arrays.stream(EquipmentSlot.values()).anyMatch(slot -> p.getItemBySlot(slot).is(item.getItem()))));
		check(path + ": given up, nothing of theirs is lost, and it does not come back by itself", gone && kept && stays(path));
		boolean done = means.getAsBoolean();
		check(path + ": back by its own means, level " + had.level(path) + ", " + had.ranks().size() + " skills, " + points + " points", done && within(40, p -> HeroPowers.has(p, path)) && progress().equals(had));
	}

	private boolean grimoire() {
		server(p -> falls(new Loki(StoryEntities.LOKI, p.level()), p));
		boolean there = within(40, p -> p.getInventory().countItem(LokiModule.GRIMOIRE) == 1) && take(LokiModule.GRIMOIRE);
		use(false);
		return there && within(40, p -> HeroPowers.has(p, LokiPath.PATH));
	}

	/** Beaten a first time, read, given up, then beaten again as in another tower. */
	private void loki() {
		clean();
		check("Loki leaves his grimoire, and it is read", grimoire());
		server(p -> maxOut(p, LokiPath.PATH));
		HeroProgress had = progress();
		check("Loki goes, by the mouse, and does not come back by himself", renounce(LokiPath.PATH) && stays(LokiPath.PATH) && test(p -> p.getInventory().countItem(LokiModule.GRIMOIRE) == 0));
		check("loki: beaten again, he leaves another, with " + had.ranks().size() + " skills", grimoire() && progress().equals(had));
	}

	/** His own story: the serum is only had once, unless its power was given up. */
	private void redSkull() {
		clean();
		server(p -> falls(new RedSkull(StoryEntities.RED_SKULL, p.level()), p));
		check("Red Skull leaves a serum", within(40, p -> p.getInventory().countItem(SkullModule.FLAWED_SERUM) == 1));
		take(SkullModule.FLAWED_SERUM);
		use(true);
		server(p -> maxOut(p, Serum.PATH));
		HeroProgress had = progress();
		server(p -> falls(new RedSkull(StoryEntities.RED_SKULL, p.level()), p));
		check("beaten again, he leaves none", !within(20, p -> p.getInventory().countItem(SkullModule.FLAWED_SERUM) > 0));
		check("Red Skull goes, by the mouse", test(p -> HeroPowers.has(p, Serum.FLAWED)) && renounce(Serum.PATH) && stays(Serum.PATH));
		check("no longer a red face", within(20, p -> !p.hasAttached(com.mcumod.phases.skull.SkullAttachments.FACE)));
		server(p -> falls(new RedSkull(StoryEntities.RED_SKULL, p.level()), p));
		check("beaten again, he leaves another", within(40, p -> p.getInventory().countItem(SkullModule.FLAWED_SERUM) == 1));
		server(p -> falls(new RedSkull(StoryEntities.RED_SKULL, p.level()), p));
		check("only one", !within(20, p -> p.getInventory().countItem(SkullModule.FLAWED_SERUM) > 1));
		take(SkullModule.FLAWED_SERUM);
		use(true);
		check("red_skull: back by its own means, with " + had.ranks().size() + " skills", within(40, p -> HeroPowers.has(p, Serum.FLAWED)) && progress().equals(had));
	}

	// ------------------------------------------------------------------------------------------------ the hammer, which is only carried

	private void hammer() {
		clean();
		server(p -> {
			StartingPower.give(p, ThorAbilities.PATH);
			HeroPowers.grantPath(p, AgentAbilities.PATH);
		});
		check("Thor cannot be Iron Man", test(p -> HeroPowers.refuses(p, IronManAbilities.PATH)));
		check("Thor goes, the agent stays", renounce(ThorAbilities.PATH) && has(AgentAbilities.PATH));
		check("the hammer stays with them, and gives nothing", stays(ThorAbilities.PATH) && test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1));
		check("now they can", test(p -> !HeroPowers.refuses(p, IronManAbilities.PATH)));
		command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
		check("nor in another world", within(60, p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER) && stays(ThorAbilities.PATH) && test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		within(60, p -> p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD);
		command("gamerule keep_inventory true");
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		soon(40, () -> ctx.computeOnClient(mc -> mc.player.isDeadOrDying()));
		ctx.runOnClient(mc -> mc.player.respawn());
		check("nor after death", within(100, LivingEntity::isAlive) && stays(ThorAbilities.PATH) && test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1));
		ctx.setScreen(() -> null);
		command("gamerule keep_inventory false");
		view(CameraType.FIRST_PERSON, 180, 40);
		server(p -> {
			p.getInventory().clearContent();
			p.spawnAtLocation(p.level(), new ItemStack(Phase1Items.MJOLNIR));
		});
		check("one that lies there gives nothing", within(20, p -> !p.level().getEntities(com.mcumod.phases.phase1.entity.Phase1Entities.RESTING_MJOLNIR, e -> true).isEmpty()) && stays(ThorAbilities.PATH));
		server(p -> p.level().getEntities(com.mcumod.phases.phase1.entity.Phase1Entities.RESTING_MJOLNIR, e -> true).getFirst().interact(p, InteractionHand.MAIN_HAND, p.position()));
		check("lifted off the ground, it does", within(20, p -> HeroPowers.has(p, ThorAbilities.PATH) && !p.hasAttached(McuAttachments.HAMMER_LAID_DOWN)));
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	private void size(int width, int height) {
		ctx.getInput().resizeWindow(width, height);
		ctx.waitTicks(4);
	}

	private void pictures() {
		for (String code : new String[]{"fr_fr", "en_us"}) {
			language(code);
			for (HeroPath hero : heroes()) {
				clean();
				server(p -> {
					if (hero == HeroPath.RED_SKULL) HeroPowers.inject(p, Serum.FLAWED);
					else {
						if (hero.id().equals(ThorAbilities.PATH)) p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.withValor(100));
						HeroPowers.grantPath(p, hero.id());
					}
				});
				String path = hero == HeroPath.RED_SKULL ? Serum.PATH : hero.id();
				within(20, p -> HeroPowers.has(p, path));
				ctx.waitTicks(4); // on purpose: their own game is told
				for (boolean small : new boolean[]{false, true}) {
					size(small ? 640 : 1920, small ? 480 : 1080); // 320 by 240 for the smallest
					screen(path);
					String name = code + (small ? "_small_" : "_") + hero.id();
					if (Set.of(IronManAbilities.PATH, Octopus.PATH).contains(hero.id())) {
						hover(SkillScreen::centreOfRenounce);
						shot("p_button_" + name);
					}
					ask();
					ctx.waitFor(mc -> ((SkillScreen) mc.gui.screen()).isAnswerable(), 6000);
					hover(SkillScreen::centreOfCancel);
					shot("p_" + name);
					if (small && Set.of(ThorAbilities.PATH, "red_skull").contains(hero.id())) { // the longest answers there are, where there is the least room
						server(p -> {
							var husk = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND);
							p.hurtServer(p.level(), p.damageSources().mobAttack(husk), 1);
						});
						confirm();
						check("refused, in the smallest window: " + hero.id() + " " + code, soon(40, () -> refusal().equals(said(Obstacle.FIGHTING))));
						shot("p_refused_" + name);
					}
					closed();
				}
			}
			size(1920, 1080);
		}
	}

	private static List<HeroPath> heroes() {
		List<HeroPath> all = new ArrayList<>(HeroPath.all());
		all.add(HeroPath.RED_SKULL);
		return all;
	}

	// ------------------------------------------------------------------------------------------------ the game opened again

	/** Four that things they still have would give, two that stories would. */
	private void beforeLeaving() {
		clean();
		server(p -> {
			for (String path : List.of(ThorAbilities.PATH, AntAbilities.PATH, Octopus.PATH, AgentAbilities.PATH)) StartingPower.give(p, path);
			HeroPowers.inject(p, Serum.FLAWED);
			HeroPowers.grantPath(p, LokiPath.PATH);
			p.setAttached(McuAttachments.STORY, StoryProgress.NEW.add("defeat:mcu:red_skull", 1).given("mcu:flawed_serum").add("defeat:mcu:loki", 1));
			for (String path : Set.copyOf(HeroPowers.profile(p).paths())) Renunciation.renounce(p, path);
		});
		check("six powers at once, all given up", test(p -> HeroPowers.profile(p).paths().isEmpty()));
	}

	private void openedAgain() {
		check("saved: none of them comes back by itself", !within(60, p -> !HeroPowers.profile(p).paths().isEmpty()));
		check("nor is a serum or a book given to whoever only comes back", test(p -> !p.getInventory().contains(s -> s.is(SkullModule.FLAWED_SERUM) || s.is(LokiModule.GRIMOIRE))));
		check("what they had is still there", test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1 && p.getInventory().contains(AntAbilities::isPym) && p.getInventory().countItem(OctopusItems.ARMS) == 1 && p.getInventory().countItem(Phase2Items.SHIELD_BADGE) == 1));
		view(CameraType.FIRST_PERSON, 180, 5);
		take(Phase1Items.MJOLNIR);
		use(false);
		check("the hammer used again, Thor is back", within(20, p -> HeroPowers.has(p, ThorAbilities.PATH)));
	}
}
