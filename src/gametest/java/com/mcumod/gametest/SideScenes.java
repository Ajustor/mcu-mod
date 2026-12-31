package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.entity.ShieldTurret;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Allegiance;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.NickFury;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.SkullRules;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.Illusion;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.Hud;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The sides: joining one, who shoots at whom then, in a base of either, with somebody of the other there too. The second player is {@link Doll}. */
final class SideScenes extends HydraFights {

	private static final int LAWN = 100, OUTPOST = 200, SHIELD = 300, FORTRESS = 400;
	private static final AABB EVERYWHERE = new AABB(-1000, -100, -1000, 1000, 400, 1000);

	private SideScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (Played.part("").equals("betrayal")) ErrandScenes.play(ctx, "betrayal");
		else twice(ctx, SideScenes::new, SideScenes::all, SideScenes::again);
	}

	private void all() {
		command("gamerule immediate_respawn true");
		joining();
		outpost();
		helpers();
		agents();
		skull();
		grudgePasses();
		i("hydra");
		i("trust 7");
	}

	// ------------------------------------------------------------------------------------------------ tools

	private static final String ME = "@a[name=!" + Doll.NAME + ",limit=1]";

	private void i(String command) {
		command("execute as " + ME + " run mcu side " + command);
	}

	private void doll(String command) {
		command("execute as " + Doll.NAME + " run mcu side " + command);
	}

	private void move(String who, double x, double y, double z) {
		command("tp " + who + " " + x + " " + y + " " + z);
		ctx.waitTicks(3);
	}

	/** Away from everything, unharmed. */
	private void aside(String who) {
		move(who, 0.5, high, 0.5);
	}

	private static List<Mob> troops(ServerPlayer p) {
		List<Mob> all = new ArrayList<>(p.level().getEntitiesOfClass(HydraAgent.class, EVERYWHERE, LivingEntity::isAlive));
		all.addAll(p.level().getEntitiesOfClass(ShieldAgent.class, EVERYWHERE, LivingEntity::isAlive));
		all.addAll(p.level().getEntitiesOfClass(RedSkull.class, EVERYWHERE, LivingEntity::isAlive));
		return all;
	}

	/** How many are after that one. */
	private static long hunters(ServerPlayer p) {
		return troops(p).stream().filter(m -> m.getTarget() == p).count();
	}

	/** Never in all that time: said of whoever is me. */
	private boolean never(int ticks, Predicate<ServerPlayer> what) {
		return !within(ticks, what);
	}

	private String told() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component said ? said.getString() : "";
			} catch (ReflectiveOperationException e) {
				return e.toString();
			}
		});
	}

	private void whole() {
		server(p -> p.setHealth(p.getMaxHealth()));
		command("effect give " + Doll.NAME + " minecraft:resistance infinite 4 true");
	}

	/** One alone, who does nothing unless told so. */
	private void summon(EntityType<?> type, double x, double z, boolean thinks) {
		command("summon " + BuiltInRegistries.ENTITY_TYPE.getKey(type) + " " + x + " " + high + " " + z + (thinks ? "" : " {NoAI:1b}"));
		ctx.waitTicks(3);
	}

	/** As if that many ticks had gone by. */
	private void later(int ticks) {
		sp.getServer().runOnServer(s -> ((ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + ticks));
	}

	private void sweep() {
		command("kill @e[type=!minecraft:player]");
		ctx.waitTicks(2);
	}

	/** Their own hands on one of those soldiers, at full strength. */
	private void strike(EntityType<? extends LivingEntity> type) {
		ctx.waitTicks(14);
		server(p -> all(p.level(), type).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).ifPresent(p::attack));
		ctx.waitTicks(1);
	}

	private float hurt(EntityType<? extends LivingEntity> type) {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(type, LivingEntity::isAlive).stream().mapToDouble(e -> e.getMaxHealth() - e.getHealth()).sum());
	}

	// ------------------------------------------------------------------------------------------------ joining

	private void joining() {
		ground(0, 0, 20);
		put(0.5, high, 0.5);
		check("on nobody's side at first", test(p -> Sides.of(p).equals(Allegiance.NONE)));
		i("trust 3");
		check("nobody to trust them", test(p -> Sides.of(p).equals(Allegiance.NONE)));
		check("they may join one at once", test(p -> Sides.join(p, Side.SHIELD) == null && Sides.side(p) == Side.SHIELD));
		check("the client knows", until(100, () -> ctx.computeOnClient(mc -> Sides.side(mc.player) == Side.SHIELD)));
		server(p -> Sides.trust(p, 5));
		check("but not another the same day", test(p -> "message.mcu.side.too_soon".equals(Sides.join(p, Side.HYDRA)) && Sides.side(p) == Side.SHIELD && Sides.of(p).trust() == 5));
		check("nor the same twice", test(p -> "message.mcu.side.already".equals(Sides.join(p, Side.SHIELD))));
		later(23900);
		check("not before a whole day", test(p -> "message.mcu.side.too_soon".equals(Sides.join(p, Side.HYDRA))));
		later(100);
		check("then they may, and what the first thought of them is lost", test(p -> Sides.join(p, Side.HYDRA) == null && Sides.side(p) == Side.HYDRA && Sides.of(p).trust() == 0));
		i("shield");
		i("hydra");
		check("an operator may whatever the day", test(p -> Sides.of(p).equals(new Allegiance(Side.HYDRA, 0, Allegiance.NEVER))));
		i("trust 3");
		check("and gives trust", test(p -> Sides.of(p).trust() == 3));
		command("kill " + ME);
		check("death takes nothing of it", until(100, () -> test(p -> p.isAlive() && Sides.side(p) == Side.HYDRA && Sides.of(p).trust() == 3) && ctx.computeOnClient(mc -> mc.player != null && mc.player.isAlive() && Sides.of(mc.player).trust() == 3)));
		server(p -> Sides.trust(p, -3));
		check("nothing left, still one of them", test(p -> Sides.side(p) == Side.HYDRA && Sides.of(p).trust() == 0));
		server(p -> Sides.trust(p, -1));
		check("below zero they are cast out", test(p -> Sides.side(p) == Side.FREE));
		check("and told (" + told() + ")", until(100, () -> told().contains("casts you out")));

		// Two players: not before, whoever dies is the last of the list from then on.
		sp.getServer().runOnServer(Doll::join);
		check("strangers are friends", test(p -> dollIs(p, d -> !Sides.areFoes(p, d) && Combat.isFriend(p, d))));
		i("hydra");
		check("one of HYDRA and nobody's too", test(p -> dollIs(p, d -> !Sides.areFoes(p, d) && Combat.isFriend(p, d) && Combat.isFriend(d, p))));
		doll("shield");
		check("one of each are not", test(p -> dollIs(p, d -> Sides.areFoes(p, d) && Sides.areFoes(d, p) && !Combat.isFriend(p, d) && !Combat.isFriend(d, p))));
		check("each client knows the side of the others", until(100, () -> ctx.computeOnClient(mc -> mc.level.players().stream().anyMatch(o -> o != mc.player && Sides.side(o) == Side.SHIELD && Sides.areFoes(mc.player, o)))));
		check("they may hurt each other", test(p -> dollIs(p, d -> Combat.canHit(p, d))));
		command("gamerule pvp false");
		check("but not where players may not", test(p -> dollIs(p, d -> !Combat.canHit(p, d) && !Combat.canHit(d, p))));
		command("gamerule pvp true");
		doll("hydra");
		check("two of the same are friends", test(p -> dollIs(p, d -> !Sides.areFoes(p, d) && Combat.isFriend(p, d))));
		doll("free");
		i("free");
		check("an operator puts it all back", test(p -> Sides.of(p).equals(Allegiance.NONE)));
	}

	private static boolean dollIs(ServerPlayer p, Predicate<ServerPlayer> what) {
		return what.test(p.level().getServer().getPlayerList().getPlayerByName(Doll.NAME));
	}

	// ------------------------------------------------------------------------------------------------ in a base of HYDRA

	private boolean silent() {
		return test(p -> p.level().getBlockState(new BlockPos(OUTPOST, high, 0).offset(Post.HYDRA_OUTPOST.at)).getValue(TransmitterBlock.SILENT));
	}

	/** Not with the mouse: they walk about in front of it. */
	private void radio() {
		BlockPos radio = new BlockPos(OUTPOST, high, 0).offset(Post.HYDRA_OUTPOST.at);
		server(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(radio), Direction.SOUTH, radio, false)));
		ctx.waitTicks(3);
	}

	private void outpost() {
		build("hydra_outpost", OUTPOST);
		aside(Doll.NAME);
		server(this::reset);
		i("hydra");
		i("trust 5");
		move(ME, OUTPOST + 0.5, high, 34.5);
		command("gamemode survival @a");
		whole();
		check("a base is manned for one of its own", within(100, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() == 4 && all(p.level(), StoryEntities.HYDRA_OFFICER).size() == 1));
		move(ME, OUTPOST + 0.5, high, 3.5);
		check("nobody there is after them", never(160, p -> hunters(p) > 0 || p.getHealth() < p.getMaxHealth()));
		face(new Vec3(OUTPOST + 4.5, high + 1.5, 2.5));
		shot("a1_among_ones_own");
		radio();
		check("their radio is not theirs to turn off (" + told() + ")", !silent() && told().contains("orders received"));
		check("on the client too, they are comrades", ctx.computeOnClient(mc -> {
			List<HydraAgent> seen = mc.level.getEntitiesOfClass(HydraAgent.class, EVERYWHERE);
			return !seen.isEmpty() && seen.stream().noneMatch(a -> Combat.canHit(mc.player, a));
		}));

		// The other side comes in.
		move(Doll.NAME, OUTPOST + 0.5, high, 5.5);
		check("they shoot whoever is not", within(100, p -> dollIs(p, d -> hunters(d) >= 2)));
		boolean[] me = {false};
		int[] most = {0};
		check("and call for help against them", within(500, p -> {
			me[0] |= hunters(p) > 0;
			most[0] = Math.max(most[0], all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size());
			return most[0] > 4;
		}));
		check("never at the one who stands by", !me[0] && never(60, p -> hunters(p) > 0));
		// Struck by one of them, with the other in reach.
		sp.getServer().runOnServer(s -> Doll.with(s, d -> all(d.level(), StoryEntities.HYDRA_OFFICER).forEach(o -> o.hurtServer(d.level(), d.damageSources().playerAttack(d), 1))));
		check("nor once hurt", never(60, p -> hunters(p) > 0));
		doll("shield");
		check("one of S.H.I.E.L.D. is shot there as well", within(60, p -> dollIs(p, d -> hunters(d) >= 1)) && never(30, p -> hunters(p) > 0));

		// Changing in the middle of it.
		doll("hydra");
		check("whoever joins is let go at once", test(p -> dollIs(p, d -> hunters(d) == 0)) && never(100, p -> dollIs(p, d -> hunters(d) > 0)));
		aside(Doll.NAME);
		doll("free");
		whole();
		i("free");
		move(ME, OUTPOST + 0.5, high, 5.5);
		check("whoever leaves is shot", within(60, p -> hunters(p) > 0));
		check("and hurt, as before", within(200, p -> p.getHealth() < p.getMaxHealth()));
		whole();
		command("effect give " + ME + " minecraft:instant_health 1 5 true");
		i("hydra");
		check("their targets are gone the same instant", test(p -> hunters(p) == 0));
		whole();
		check("and so are the bolts in the air", never(100, p -> hunters(p) > 0 || p.getHealth() < p.getMaxHealth()));

		blows();
	}

	private void blows() {
		i("trust 5");
		whole();
		strike(StoryEntities.HYDRA_RIFLEMAN);
		check("one may strike a comrade (" + hurt(StoryEntities.HYDRA_RIFLEMAN) + ")", hurt(StoryEntities.HYDRA_RIFLEMAN) > 0);
		check("which is forgiven", never(30, p -> hunters(p) > 0));
		strike(StoryEntities.HYDRA_RIFLEMAN);
		check("and so is a second blow", never(30, p -> hunters(p) > 0));
		strike(StoryEntities.HYDRA_RIFLEMAN);
		check("the third is told (" + told() + ")", until(100, () -> told().contains("turns on you")));
		check("and paid for", within(60, p -> hunters(p) > 0));
		check("their trust is not touched", test(p -> Sides.of(p).trust() == 5 && Sides.side(p) == Side.HYDRA));
		int riflemen = count(StoryEntities.HYDRA_RIFLEMAN);
		check("nobody comes to fill the ranks meanwhile", !within(60, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() > riflemen + 2));
		i("hydra");
		check("an operator settles that too", test(p -> hunters(p) == 0));

		i("trust 3");
		server(p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).getFirst().hurtServer(p.level(), p.damageSources().playerAttack(p), 1000));
		check("a life costs two", until(100, () -> test(p -> Sides.of(p).trust() == 1)));
		check("and turns them at once (" + told() + ")", until(100, () -> told().contains("killed one of your own")) && within(40, p -> hunters(p) > 0));
		whole();
		server(p -> all(p.level(), StoryEntities.HYDRA_OFFICER).getFirst().hurtServer(p.level(), p.damageSources().playerAttack(p), 1000));
		check("another, and they are cast out (" + told() + ")", until(100, () -> test(p -> Sides.side(p) == Side.FREE) && told().contains("casts you out")));

		// Emptied and silenced, what becomes of it for those who are at home there.
		sweep();
		radio();
		check("whoever is not turns it off", silent());
		i("hydra");
		move(ME, OUTPOST + 0.5, high, 34.5);
		later(7000);
		check("a base that fell stays empty for its own too", never(60, p -> count(p) > 0) && silent());
		later(72000);
		check("after three days they are back, and their radio with them", within(60, p -> count(p) == 5) && !silent());
		check("and nobody is after them", never(40, p -> hunters(p) > 0));
		aside(ME);
		sweep();
	}

	private static int count(ServerPlayer p) {
		return troops(p).size();
	}

	// ------------------------------------------------------------------------------------------------ those who act for somebody

	private void helpers() {
		command("forceload add " + (LAWN - 40) + " -40 " + (LAWN + 40) + " 40");
		ground(LAWN, 0, 24);
		aside(Doll.NAME);
		move(ME, LAWN + 0.5, high, 8.5);
		for (Side side : new Side[]{Side.FREE, Side.HYDRA}) {
			boolean own = side == Side.HYDRA;
			String who = own ? ", for one of HYDRA" : ", for nobody's";
			i(side.id());
			// One's own hands, and what they throw.
			server(p -> {
				reset(p);
				HeroPowers.grantPath(p, "iron_man");
				maxOut(p, "iron_man");
				dress(p, Phase1Suits.MARK_VII);
				fill(p);
			});
			whole();
			summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 2.5, false);
			face(new Vec3(LAWN + 0.5, high + 1.2, 2.5));
			tap(Keys.PRIMARY, 12);
			check("a repulsor " + (own ? "goes through" : "burns") + " them" + who + " (" + hurt(StoryEntities.HYDRA_HEAVY) + ")", hurt(StoryEntities.HYDRA_HEAVY) > 0 != own);
			sweep();

			summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 2.5, false);
			server(p -> ShieldTurret.set(p.level(), p));
			ctx.waitTicks(60); // on purpose: it must have had the time to shoot, whether it does or not
			if (!own) soon(40, () -> hurt(StoryEntities.HYDRA_HEAVY) > 0);
			check("a turret " + (own ? "spares" : "shoots") + " them" + who + " (" + hurt(StoryEntities.HYDRA_HEAVY) + ")", hurt(StoryEntities.HYDRA_HEAVY) > 0 != own);
			sweep();

			summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 1.5, false);
			server(p -> {
				reset(p);
				List<ItemStack> pieces = new ArrayList<>();
				for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(p.level(), Phase2Suits.MARK_42, piece, StarkPower.SUIT_CAPACITY));
				Vec3 at = new Vec3(LAWN + 4.5, high, 6.5);
				SuitSentry.stand(p.level(), p.getUUID(), pieces, at, 180, SuitTask.guard(at));
			});
			ctx.waitTicks(120); // on purpose: it must have had the time to fight, whether it does or not
			if (!own) soon(40, () -> hurt(StoryEntities.HYDRA_HEAVY) > 0);
			check("a suit on guard " + (own ? "spares" : "fights") + " them" + who + " (" + hurt(StoryEntities.HYDRA_HEAVY) + ")", hurt(StoryEntities.HYDRA_HEAVY) > 0 != own);
			sweep();

			// Somebody they bent to their will, and a dog of theirs.
			summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 1.5, false);
			summon(EntityTypes.HUSK, LAWN + 3.5, 1.5, false);
			summon(EntityTypes.WOLF, LAWN + 5.5, 1.5, false);
			server(p -> {
				MindControl.sway(all(p.level(), EntityTypes.HUSK).getFirst(), p, 200);
				((Wolf) all(p.level(), EntityTypes.WOLF).getFirst()).tame(p);
			});
			check("whoever obeys them " + (own ? "spares" : "is after") + " them" + who, test(p -> all(p.level(), EntityTypes.HUSK).getFirst().canAttack(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst()) != own));
			check("and a dog" + who, test(p -> all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst().isAlliedTo(all(p.level(), EntityTypes.WOLF).getFirst()) == own));
			sweep();
		}
		// A soldier under somebody's will is nobody's comrade.
		summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 1.5, false);
		server(p -> dollIs(p, d -> {
			MindControl.sway(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst(), d, 200);
			return true;
		}));
		check("one under another's will is no comrade", test(p -> !Sides.areComrades(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst(), p) && Combat.canHit(p, all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst())));
		sweep();

		// The double a horned helmet leaves.
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Illusion.helmet())));
		summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 2.5, true);
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 6);
		check("a double stands there", count(EntityTypes.MANNEQUIN) == 1);
		check("that comrades leave alone", never(60, p -> all(p.level(), StoryEntities.HYDRA_HEAVY).stream().anyMatch(m -> m.getTarget() != null)));
		sweep();

		// The body one leaves behind.
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("mystic"));
			maxOut(p, "mystic");
		});
		ctx.waitTicks(10);
		astral();
		check("out of one's body", test(Astral::is));
		summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 2.5, true);
		check("comrades do not touch it", never(80, p -> all(p.level(), StoryEntities.HYDRA_HEAVY).stream().anyMatch(m -> m.getTarget() != null)));
		i("free");
		check("the others do", within(80, p -> all(p.level(), StoryEntities.HYDRA_HEAVY).stream().anyMatch(m -> m.getTarget() instanceof Mannequin)));
		command("kill @e[type=mcu:hydra_heavy]");
		astral();
		check("back in it", test(p -> !Astral.is(p) && p.isAlive()));
		sweep();
		server(this::reset);
	}

	private void astral() {
		ctx.getInput().holdKey(Reserve.key(ctx, Astral.ID));
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(Reserve.key(ctx, Astral.ID));
		ctx.waitTicks(10);
	}

	// ------------------------------------------------------------------------------------------------ S.H.I.E.L.D.

	private void agents() {
		// One who was called.
		for (Side side : new Side[]{Side.FREE, Side.HYDRA}) {
			boolean own = side == Side.HYDRA;
			i(side.id());
			whole();
			command("effect give " + ME + " minecraft:resistance infinite 4 true");
			summon(StoryEntities.HYDRA_HEAVY, LAWN + 0.5, 2.5, true);
			server(p -> ShieldAgent.called(p.level(), p, 400));
			if (own) {
				check("called by one of HYDRA, an agent does not fight their comrades, nor them", never(160, p -> troops(p).stream().anyMatch(m -> m.getTarget() != null)));
				check("and nobody is hurt", hurt(StoryEntities.HYDRA_HEAVY) == 0 && hurt(StoryEntities.SHIELD_AGENT) == 0);
			} else check("called by nobody's, he fights them", within(160, p -> hurt(p, StoryEntities.HYDRA_HEAVY)));
			sweep();
		}

		build("shield_outpost", SHIELD);
		aside(Doll.NAME);
		doll("free");
		i("free");
		move(ME, SHIELD + 0.5, high, 34.5);
		command("gamemode survival @a");
		check("the outpost is manned", within(120, p -> all(p.level(), StoryEntities.NICK_FURY).size() == 1 && all(p.level(), StoryEntities.SHIELD_AGENT).size() == 3));
		move(ME, SHIELD + 0.5, high, 6.5);
		check("nobody's are welcome, as ever", never(100, p -> hunters(p) > 0));
		i("shield");
		check("and so are its own", never(60, p -> hunters(p) > 0));
		aside(ME);

		// He has a word for each.
		i("hydra");
		talk();
		check("Fury does not talk to one of HYDRA", test(p -> !Stories.progress(p).isDone("mcu:hydra/contact")));
		shot("b1_fury_refuses");
		i("free");
		talk();
		check("but to anybody else", within(60, p -> Stories.progress(p).isDone("mcu:hydra/contact")));

		i("hydra");
		whole();
		command("effect give " + ME + " minecraft:resistance infinite 4 true");
		move(Doll.NAME, SHIELD + 1.5, high, 5.5);
		move(ME, SHIELD + 0.5, high, 6.5);
		check("one of HYDRA is shot there", within(100, p -> hunters(p) > 0));
		check("and nobody else", never(60, p -> dollIs(p, d -> hunters(d) > 0)));
		shot("b2_an_intruder");
		// Nobody is replaced under fire, and they are once it is over.
		command("kill @e[type=mcu:shield_agent]");
		BlockPos radio = new BlockPos(SHIELD, high, 0).offset(Post.SHIELD_OUTPOST.at);
		command("data merge block " + radio.getX() + " " + radio.getY() + " " + radio.getZ() + " {manned:" + sp.getServer().computeOnServer(s -> s.overworld().getGameTime() - 7000) + "L}");
		check("nobody is replaced while he is there", never(80, p -> !all(p.level(), StoryEntities.SHIELD_AGENT).isEmpty()));
		move(Doll.NAME, SHIELD + 0.5, high, 34.5);
		aside(ME);
		check("they are once he left", within(80, p -> all(p.level(), StoryEntities.SHIELD_AGENT).size() == 3));
		aside(Doll.NAME);
		sweep();
	}

	private static boolean hurt(ServerPlayer p, EntityType<? extends LivingEntity> type) {
		return p.level().getEntities(type, e -> e.isAlive() && e.getHealth() < e.getMaxHealth()).size() > 0;
	}

	private void talk() {
		move(ME, SHIELD + 0.5, high, 2.2);
		// An agent on his rounds may push whoever stands there: they aim at him until they click.
		String first = faced();
		boolean faces = soon(100, () -> {
			ctx.runOnClient(mc -> mc.level.getEntitiesOfClass(NickFury.class, mc.player.getBoundingBox().inflate(5)).stream().findFirst().ifPresent(fury -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, fury.getEyePosition())));
			return faced().equals("Fury");
		});
		if (!faces || !first.equals("Fury")) {
			McuMod.LOGGER.info("[check] note: in front of Fury: {}, then {}; {}", first, faced(), ctx.computeOnClient(mc -> "they are at " + mc.player.position() + " going " + mc.player.getDeltaMovement() + ", around: "
					+ mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(3)).stream().map(e -> e.getPlainTextName() + " " + e.position()).toList()));
		}
		use();
		ctx.waitTicks(20); // on purpose: he would have answered by then
	}

	// ------------------------------------------------------------------------------------------------ the Red Skull

	private RedSkull master(ServerPlayer p) {
		return all(p.level(), StoryEntities.RED_SKULL).stream().findFirst().orElse(null);
	}

	private void skull() {
		build("hydra_fortress", FORTRESS);
		aside(Doll.NAME);
		i("hydra");
		command("effect clear " + ME);
		whole();
		double floor = high + Post.HALL_FLOOR + 1;
		move(ME, FORTRESS + 6.5, floor, 2.5);
		command("gamemode survival @a");
		check("he sits for one of his own", within(300, p -> master(p) != null));
		check("and does not rise", never(80, p -> master(p) == null || master(p).action() != Trooper.SIT));
		check("whose fortress is manned", count(StoryEntities.HYDRA_OFFICER) == 1);
		move(Doll.NAME, FORTRESS + 0.5, floor, 2.5);
		check("he does for whoever is not", within(60, p -> master(p) != null && master(p).action() == Trooper.AWAKEN));
		boolean[] both = {false, false};
		check("and fights nobody else", never(500, p -> {
			RedSkull he = master(p);
			both[0] |= he != null && dollIs(p, d -> he.getTarget() == d);
			both[1] |= he != null && he.getMaxHealth() > SkullRules.HEALTH;
			return he == null || he.getTarget() == p || hunters(p) > 0 || p.getHealth() < p.getMaxHealth();
		}));
		check("he fought that one", both[0]);
		check("no tougher for the other", !both[1]);
		face(new Vec3(FORTRESS + 0.5, floor + 1.5, -4));
		shot("c1_his_own_look_on");
		doll("hydra");
		check("went over to him, he lets them be", test(p -> master(p) != null && dollIs(p, d -> hunters(d) == 0)));
		check("and goes back to his throne", within(300, p -> master(p) == null));
		doll("free");
		check("to rise again for them", within(60, p -> master(p) != null));
		aside(Doll.NAME);
		sweep();
	}

	// ------------------------------------------------------------------------------------------------ what passes

	private void grudgePasses() {
		aside(ME);
		i("hydra");
		i("trust 5");
		summon(StoryEntities.HYDRA_HEAVY, 4.5, 2.5, false);
		for (int blow = 0; blow < 3; blow++) strike(StoryEntities.HYDRA_HEAVY);
		check("held against them", test(p -> !Sides.areComrades(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst(), p)));
		later(3400);
		check("for the whole three minutes", never(100, p -> Sides.areComrades(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst(), p)));
		check("and no longer", within(100, p -> Sides.areComrades(all(p.level(), StoryEntities.HYDRA_HEAVY).getFirst(), p)));
		check("which is told (" + told() + ")", until(100, () -> told().contains("lowers its weapons")));
		sweep();
	}

	private void again() {
		check("read again: the side and its trust", until(100, () -> test(p -> Sides.side(p) == Side.HYDRA && Sides.of(p).trust() == 7) && ctx.computeOnClient(mc -> Sides.side(mc.player) == Side.HYDRA)));
		command("gamemode survival @a");
		move(ME, OUTPOST + 0.5, high, 10.5);
		check("and a base is still theirs", never(60, p -> hunters(p) > 0));
	}
}
