package com.mcumod.phases.stark.platform;

import com.mcumod.McuMod;
import com.mcumod.core.suit.RingWalk;
import com.mcumod.core.suit.RingWalk.Way;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.stark.StarkBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The ring of Stark tower, kept in the middle one of its blocks: whoever walks through leaves their suit there, or leaves with the one that waits.
 *
 * <p>The server says how far they are and moves the pieces, one at a time. Whatever happens on the way, a piece is on them or here. Whoever crouches,
 * comes in by a side or has nothing to do there just walks through.
 */
public class SuitRingBlockEntity extends DresserBlockEntity {

	private static final Identifier SLOW = McuMod.id("suit_ring");
	/** One is carried along, slowly enough for the arms to keep up. */
	private static final double PACE = -0.45;
	/** Half the width one is still seen to in, and half the length, in blocks. */
	private static final double SIDE = 1.4, END = RingWalk.LENGTH / 2.0 + 0.1;
	/** Blocks a tick, and degrees: how fast the ring gets to somebody, and back. */
	private static final float RUNS = 0.5f, TURNS = 20f;
	/** Of the ring that comes out of the floor, or goes back, each tick. */
	private static final float RISES = 1 / 8f, SINKS = 1 / 14f;

	/** On the server: whoever is slowed down, and when a ring last saw to them. */
	private static final Map<UUID, Integer> CARRIED = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CARRIED.clear());
	}

	private final RingWalk walk = new RingWalk();
	private UUID wearer;
	/** Those who are not to be seen to until they have left. */
	private final Set<UUID> passing = new HashSet<>();
	/** Client: where the ring is along the walkway, which way it looks, where its film is and how far they are from the middle; now, then a tick ago. */
	private float at, turn, beat, out, oldAt, oldTurn, oldBeat, oldOut;
	private final Vector3f off = new Vector3f(), oldOff = new Vector3f();

	public SuitRingBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.RING_ENTITY, FloorPlan.RING, pos, state);
	}

	public RingWalk walk() {
		return walk;
	}

	@Override
	public boolean isBusy() {
		return walk.way() != Way.IDLE;
	}

	@Override
	public Player wearer() {
		return level == null || wearer == null ? null : level.getPlayerByUUID(wearer);
	}

	@Override
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(worldPosition.above());
	}

	/** Where that is on the walkway: across, up, and along from the middle, the entrance at the negative end. */
	private Vec3 within(Vec3 where) {
		Vec3 off = where.subtract(middle());
		Vec3 x = across();
		return new Vec3(off.dot(x), off.y, off.dot(new Vec3(-x.z, 0, x.x)));
	}

	@Override
	public boolean isInMiddle(Player player) {
		Vec3 in = within(player.position());
		return Math.abs(in.x) <= SIDE && in.y > -0.6 && in.y < 1.4 && Math.abs(in.z) <= END;
	}

	/** Even for whoever is there already: they have to walk. */
	@Override
	public Ready call(ServerPlayer player) {
		Ready ready = ready(player, true);
		if (ready == Ready.DRESS) await(player);
		return ready;
	}

	// ------------------------------------------------------------------------------------------------ every tick

	void tick(ServerLevel level) {
		if (!lookAfter(level)) return;
		if (awaited != null && --waits <= 0) {
			forgetCall();
			changed();
		}
		if (isBusy()) run(level);
		passing.removeIf(id -> !(level.getPlayerByUUID(id) instanceof Player one) || !isInMiddle(one));
		if (!isBusy()) for (ServerPlayer player : level.players()) if (!passing.contains(player.getUUID()) && isInMiddle(player)) enters(level, player);
	}

	private void enters(ServerLevel level, ServerPlayer player) {
		int towards = RingWalk.enters((float) within(player.position()).z);
		Ready ready = towards == 0 || player.isShiftKeyDown() || player.isPassenger() || !player.isAlive() || player.isSpectator() ? Ready.EMPTY : ready(player, true);
		if (!ready.goes()) {
			passing.add(player.getUUID());
			if (ready == Ready.LACKS) player.sendOverlayMessage(lacking(lacks(), false));
			else if (ready == Ready.WORN || ready == Ready.REACTOR) player.sendOverlayMessage(why(ready).copy().withStyle(ChatFormatting.RED));
			return;
		}
		wearer = player.getUUID();
		if (wearer.equals(awaited)) forgetCall();
		walk.start(ready == Ready.DRESS ? Way.ON : Way.OFF, towards);
		slow(player, true);
		CARRIED.put(wearer, level.getServer().getTickCount());
		sound(SoundEvents.PISTON_EXTEND, 0.8f, 0.6f);
		changed();
	}

	/** Every few ticks, for everybody: nobody stays slow once no ring sees to them, even when its land has been put away meanwhile. */
	public static void lookAfter(ServerPlayer player) {
		Integer last = CARRIED.get(player.getUUID());
		if (last == null || Math.abs(player.level().getServer().getTickCount() - last) <= 2) return;
		CARRIED.remove(player.getUUID());
		slow(player, false);
	}

	/** They walk as they please again, wherever they are by now. */
	private void freed() {
		CARRIED.remove(wearer);
		if (wearer != null && level.getServer().getPlayerList().getPlayer(wearer) instanceof ServerPlayer player) slow(player, false);
	}

	private static void slow(Player player, boolean on) {
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, on, PACE, Operation.ADD_MULTIPLIED_TOTAL);
	}

	private void run(ServerLevel level) {
		if (!(wearer() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || player.hurtTime > 0 || !isInMiddle(player)) {
			ends(level);
			return;
		}
		CARRIED.put(wearer, level.getServer().getTickCount());
		boolean on = walk.way() == Way.ON;
		for (SuitPiece piece : walk.walk((float) within(player.position()).z)) {
			if (!on) takeOff(player, piece);
			else if (!putOn(player, piece)) {
				ends(level);
				return;
			}
		}
		if (walk.isDone()) ends(level);
	}

	private void ends(ServerLevel level) {
		boolean off = walk.way() == Way.OFF;
		UUID whose = wearer;
		Player player = wearer();
		passing.add(whose);
		stop();
		sound(SoundEvents.PISTON_CONTRACT, 0.8f, 0.5f);
		changed();
		// Only what they have left altogether: they may come back for the rest.
		if (off && (player == null || Stream.of(SuitPiece.values()).noneMatch(piece -> takes(worn(player, piece))))) putAway(level, whose);
	}

	@Override
	void stop() {
		freed();
		walk.stop();
		wearer = null;
	}

	// ------------------------------------------------------------------------------------------------ for others to see

	/** Client: it comes out of the floor around whoever walks, stays around them, and goes back in where they leave it. */
	@Override
	void follow() {
		oldAt = at;
		oldTurn = turn;
		oldBeat = beat;
		oldOff.set(off);
		oldOut = out;
		out = Mth.clamp(out + (isBusy() ? RISES : -SINKS), 0f, 1f);
		Player player = isBusy() ? wearer() : null;
		Vec3 in = player == null ? Vec3.ZERO : within(player.position());
		if (player != null) walk.walk((float) in.z);
		if (player != null) {
			float to = Mth.clamp((float) in.z, -4.1f, 4.1f), looks = walk.towards() < 0 ? 180f : 0f;
			at += Mth.clamp(to - at, -RUNS, RUNS);
			turn += Mth.clamp(looks - turn, -TURNS, TURNS);
			if (oldOut <= 0f) { // nobody saw it get there
				oldAt = at = to;
				oldTurn = turn = looks;
			}
		}
		beat = walk.beat();
		// The film starts and ends where the ring is at rest: no way between the two.
		if (Math.abs(beat - oldBeat) > 2f) oldBeat = beat;
		off.set(player == null ? 0f : Mth.clamp((float) in.x * -walk.towards(), -0.45f, 0.45f), player == null ? 0f : Mth.clamp((float) in.y, -0.3f, 0.6f), 0f);
		super.follow();
	}

	/** Client: 0 while it is all under the floor, 1 once it stands. */
	public float out(float partial) {
		return Mth.lerp(partial, oldOut, out);
	}

	/** Client: blocks from the middle, along the walkway. */
	public float at(float partial) {
		return Mth.lerp(partial, oldAt, at);
	}

	/** Client: degrees, 0 when it looks from the entrance to the other end. */
	public float turn(float partial) {
		return Mth.lerp(partial, oldTurn, turn);
	}

	/** Client: see {@link com.mcumod.core.suit.RingRig}. */
	public float beat(float partial) {
		return Mth.lerp(partial, oldBeat, beat);
	}

	/** Client: where they are from the middle of the ring, to their right and up. */
	public Vector3f off(float partial) {
		return new Vector3f(oldOff).lerp(off, partial);
	}

	/** Across the walkway, one block. */
	public Vec3 across() {
		return new Vec3(new Vector3f(1f, 0f, 0f).rotateY(-SuitPlatformBlock.quarters(facing()) * Mth.HALF_PI));
	}

	/** How far they are from the line in the middle, that way. */
	public double fromLine(Player player) {
		return player.position().subtract(middle()).dot(across());
	}

	/** Client: the way they are to look, in degrees. */
	public float heading() {
		return (walk.towards() > 0 ? facing().getOpposite() : facing()).toYRot();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		// Whoever was in there is not any more once the game has stopped.
		if (level == null || !level.isClientSide()) return;
		walk.restore(Way.values()[Mth.clamp(input.getIntOr("way", 0), 0, Way.values().length - 1)], input.getIntOr("towards", 1), input.getFloatOr("walked", 0f));
		wearer = input.read("wearer", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("way", walk.way().ordinal());
		output.putInt("towards", walk.towards());
		output.putFloat("walked", walk.walked());
		output.storeNullable("wearer", UUIDUtil.CODEC, wearer);
	}
}
