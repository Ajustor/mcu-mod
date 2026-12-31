package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.SuitLimbs;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.IronSpider;
import com.mcumod.phases.phase3.ability.Mark45Weapons;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.SpiderGadgets;
import com.mcumod.phases.phase3.ability.WaspAbilities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector4f;

/**
 * What one sees of one's own weapons: which arms are on the screen while each of them fires, and that what is fired starts on the very spot
 * where the weapon is drawn, with any field of view, main hand or thing in the hands.
 */
final class FirstPersonScenes extends HeroScenes {

	private static final int NOBODY = 0, RIGHT = 1, LEFT = 2, BOTH = 3;
	/** How long anything may take to come up, to fire or to go down again: only ever a limit. */
	private static final int LONG = 80;

	private FirstPersonScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	/** {@code MCU_PART}: hands, body, nano, others, settings, early, middle, late, or films with MCU_GIF=1. All but the films without it. */
	static void play(ClientGameTestContext ctx) {
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			FirstPersonScenes scenes = new FirstPersonScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			scenes.view(CameraType.FIRST_PERSON, 180, 2);
			if (part.isEmpty() || part.equals("hands")) scenes.hands();
			if (part.isEmpty() || part.equals("body")) scenes.body();
			if (part.isEmpty() || part.equals("nano")) scenes.nano();
			if (part.isEmpty() || part.equals("others")) scenes.others();
			if (part.isEmpty() || part.equals("settings")) scenes.settings();
			if (part.isEmpty() || part.equals("early")) scenes.pictures(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_V, Phase1Suits.MARK_VI);
			if (part.isEmpty() || part.equals("middle")) scenes.pictures(Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase3Suits.MARK_39);
			if (part.isEmpty() || part.equals("late")) scenes.pictures(Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER, Phase3Suits.MARK_45, Phase3Suits.MARK_46, Phase3Suits.MARK_47);
			if (part.equals("films")) scenes.films();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void become(String path) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, path);
			if (path.equals(IronManAbilities.PATH)) {
				HeroPowers.addXp(p, path, 1_000_000);
				p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(Artillery.GUNNER)));
			}
			maxOut(p, path);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
		});
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			p.setAttached(McuAttachments.SUIT_LOCK, suit.isStationOnly() ? new SuitLock(0b1111) : SuitLock.NONE);
			for (SuitPiece piece : suit.pieces()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
		});
		check(suit.id() + " is on, and shut", soon(LONG * 2, () -> ctx.computeOnClient(mc -> mc.player.getItemBySlot(EquipmentSlot.CHEST).getItem() == Phase1Items.piece(suit, SuitPiece.CHEST).asItem()
				&& BodyAnim.plates(mc.player, 0f) == null && BodyAnim.frame(mc.player, 0f).closed(SuitPart.TORSO) >= 1f)));
	}

	/** Out of its housing, as in the game. */
	private void housed(SuitDefinition suit, Item housing) {
		become(IronManAbilities.PATH);
		soon(LONG, () -> ctx.computeOnClient(mc -> NanoSuit.suit(mc.player) == null)); // the one before is off, or its parts would count
		server(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
			ItemStack stack = new ItemStack(housing);
			stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			p.getInventory().setItem(5, stack);
		});
		rest();
		ctx.getInput().pressKey(Keys.of(ActionSlot.SLOT_5));
		// It has to be seen spreading first: on the tick it comes, its parts still count from the last time.
		check(suit.id() + " is out", soon(LONG * 3, () -> covered(suit) == 1) && soon(LONG, () -> covered(suit) == 2)
				&& soon(LONG, () -> test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(NanoSuit.NANITES))));
	}

	/** 0 without it, 1 while it spreads, 2 once it is all there. */
	private int covered(SuitDefinition suit) {
		return ctx.computeOnClient(mc -> {
			if (NanoSuit.suit(mc.player) != suit) return 0;
			for (SuitPart part : SuitPart.values()) if (BodyAnim.nano(mc.player, part, 0f) < 1f) return 1;
			return 2;
		});
	}

	/** The key that does it; one is given to it if none does. */
	private KeyMapping key(AbilityId ability) {
		ActionSlot slot = slot(ability);
		if (slot == null) {
			server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.UTILITY, ability.toString())));
			soon(LONG, () -> slot(ability) != null);
			slot = slot(ability);
		}
		check("a key for " + ability.path(), slot != null);
		return Keys.of(slot == null ? ActionSlot.UTILITY : slot);
	}

	private ActionSlot slot(AbilityId ability) {
		return sp.getServer().computeOnServer(s -> slot(s, ability));
	}

	private static ActionSlot slot(MinecraftServer server, AbilityId ability) {
		PlayerCaster caster = new PlayerCaster(server.getPlayerList().getPlayers().getFirst());
		for (ActionSlot slot : ActionSlot.keys()) if (McuCore.INPUT_ROUTER.resolve(caster, slot).filter(g -> g.ability().equals(ability)).isPresent()) return slot;
		return null;
	}

	/** Seen by this game too. */
	private void enemy() {
		enemy(-8);
	}

	private void enemy(double z) {
		target(z);
		int who = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> e.isAlive()).getFirst().getId());
		check("there is somebody to aim at", soon(LONG, () -> ctx.computeOnClient(mc -> mc.level.getEntity(who) != null)));
	}

	private int raised() {
		return ctx.computeOnClient(mc -> (OwnWeapons.raised(1, 1f) > 0f ? RIGHT : 0) | (OwnWeapons.raised(-1, 1f) > 0f ? LEFT : 0));
	}

	private int drawn() {
		return ctx.computeOnClient(mc -> (OwnWeapons.isDrawn(1) ? RIGHT : 0) | (OwnWeapons.isDrawn(-1) ? LEFT : 0));
	}

	private void rest() {
		ctx.waitTicks(1); // a key that was just let go is heard: pressed again in the same tick, it would be refused
		soon(LONG * 2, () -> !channelling());
		clearTargets();
		command("tp @a 60.5 " + y + " 0.5 180 2"); // some of them throw one about
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			fill(p);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(NanoSuit.NANITES, 100));
			p.setHealth(p.getMaxHealth());
			p.getItemBySlot(EquipmentSlot.CHEST).remove(Phase1Items.SPENT_LASERS); // those of the Mark VI fire once, and are looked at twice
		});
	}

	/**
	 * Where the world shows what leaves that weapon, next to where the hands show the weapon.
	 *
	 * @return how far apart, in halves of the height of the screen; more than any screen when there is nothing
	 */
	private double apart(Mount mount) {
		return ctx.computeOnClient(mc -> {
			Vector2f held = OwnWeapons.screen(mount);
			OwnWeapons.Seen seen = OwnWeapons.seen(mount, 0.1f, true);
			if (held == null || seen == null) return 100.0;
			return (double) held.distance(onScreen(mc, seen.at()));
		});
	}

	private boolean inSight(Mount mount) {
		return ctx.computeOnClient(mc -> {
			Vector2f at = OwnWeapons.screen(mount);
			return at != null && Math.abs(at.y) < 1.1 && Math.abs(at.x) < 1.1 * mc.getWindow().getWidth() / mc.getWindow().getHeight() && at.length() > 0.3;
		});
	}

	/**
	 * Fires it, and looks at what is on the screen meanwhile.
	 *
	 * @param holds whether the key is held until all of it was seen
	 * @param arms  those that come up
	 * @param from  the weapons something must be seen leaving
	 */
	private void fires(String name, AbilityId ability, boolean holds, int arms, Mount... from) {
		rest();
		KeyMapping key = key(ability);
		boolean tool = ability.path().startsWith("nano_") || ability.equals(Mark85Weapons.BLADE);
		check(name + ": nothing before it", tool || soon(LONG * 2, () -> raised() == NOBODY));
		enemy();
		Set<Mount> left = EnumSet.noneOf(Mount.class);
		int[] up = {0, 0};
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		if (!holds) ctx.getInput().releaseKey(key);
		boolean all = soon(LONG, () -> {
			up[0] |= raised();
			up[1] |= drawn();
			for (Mount mount : from) if (ctx.computeOnClient(mc -> BeamRenderer.leaves(mount))) left.add(mount);
			boolean seen = (up[1] & arms) == arms && left.size() == from.length && made(ability);
			return seen && (arms == NOBODY || ctx.computeOnClient(mc -> OwnWeapons.raised((arms & RIGHT) != 0 ? 1 : -1, 1f) >= 1f));
		});
		shot("fp_" + name);
		if (!all) McuMod.LOGGER.info("[check] note {}: started {}, made {}, channel {}, again {}", name, started(ability), made(ability), channelling(),
				sp.getServer().computeOnServer(s -> McuCore.PIPELINE.castSlot(new ServerPlayerCaster(s.getPlayerList().getPlayers().getFirst()), slot(s, ability))));
		check(name + ": the arms that fire are drawn, no other comes up (" + up[0] + ", drawn " + up[1] + ", for " + arms + ")", (up[1] & arms) == arms && up[0] == arms);
		check(name + ": it leaves " + left + " of " + List.of(from), all && left.size() == from.length);
		for (Mount mount : from) {
			if (mount != Mount.CHEST) check(name + ": " + mount + " is in sight and off the crosshair", inSight(mount));
			double apart = apart(mount);
			check(name + ": what leaves " + mount + " starts where it is (" + apart + ")", apart < 0.03);
		}
		if (holds) ctx.getInput().releaseKey(key);
		if (!tool) check(name + ": then they go", soon(LONG * 2, () -> raised() == NOBODY));
	}

	/** What flies by itself: on its first ticks it is seen nearer to the weapon it left than it is: the one on its own side, for the other may be up before it. */
	private void flies(String name, AbilityId ability, Mount... from) {
		rest();
		KeyMapping key = key(ability);
		enemy();
		boolean[] seen = {false, true};
		List<String> notes = new ArrayList<>();
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(key);
		soon(LONG, () -> {
			ctx.runOnClient(mc -> {
				for (Mount mount : from) if (OwnWeapons.screen(mount) == null) return; // that arm is only on the next frame
				for (var entity : mc.level.entitiesForRendering()) {
					if (!(entity instanceof Projectile shot) || shot.getOwner() != mc.player || shot.tickCount > 4) continue;
					Vec3 stray = OwnWeapons.stray(shot, 0f);
					if (stray.length() < 0.02) continue;
					boolean left = shot.position().subtract(mc.player.getEyePosition()).dot(Vec3.directionFromRotation(0f, mc.player.getYRot() + 90f)) < 0;
					Mount own = from[0];
					for (Mount mount : from) if (mount.side < 0 == left) own = mount;
					Vector2f held = OwnWeapons.screen(own);
					double is = held.distance(onScreen(mc, shot.position())), looks = held.distance(onScreen(mc, shot.position().add(stray)));
					if (looks > is + 0.02) {
						var camera = mc.gameRenderer.mainCamera();
						notes.add(own + ", " + shot.getType().toShortString() + " on tick " + shot.tickCount + ": " + looks + " instead of " + is + ", at " + shot.position() + " going " + shot.getDeltaMovement() + ", stray " + stray
								+ ", eyes " + mc.player.getEyePosition() + " moving " + mc.player.getDeltaMovement() + " looking " + mc.player.getYRot() + " " + mc.player.getXRot()
								+ ", camera " + camera.position() + " " + camera.yRot() + " " + camera.xRot() + " " + camera.getFov() + ", arms " + OwnWeapons.raised(1, 0f) + " " + OwnWeapons.raised(-1, 0f)
								+ ", " + mc.player.getPose() + (mc.player.onGround() ? "" : " in the air") + ", clock " + mc.level.getGameTime());
					}
					seen[0] = true;
					seen[1] &= looks <= is + 0.02;
				}
			});
			return seen[0];
		});
		if (!seen[0] || !seen[1]) McuMod.LOGGER.info("[check] note {}: {}", name, notes);
		check(name + ": what flies is seen leaving the weapon", seen[0] && seen[1]);
	}

	/** In halves of the height of the screen, from its middle. */
	private static Vector2f onScreen(Minecraft mc, Vec3 place) {
		var camera = mc.gameRenderer.mainCamera();
		Vec3 away = place.subtract(camera.position());
		Vector4f at = camera.getViewRotationProjectionMatrix(new Matrix4f()).transform(new Vector4f((float) away.x, (float) away.y, (float) away.z, 1f));
		return new Vector2f(at.x / at.w * mc.getWindow().getWidth() / mc.getWindow().getHeight(), at.y / at.w);
	}

	// ------------------------------------------------------------------------------------------------ every weapon of every suit

	/** What is not a weapon: a helmet that opens or looks through walls, a suit called or sent for, a leap. */
	private static final Set<AbilityId> TOOLS = Set.of(IronManAbilities.ROCKET_JUMP, SuitWeapons.OPEN_HELMET, Phase2SuitWeapons.INFRARED, Phase2SuitWeapons.REMOTE, Phase2SuitWeapons.SPARE_MODULE,
			Phase3SuitWeapons.ANALYSIS);
	private static final Set<AbilityId> FROM_BOTH = Set.of(Hulkbuster.JACKHAMMER, Phase2SuitWeapons.SLEEPING_GAS, Mark45Weapons.BEAM);
	private static final Set<AbilityId> FROM_THE_BODY = Set.of(IronManAbilities.UNIBEAM, IronManAbilities.MISSILES, SuitWeapons.SHOULDER_GUNS, SuitWeapons.FLARES, SuitWeapons.SIDE_THRUSTERS,
			SuitWeapons.FLANK_REPULSORS, Phase2SuitWeapons.SHOULDER_MUNITIONS, Mark45Weapons.DARTS);

	/** One picture of each, whichever the main hand is, and the arms that are up on it. */
	private void pictures(SuitDefinition... suits) {
		become(IronManAbilities.PATH);
		for (SuitDefinition suit : suits) {
			wear(suit);
			for (HumanoidArm main : HumanoidArm.values()) {
				options(70, main, true);
				for (AbilityId ability : suit.abilities().values()) if (!TOOLS.contains(ability)) picture(suit.id() + "_" + ability.path() + (main == HumanoidArm.LEFT ? "_left" : "_right"), ability);
			}
		}
		options(70, HumanoidArm.RIGHT, true);
	}

	private void picture(String name, AbilityId ability) {
		int arms = FROM_BOTH.contains(ability) ? BOTH : FROM_THE_BODY.contains(ability) ? NOBODY : RIGHT;
		rest();
		check(name + ": nothing before it", soon(LONG * 2, () -> raised() == NOBODY));
		KeyMapping key = key(ability);
		enemy(ability.equals(Hulkbuster.GRIP) ? -3 : -8);
		ctx.getInput().holdKey(key);
		List<String> ticks = new ArrayList<>();
		boolean[] began = {false};
		boolean fired = soon(LONG, () -> {
			ticks.add(state(ability, key));
			began[0] |= started(ability); // some of them are ready again before the arm is seen on a slow line
			return began[0] && drawnAll(arms);
		});
		shot("fp_" + name);
		int up = raised();
		if (!fired || up != arms) McuMod.LOGGER.info("[check] note {}, tick by tick: {}", name, String.join("; ", ticks));
		check(name + ": it fires, from the arms that do (" + up + " for " + arms + ")", fired && up == arms);
		ctx.getInput().releaseKey(key);
		soon(LONG, () -> !channelling());
	}

	/** What decides whether it leaves, on both sides, for the log. */
	private String state(AbilityId ability, KeyMapping key) {
		return sp.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			long now = p.level().getGameTime();
			return now + " rests " + p.getAttachedOrElse(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY).remaining(ability.toString(), now) + ", holds " + p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability()
					+ ", " + p.getAttachedOrCreate(McuAttachments.RESOURCES) + ", life " + p.getHealth() + ", chest " + p.getItemBySlot(EquipmentSlot.CHEST).getItem();
		}) + " / " + ctx.computeOnClient(mc -> mc.level.getGameTime() + " arms " + OwnWeapons.raised(1, 1f) + " " + OwnWeapons.raised(-1, 1f) + ", on the frame " + OwnWeapons.isDrawn(1) + " " + OwnWeapons.isDrawn(-1)
				+ ", key " + key.isDown() + (mc.gui.screen() == null ? "" : ", " + mc.gui.screen().getClass().getSimpleName()));
	}

	/** Whether what is made for it is there, all of it; most need nothing. */
	private boolean made(AbilityId ability) {
		if (ability.equals(Mark45Weapons.BEAM)) return health() < 100; // both palms gather before it leaves
		if (ability.equals(Mark85Weapons.BLADE)) return ctx.computeOnClient(mc -> SuitLimbs.extract(mc.player, 0f) instanceof SuitLimbs.Frame limbs && limbs.blade() >= 1f);
		if (ability.equals(Mark85Weapons.SHIELD)) {
			return ctx.computeOnClient(mc -> mc.player.getAttached(EnergyShields.SHIELD) instanceof EnergyShield shield && shield.raised() && mc.level.getGameTime() - shield.since() >= EnergyShield.UNFOLDS);
		}
		for (NanoSuit.Weapon weapon : NanoSuit.Weapon.values()) {
			if (weapon.id.equals(ability)) return ctx.computeOnClient(mc -> BodyAnim.tool(mc.player, 0f) instanceof BodyAnim.Tool tool && tool.weapon() == weapon && tool.grown() >= 1f);
		}
		return true;
	}

	private boolean started(AbilityId ability) {
		return test(p -> !p.getAttachedOrElse(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY).isReady(ability.toString(), p.level().getGameTime())
				|| p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ability.toString()));
	}

	/** All the way up. */
	private boolean drawnAll(int arms) {
		return ctx.computeOnClient(mc -> ((arms & RIGHT) == 0 || OwnWeapons.isDrawn(1) && OwnWeapons.raised(1, 1f) >= 1f) && ((arms & LEFT) == 0 || OwnWeapons.isDrawn(-1) && OwnWeapons.raised(-1, 1f) >= 1f));
	}

	// ------------------------------------------------------------------------------------------------ by hand

	private void hands() {
		check("every weapon of every suit is settled", known());
		become(IronManAbilities.PATH);
		wear(Phase1Suits.MARK_I);
		fires("mark1_flamethrower", IronManAbilities.FLAMETHROWER, true, RIGHT);
		fires("mark1_rocket", SuitWeapons.SCRAP_ROCKET, false, RIGHT);
		wear(Phase1Suits.MARK_III);
		fires("mark3_repulsor", IronManAbilities.REPULSOR, false, RIGHT, Mount.RIGHT_HAND);
		fires("mark3_wrist_missile", SuitWeapons.WRIST_MISSILE, false, RIGHT);
		flies("mark3_wrist_missile", SuitWeapons.WRIST_MISSILE, Mount.RIGHT_HAND);
		leaps();
		wear(Phase1Suits.MARK_VI);
		fires("mark6_grenades", SuitWeapons.GRENADES, false, RIGHT);
		fires("mark6_wrist_lasers", SuitWeapons.WRIST_LASERS, false, RIGHT, Mount.RIGHT_HAND);
		wear(Phase1Suits.MARK_VII);
		fires("mark7_hand_lasers", SuitWeapons.HAND_LASERS, false, RIGHT, Mount.RIGHT_HAND);
		wear(Phase2Suits.MARK_43);
		fires("mark43_bunker_buster", Phase2SuitWeapons.BUNKER_BUSTER, false, RIGHT);
		wear(Phase3Suits.MARK_45);
		fires("mark45_beam", Mark45Weapons.BEAM, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);

		// It hurts the same, seen from anywhere; and nothing of this is there from outside.
		wear(Phase1Suits.MARK_III);
		float own = repulsor();
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		float outside = repulsor();
		check("as strong from both views (" + own + ", " + outside + ")", own > 0 && Math.abs(own - outside) < 0.01f);
		check("in third person it leaves the hand the others see", ctx.computeOnClient(mc -> {
			Vec3 usual = new Vec3(1, 2, 3);
			return OwnWeapons.from(mc.player, Mount.RIGHT_HAND, usual) == usual && OwnWeapons.seen(Mount.RIGHT_HAND, 0.1f, true) == null && OwnWeapons.screen(Mount.RIGHT_SHOULDER) == null;
		}));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** The server sets the clock of the world right every second: an arm that is up for a shot stays there, whichever way it leaps. */
	private void leaps() {
		for (int leap : new int[]{-6, 40}) {
			rest();
			soon(LONG * 2, () -> raised() == NOBODY);
			ctx.getInput().pressKey(key(IronManAbilities.REPULSOR));
			check("an arm comes up", soon(LONG, () -> drawnAll(RIGHT)));
			ctx.runOnClient(mc -> mc.level.setTimeFromServer(mc.level.getGameTime() + leap));
			ctx.waitTicks(3);
			check("and stays up when the clock leaps by " + leap, drawnAll(RIGHT));
		}
	}

	private boolean known() {
		List<SuitDefinition> suits = new ArrayList<>(List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_V, Phase1Suits.MARK_VI,
				Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER));
		suits.addAll(Phase3Suits.ALL);
		boolean all = true;
		for (SuitDefinition suit : suits) for (AbilityId ability : suit.abilities().values()) {
			if (OwnWeapons.knows(ability)) continue;
			McuMod.LOGGER.info("[note] {} of {} is not settled", ability, suit.id());
			all = false;
		}
		return all;
	}

	private float repulsor() {
		rest();
		enemy();
		float whole = health();
		ctx.getInput().pressKey(key(IronManAbilities.REPULSOR));
		soon(LONG, () -> health() < whole);
		return whole - health();
	}

	// ------------------------------------------------------------------------------------------------ from the body

	private void body() {
		become(IronManAbilities.PATH);
		wear(Phase1Suits.MARK_III);
		fires("mark3_shoulder_guns", SuitWeapons.SHOULDER_GUNS, true, NOBODY, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		fires("mark3_unibeam", IronManAbilities.UNIBEAM, true, NOBODY, Mount.CHEST);
		wear(Phase2Suits.MARK_43);
		fires("mark43_shoulder_munitions", Phase2SuitWeapons.SHOULDER_MUNITIONS, false, NOBODY, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		wear(Phase3Suits.MARK_45);
		fires("mark45_darts", Mark45Weapons.DARTS, false, NOBODY, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		flies("mark45_darts", Mark45Weapons.DARTS, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		wear(Phase1Suits.MARK_VII);
		flies("mark7_missiles", IronManAbilities.MISSILES, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		fires("mark7_barrage", Artillery.BARRAGE, true, NOBODY, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		fires("mark7_salvo", Artillery.SALVO, false, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER, Mount.CHEST);
	}

	// ------------------------------------------------------------------------------------------------ nanites

	private void weapon(NanoSuit.Weapon weapon) {
		server(p -> p.setAttached(McuAttachments.NANO_WEAPON, weapon.ordinal()));
		soon(LONG, () -> slot(weapon.id) != null);
	}

	private void nano() {
		housed(Phase3Suits.MARK_50, Phase3Items.NANO_HOUSING);
		for (NanoSuit.Weapon weapon : NanoSuit.Weapon.values()) {
			weapon(weapon);
			String name = "mark50_" + weapon.name().toLowerCase(java.util.Locale.ROOT);
			switch (weapon) {
				case CANNON, CLAMPS -> fires(name, weapon.id, false, RIGHT, Mount.RIGHT_HAND);
				case SENTRIES -> fires(name, weapon.id, false, RIGHT, Mount.SENTRY_1, Mount.SENTRY_2, Mount.SENTRY_3, Mount.SENTRY_4);
				default -> fires(name, weapon.id, weapon == NanoSuit.Weapon.SHIELD, RIGHT);
			}
		}
		// Another suit while that weapon is still out: it has no such thing to draw.
		wear(Phase3Suits.MARK_85);
		check("a Mark 85 right after the sentries of the Mark 50", ctx.computeOnClient(mc -> NanoSuit.suit(mc.player)) == Phase3Suits.MARK_85);
		housed(Phase3Suits.MARK_85, Phase3Items.MARK_85_HOUSING);
		fires("mark85_bolts", Mark85Weapons.BOLTS, false, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);
		fires("mark85_gathering", Mark85Weapons.BOLTS, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND, Mount.BETWEEN);
		flies("mark85_bolts", Mark85Weapons.BOLTS, Mount.RIGHT_HAND, Mount.LEFT_HAND);
		burst();
		fires("mark85_shield", Mark85Weapons.SHIELD, true, LEFT);
		fires("mark85_collector", Mark85Weapons.COLLECTOR, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND, Mount.CHEST);
		fires("mark85_blade", Mark85Weapons.BLADE, false, RIGHT);
	}

	/** Gathered between the palms, then let go. */
	private void burst() {
		rest();
		soon(LONG, () -> raised() == NOBODY);
		KeyMapping key = key(Mark85Weapons.BOLTS);
		enemy();
		ctx.getInput().holdKey(key);
		check("it is gathered", soon(LONG, () -> test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE) instanceof ChannelState held && held.isActive() && p.level().getGameTime() - held.start() >= Mark85Weapons.CHARGED + 2)));
		float whole = health();
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(1);
		shot("fp_mark85_burst");
		check("mark85_burst: from both, and it lands", raised() == BOTH && soon(LONG, () -> health() < whole));
	}

	// ------------------------------------------------------------------------------------------------ the other suits

	private void others() {
		become(IronManAbilities.PATH);
		wear(Phase2Suits.HULKBUSTER);
		fires("hulkbuster_jackhammer", Hulkbuster.JACKHAMMER, true, BOTH);
		fires("hulkbuster_gas", Phase2SuitWeapons.SLEEPING_GAS, false, BOTH);

		become(SpiderAbilities.PATH);
		wear(Phase3Suits.IRON_SPIDER);
		fires("iron_spider_web", SpiderAbilities.SHOT, false, RIGHT, Mount.RIGHT_HAND);
		fires("iron_spider_pull", SpiderAbilities.PULL, false, RIGHT, Mount.RIGHT_HAND);
		for (SpiderGadgets.Gadget gadget : List.of(SpiderGadgets.Gadget.ELECTRIC_WEB, SpiderGadgets.Gadget.WEB_GRENADE)) {
			server(p -> p.setAttached(McuAttachments.SPIDER_GADGET, gadget.ordinal()));
			soon(LONG, () -> slot(gadget.id) != null);
			fires("iron_spider_" + gadget.id.path(), gadget.id, false, RIGHT);
		}
		swing();
		fires("iron_spider_strike", IronSpider.LEGS, false, NOBODY);
		rest();
		KeyMapping legs = key(IronSpider.LEGS);
		ctx.getInput().holdKey(legs);
		// The tip of the lower right one, once on the left.
		check("the legs cross to guard", soon(LONG, () -> ctx.computeOnClient(mc -> IronSpider.guards(mc.player) && SuitLimbs.extract(mc.player, 1f) instanceof SuitLimbs.Frame limbs && limbs.legs()[9] > 6.5f)));
		shot("fp_iron_spider_guard");
		ctx.getInput().releaseKey(legs);

		become(AntAbilities.PATH);
		wear(Phase3Suits.WASP);
		fires("wasp_sting", WaspAbilities.STING, false, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);
		become(PantherAbilities.PATH);
		wear(Phase3Suits.BLACK_PANTHER);
		fires("panther_claws", PantherAbilities.CLAWS, false, BOTH);
	}

	/** From a beam overhead. */
	private void swing() {
		String beam = " 56 " + (y + 14) + " -14 65 " + (y + 16) + " -8 ";
		command("fill" + beam + "minecraft:stone");
		rest();
		soon(LONG * 2, () -> raised() == NOBODY);
		KeyMapping key = key(SpiderAbilities.SWING);
		ctx.runOnClient(mc -> mc.player.setXRot(-50));
		ctx.waitTicks(2); // told to the server
		ctx.getInput().holdKey(key);
		check("iron_spider_swing: hangs from the arm that is seen", soon(LONG, () -> test(p -> p.getAttached(McuAttachments.WEB_LINE) != null) && drawnAll(RIGHT)) && raised() == RIGHT);
		shot("fp_iron_spider_swing");
		ctx.getInput().releaseKey(key);
		check("and lets go", soon(LONG, () -> !channelling()));
		command("fill" + beam + "minecraft:air");
	}

	// ------------------------------------------------------------------------------------------------ whatever one's settings are

	private void options(int fov, HumanoidArm main, boolean bob) {
		ctx.runOnClient(mc -> {
			mc.options.fov().set(fov);
			mc.options.bobView().set(bob);
			mc.options.mainHand().set(main);
			mc.options.broadcastOptions();
		});
		check("the main hand is the " + main, soon(LONG, () -> test(p -> p.getMainArm() == main) && ctx.computeOnClient(mc -> mc.player.getMainArm() == main)));
		check("the field of view is there", soon(LONG, () -> ctx.computeOnClient(mc -> {
			// A suit makes one faster, which widens it: that much belongs to it.
			float wide = fov * mc.player.getFieldOfViewModifier(true, mc.options.fovEffectScale().get().floatValue());
			return Math.abs(mc.gameRenderer.mainCamera().getFov() - wide) < 0.1f;
		})));
	}

	private void holding(Item main, Item off) {
		server(p -> {
			p.setItemSlot(EquipmentSlot.MAINHAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
			p.setItemSlot(EquipmentSlot.OFFHAND, off == null ? ItemStack.EMPTY : new ItemStack(off));
		});
		soon(LONG, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().isEmpty() == (main == null) && mc.player.getOffhandItem().isEmpty() == (off == null)));
		check("what is held is up", soon(LONG, () -> ctx.computeOnClient(mc -> {
			var hands = mc.gameRenderer.gameRenderState().levelRenderState.playerRenderState.firstPersonHandsAndItems;
			return hands.mainHandItem.isEmpty() == (main == null) && hands.offHandItem.isEmpty() == (off == null) && hands.mainHandHeight >= 1f && (off == null || hands.offHandHeight >= 1f);
		})));
	}

	private void settings() {
		become(IronManAbilities.PATH);
		wear(Phase3Suits.MARK_45);
		for (int fov : new int[]{30, 110}) for (HumanoidArm main : HumanoidArm.values()) {
			options(fov, main, true);
			String name = "_fov" + fov + (main == HumanoidArm.LEFT ? "_left" : "_right");
			fires("repulsor" + name, IronManAbilities.REPULSOR, false, RIGHT, Mount.RIGHT_HAND);
			fires("beam" + name, Mark45Weapons.BEAM, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);
			fires("darts" + name, Mark45Weapons.DARTS, false, NOBODY, Mount.RIGHT_SHOULDER, Mount.LEFT_SHOULDER);
		}
		for (HumanoidArm main : HumanoidArm.values()) {
			options(70, main, false);
			String name = main == HumanoidArm.LEFT ? "_left" : "_right";
			holding(Items.DIAMOND_SWORD, null);
			fires("sword" + name, IronManAbilities.REPULSOR, false, RIGHT, Mount.RIGHT_HAND);
			holding(null, Items.TORCH);
			fires("torch" + name, Mark45Weapons.BEAM, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);
			holding(Items.DIAMOND_SWORD, Items.SHIELD);
			fires("sword_and_shield" + name, Mark45Weapons.BEAM, true, BOTH, Mount.RIGHT_HAND, Mount.LEFT_HAND);
			check("both are held again", soon(LONG, () -> raised() == NOBODY));
			shot("fp_sword_and_shield" + name + "_after");
		}
		holding(null, null);
		clock();
		options(70, HumanoidArm.RIGHT, true);
	}

	/** After a moment without a word from the server, the clock of the world leaps to where it should be: what leaves the hands still does. */
	private void clock() {
		rest();
		KeyMapping key = key(Mark45Weapons.BEAM);
		ctx.getInput().holdKey(key);
		check("both arms are up", soon(LONG, () -> (drawn() & BOTH) == BOTH && ctx.computeOnClient(mc -> OwnWeapons.screen(Mount.RIGHT_HAND) != null)));
		check("the clock is set right: the hands are still where they were", ctx.computeOnClient(mc -> {
			Vector2f before = OwnWeapons.screen(Mount.RIGHT_HAND);
			long time = mc.level.getGameTime();
			mc.level.setTimeFromServer(time + 6);
			Vector2f after = OwnWeapons.screen(Mount.RIGHT_HAND);
			mc.level.setTimeFromServer(time);
			return before != null && after != null && before.distance(after) < 0.001f;
		}));
		ctx.getInput().releaseKey(key);
		check("and they go", soon(LONG * 2, () -> raised() == NOBODY));
	}

	// ------------------------------------------------------------------------------------------------ films

	private Film film(String name) {
		rest();
		soon(LONG * 2, () -> raised() == NOBODY);
		for (int i = -1; i <= 1; i++) golem(60.5 + 2.5 * i, -9);
		ctx.waitTicks(3);
		return Film.start(ctx, name).roll(6);
	}

	/** One press after the other, or a single long one. {@code MCU_FILM}: only that one. */
	private void film(String name, AbilityId ability, int times, int held, int between) {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (!only.isEmpty() && !only.equals(name)) return;
		KeyMapping key = key(ability);
		Film film = film(name);
		for (int i = 0; i < times; i++) {
			server(p -> {
				p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
				fill(p);
			});
			ctx.getInput().holdKey(key);
			film.roll(held);
			ctx.getInput().releaseKey(key);
			film.roll(between);
		}
		film.stop();
	}

	private void films() {
		become(IronManAbilities.PATH);
		wear(Phase1Suits.MARK_VII);
		film("salvo", Artillery.SALVO, 1, 1, 150);
		film("barrage", Artillery.BARRAGE, 1, 30, 30);
		wear(Phase3Suits.MARK_45);
		film("both_repulsors", Mark45Weapons.BEAM, 1, 50, 16);
		film("darts", Mark45Weapons.DARTS, 1, 1, 30);
		wear(Phase1Suits.MARK_III);
		film("shoulder_guns", SuitWeapons.SHOULDER_GUNS, 1, 40, 12);
		holding(Items.DIAMOND_SWORD, null);
		film("sword_lowered", IronManAbilities.REPULSOR, 2, 1, 26);
		holding(null, null);

		housed(Phase3Suits.MARK_50, Phase3Items.NANO_HOUSING);
		for (NanoSuit.Weapon weapon : NanoSuit.Weapon.values()) {
			weapon(weapon);
			film("nano_" + weapon.name().toLowerCase(java.util.Locale.ROOT), weapon.id, 1, weapon == NanoSuit.Weapon.SHIELD ? 30 : 1, 44);
		}
		housed(Phase3Suits.MARK_85, Phase3Items.MARK_85_HOUSING);
		film("bolts", Mark85Weapons.BOLTS, 3, 1, 12);
		become(SpiderAbilities.PATH);
		wear(Phase3Suits.IRON_SPIDER);
		film("spider_legs", IronSpider.LEGS, 1, 1, 30);
	}
}
