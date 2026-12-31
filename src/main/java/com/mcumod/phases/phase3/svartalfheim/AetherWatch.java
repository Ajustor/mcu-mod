package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.svartalfheim.WatchRules.Facts;
import com.mcumod.phases.phase3.svartalfheim.WatchRules.Stage;
import com.mcumod.phases.story.Stories;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Malekith keeps the Aether: he comes in his ship for whoever walks up to the stone, once he is beaten never again in that world. What goes on is saved with it.
 * <p>
 * The stone itself is never touched here. While he has it one only sees it on him; who took it is for {@code UniqueStones} to say, and it says nobody.
 */
public final class AetherWatch {

	/** On his world: what goes on. Saved, server-only. */
	private static final AttachmentType<WatchState> STATE = AttachmentRegistry.create(McuMod.id("aether_watch"), b -> b.persistent(WatchState.CODEC));
	/** On his world: he fell. Saved, server-only. */
	private static final AttachmentType<Boolean> BEATEN = AttachmentRegistry.create(McuMod.id("malekith_beaten"), b -> b.persistent(Codec.BOOL));

	/** Of the light between the two halves, what one sees from the field: where the Aether leaves the stone, and where it goes back. */
	static final Vec3 PILLAR = new Vec3(0.5, SvartalfPlan.GROUND + 16, 1.5);
	private static final String[] LINES = {"speech.mcu.malekith.comes", "speech.mcu.malekith.draws", "speech.mcu.malekith.falls"};
	private static final double HEARS = 96;

	private static AetherWatch now;

	private final ServerLevel level;
	private Stage stage = Stage.COMES;
	private int clock, call, gone, missing;
	private boolean drawn;
	private UUID lord;
	private final Set<UUID> soldiers = new LinkedHashSet<>();
	/** Ticks since each of them was last seen. */
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private DarkCruiser ship;
	/** Where he fell. */
	private Vec3 fell;

	private AetherWatch(ServerLevel level) {
		this.level = level;
		ship = DarkCruiser.come(level);
		tell("alert.mcu.malekith", Alert.HOSTILE, 110);
		save();
	}

	private AetherWatch(ServerLevel level, WatchState state) {
		this.level = level;
		stage = state.stage();
		clock = state.clock();
		lord = state.lord().orElse(null);
		soldiers.addAll(state.soldiers());
		call = WatchRules.called(state.call(), MalekithRules.FLIES + MalekithRules.WAITS);
		drawn = state.drawn();
		gone = state.gone();
	}

	private void save() {
		level.setAttached(STATE, new WatchState(stage, clock, Optional.ofNullable(lord), List.copyOf(soldiers), call, drawn, gone));
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	static void register() {
		Aether.onApproach((level, player) -> {
			if (WatchRules.comes(Aether.waits(level), Aether.isLit(level), level.getAttachedOrElse(BEATEN, false), isActive(level), level.getDifficulty() == Difficulty.PEACEFUL)) now = new AetherWatch(level);
		});
		Aether.guard((level, player) -> Svartalfheim.isSvartalfheim(level) && now != null && WatchRules.guards(now.stage, now.clock));
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!Svartalfheim.isSvartalfheim(level)) return;
			WatchState saved = level.getAttached(STATE);
			if (now == null && saved != null) {
				if (WatchRules.resumes(saved.stage())) now = new AetherWatch(level, saved);
				else level.removeAttached(STATE);
			}
			if (now != null && !now.tick()) {
				now = null;
				level.removeAttached(STATE);
				// Whoever is still there has walked up to it again.
				Aether.forget();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> now = null);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(Commands.literal("mcu")
				.then(Commands.literal("malekith").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("start").executes(c -> command(c.getSource(), true)))
						.then(Commands.literal("stop").executes(c -> command(c.getSource(), false))))));
	}

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(STATE);
	}

	/** Whether the Aether is in him: then the altar is dark, though nobody took it. */
	static boolean isDrawn(ServerLevel level) {
		WatchState saved = level.getAttached(STATE);
		return now != null ? now.drawn : saved != null && WatchRules.resumes(saved.stage()) && saved.drawn();
	}

	/** Whether that one belongs to what goes on. All the others who say they do are gone with theirs. */
	static boolean has(ServerLevel level, UUID one) {
		if (now != null) return one.equals(now.lord) || now.soldiers.contains(one);
		WatchState saved = level.getAttached(STATE);
		return saved != null && WatchRules.resumes(saved.stage()) && (saved.soldiers().contains(one) || saved.lord().filter(one::equals).isPresent());
	}

	static boolean owns(ServerLevel level, DarkCruiser one) {
		return now != null && now.level == level && now.ship == one;
	}

	/** Where his soldiers follow somebody, and he. */
	static boolean isInField(Entity one) {
		double up = one.getY() - SvartalfPlan.GROUND;
		return Math.hypot(one.getX() - SvartalfPlan.FIELD_X - 0.5, one.getZ() - SvartalfPlan.FIELD_Z - 0.5) < MalekithRules.ARENA && up > MalekithRules.BELOW && up < MalekithRules.ABOVE;
	}

	/** Once, for operators and tests, even where he was beaten. */
	private static int command(CommandSourceStack source, boolean start) {
		ServerLevel level = source.getLevel();
		String no = !Svartalfheim.isSvartalfheim(level) ? "elsewhere" : !start ? isActive(level) ? null : "none" : level.getDifficulty() == Difficulty.PEACEFUL ? "peaceful" : isActive(level) ? "already"
				: !Aether.waits(level) ? "taken" : !level.isPositionEntityTicking(Svartalfheim.FIELD) ? "far" : null;
		if (no != null) {
			source.sendFailure(Component.translatable("message.mcu.malekith_" + no));
			return 0;
		}
		if (start) {
			level.removeAttached(BEATEN);
			now = new AetherWatch(level);
		} else {
			if (now != null) now.vanish();
			now = null;
			level.removeAttached(STATE);
		}
		source.sendSuccess(() -> Component.translatable(start ? "message.mcu.malekith_started" : "message.mcu.malekith_stopped"), true);
		return 1;
	}

	// ------------------------------------------------------------------------------------------------ what they say of themselves

	/** He takes it out of the stone. */
	static void draw(ServerLevel level) {
		if (now == null || now.drawn) return;
		now.drawn = true;
		now.save();
		Aether.turn(level);
		now.says(1);
	}

	static void fell(ServerLevel level, UUID one) {
		if (now != null && now.soldiers.remove(one)) now.save();
	}

	/** Never again in this world. */
	static void beaten(ServerLevel level, Malekith he, List<ServerPlayer> winners) {
		level.setAttached(BEATEN, true);
		for (ServerPlayer player : winners) reward(player);
		if (now == null || !he.getUUID().equals(now.lord)) return;
		now.fell = he.position().add(0, 1.2, 0);
		now.tell("alert.mcu.malekith_3", Alert.NEWS, 100);
		now.says(2);
		now.lord = null;
		now.turn(Stage.FALLEN);
	}

	/** What the Aether can be carried in, for each of those who fought him and have none. */
	private static void reward(ServerPlayer player) {
		var challenge = player.level().getServer().getAdvancements().get(McuMod.id("malekith"));
		if (challenge != null) player.getAdvancements().award(challenge, "done");
		if (!player.getInventory().contains(stack -> stack.is(Phase2Items.CONTAINMENT_ORB))) KeptWeapons.owe(player, new ItemStack(Phase2Items.CONTAINMENT_ORB));
	}

	private void tell(String key, int colour, int ticks) {
		Alerts.around(level, Vec3.atBottomCenterOf(Svartalfheim.FIELD), HEARS, new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, colour == Alert.HOSTILE ? SoundEvents.WITHER_SPAWN : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, ticks));
	}

	private void says(int line) {
		for (ServerPlayer player : List.copyOf(level.players())) if (Aether.away(player) < HEARS) Stories.hear(player, Component.translatable("entity.mcu.malekith"), LINES[line]);
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	private void turn(Stage next) {
		stage = next;
		clock = 0;
		save();
	}

	private Entity find(UUID one) {
		return one == null ? null : level.getEntity(one);
	}

	private boolean tick() {
		clock++;
		boolean ticking = level.isPositionEntityTicking(Svartalfheim.FIELD);
		boolean near = level.players().stream().anyMatch(p -> Stories.takesPart(p) && !p.isCreative() && Aether.away(p) < Aether.LEAVES);
		gone = near ? 0 : gone + 1;
		missing = stage == Stage.FIGHT && ticking && find(lord) == null ? missing + 1 : 0;
		if (ticking) switch (stage) {
			case COMES -> come();
			case FIGHT -> fight();
			case FALLEN -> fallen();
			case LEAVES -> leave();
		}
		switch (WatchRules.next(new Facts(stage, clock, landed(), aboard(), ticking, level.getDifficulty() == Difficulty.PEACEFUL, Aether.waits(level), gone, missing))) {
			case FIGHT -> {
				ship.leave();
				turn(Stage.FIGHT);
			}
			case LEAVE -> turn(Stage.LEAVES);
			case VANISH -> {
				vanish();
				return false;
			}
			case STAY -> {
				if (clock % 20 == 0) save();
			}
		}
		return true;
	}

	private static Lift lift(Entity one) {
		return one instanceof Malekith he ? he.lift() : one instanceof DarkElf elf ? elf.lift() : null;
	}

	private boolean landed() {
		if (lord == null || stage != Stage.COMES) return false;
		if (!(find(lord) instanceof Malekith he) || he.lift().isOn()) return false;
		return soldiers.stream().map(this::find).allMatch(one -> one == null || !lift(one).isOn());
	}

	private boolean aboard() {
		return lord == null && soldiers.isEmpty() && (ship == null || ship.isRemoved());
	}

	private void come() {
		if (clock == MalekithRules.FLIES) ship.light(true);
		if (clock != MalekithRules.FLIES + MalekithRules.WAITS) return;
		Malekith he = SvartalfEntities.MALEKITH.create(level, EntitySpawnReason.EVENT);
		if (he == null) return;
		lord = he.getUUID();
		he.enlist();
		put(he, 0, 0, 0);
		send(MalekithRules.escort(players()));
		says(0);
		save();
	}

	private int players() {
		return (int) level.players().stream().filter(p -> Stories.takesPart(p) && !p.isCreative() && Aether.away(p) < Aether.LEAVES).count();
	}

	/** Around him in the light, a little higher one than the other: a rifle, a blade, and so on. */
	private void send(int count) {
		for (int i = 0; i < count; i++) {
			DarkElf one = SvartalfEntities.DARK_ELF.create(level, EntitySpawnReason.EVENT);
			if (one == null) return;
			double angle = Math.PI * 2 * (i + 0.5) / count;
			soldiers.add(one.getUUID());
			one.arm(i % 2 == 0);
			one.enlist();
			put(one, Math.sin(angle) * 1.9, 0.5 + 0.7 * (i % 3), Math.cos(angle) * 1.9);
		}
	}

	private void put(Mob one, double x, double up, double z) {
		Vec3 at = Lift.belly().add(x, up, z);
		one.snapTo(at.x, at.y, at.z, 0, 0);
		one.setYBodyRot(0);
		one.setYHeadRot(0);
		level.addFreshEntity(one);
	}

	private void fight() {
		if (call < 0 || !(find(lord) instanceof Malekith he)) return;
		if (call == 0) {
			if (!drawn || !MalekithRules.calls(he.getHealth(), he.getMaxHealth()) || he.isDeadOrDying()) return;
			call = 1;
		}
		if (call == 1) {
			ship = DarkCruiser.come(level);
			save();
		}
		call++;
		if (call == MalekithRules.FLIES) ship.light(true);
		if (call == MalekithRules.FLIES + MalekithRules.WAITS) {
			send(MalekithRules.help(players()));
			save();
		}
		if (call > MalekithRules.FLIES + MalekithRules.WAITS + 1 && soldiers.stream().map(this::find).allMatch(one -> one == null || !lift(one).isOn())) {
			ship.leave();
			call = -1;
			save();
		}
	}

	/** What was in him flies back into the stone; those who are left go away. */
	private void fallen() {
		int out = WatchRules.RETURNS - 14;
		if (drawn && clock < out && clock % 2 == 0 && fell != null) Malekith.stream(level, fell, PILLAR, clock / (double) out);
		if (clock == out) giveBack();
		embark();
	}

	private void leave() {
		if (find(lord) instanceof Malekith he && he.hasAether()) {
			if (clock < 40) {
				he.withdraw();
				if (clock % 2 == 0) Malekith.stream(level, he.position().add(0, 1.4, 0), PILLAR, clock / 40.0);
				return;
			}
			he.setAether(false);
			giveBack();
		} else if (clock == 1) giveBack();
		embark();
	}

	private void giveBack() {
		if (!drawn) return;
		drawn = false;
		save();
		Aether.turn(level);
	}

	/** Under the ship once it is there, then up into it. */
	private void embark() {
		if (lord != null && !(find(lord) instanceof Malekith)) lord = null;
		// Those one no longer sees anywhere are not waited for.
		soldiers.removeIf(one -> find(one) == null && unseen.merge(one, 1, Integer::sum) > 40);
		boolean left = lord != null || !soldiers.isEmpty();
		if (left && (ship == null || ship.isRemoved() || ship.isLeaving())) {
			if (ship == null || ship.isRemoved()) ship = DarkCruiser.come(level);
			return;
		}
		if (!left) {
			if (ship != null) ship.leave();
			return;
		}
		if (find(lord) instanceof Malekith he) he.withdraw();
		for (UUID one : soldiers) if (find(one) instanceof DarkElf elf) elf.withdraw();
		if (!ship.isThere()) {
			waited = 0;
			return;
		}
		ship.light(true);
		waited++;
		for (UUID one : List.copyOf(soldiers)) if (board(find(one))) soldiers.remove(one);
		if (board(find(lord))) lord = null;
	}

	/** Ticks the ship has been over them. */
	private int waited;
	private static final double UNDER = 3.5;
	private static final int PATIENCE = 160;

	/** @return whether they are in the ship, and no longer here */
	private boolean board(Entity one) {
		Lift lift = lift(one);
		if (lift == null || waited < MalekithRules.WAITS) return false;
		if (lift.isAboard()) {
			one.discard();
			return true;
		}
		if (Math.hypot(one.getX() - Svartalfheim.FIELD.getX() - 0.5, one.getZ() - Svartalfheim.FIELD.getZ() - 0.5) < UNDER || waited > PATIENCE) lift.up();
		return false;
	}

	/** At once: nobody sees it, or somebody asked for it. Whoever is asleep in the world goes as soon as they wake. */
	private void vanish() {
		if (find(lord) instanceof Entity he) he.discard();
		for (UUID one : List.copyOf(soldiers)) if (find(one) instanceof Entity elf) elf.discard();
		if (ship != null) ship.discard();
		giveBack();
	}
}
