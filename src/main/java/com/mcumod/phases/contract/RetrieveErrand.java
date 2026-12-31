package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.story.Stories;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * A crate that others hold: taken from them, then brought to two of one's own who wait elsewhere, while more of them come after it. The crate is
 * there from beginning to end: it follows whoever has it, and lies where they were as soon as they do not. The rivals are after it too, for those of
 * theirs who wait elsewhere again: it is guarded by their own, who mind the others only.
 */
final class RetrieveErrand extends Errand {

	static final Type TYPE = new Type() {
		@Override
		public Errand make(Job job) {
			return new RetrieveErrand(job);
		}

		@Override
		public boolean isPossible(Contract contract) {
			return contract.where().equals(Contract.WILD) && Muster.isPossible(contract, 0);
		}

		@Override
		public boolean mayBeDisputed(Contract contract) {
			return contract.where().equals(Contract.WILD);
		}
	};

	private static final Identifier BURDEN = McuMod.id("contract_crate");
	/** Those who come after it do so from that far, and see whoever has it from that far. */
	private static final double FROM = 26, UNTIL = 60, SEES = 48;
	/** Ticks that everybody may look at the place before the crate is put elsewhere. */
	private static final int PATIENCE = 100;

	private final Muster muster;
	private final Meeting meeting, theirs;
	private Haul haul = new Haul();
	private UUID crate;
	/** Where it is, and where whoever has it last had both feet on the ground. */
	private BlockPos at, safe;
	private boolean lost, stopped;
	private int waited;

	private RetrieveErrand(Job job) {
		super(job);
		muster = new Muster(job);
		meeting = new Meeting(job, Haul.NEAR, Haul.FAR);
		theirs = new Meeting(job, Haul.NEAR, Haul.FAR, true);
	}

	// ------------------------------------------------------------------------------------------------ who may do what

	/** Whose crate it is: theirs, taken from them. */
	private Crate make(ServerLevel level) {
		Crate one = new Crate(ContractEntities.CRATE, level);
		one.owner(job.contract().side());
		return one;
	}

	/** Whether that player may have it on the back, now and for as long as they do. */
	private boolean mayCarry(ServerPlayer player) {
		return player != null && job.isOn(player.getUUID()) && player.level() == job.level() && Stories.takesPart(player);
	}

	/** Whether it is on the back of a rival. */
	private boolean isStolen() {
		return haul.carrier() != null && job.isRival(haul.carrier());
	}

	private ServerPlayer player(UUID one) {
		return one == null ? null : job.level().getServer().getPlayerList().getPlayer(one);
	}

	private Crate crate() {
		return crate != null && job.level().getEntity(crate) instanceof Crate one ? one : null;
	}

	// ------------------------------------------------------------------------------------------------ its course

	@Override
	public boolean ready() {
		return crate != null;
	}

	@Override
	public void tick() {
		muster.tick();
		if (crate == null) {
			put();
			return;
		}
		muster.send(0, type -> job.send(type, false));
		meeting.tick(haul.isTaken(), theirs.at());
		if (job.isOpposed()) theirs.tick(haul.isTaken(), meeting.at());
		Crate box = crate();
		if (box != null) {
			if (haul.carrier() == null) lie(box);
			else carry(box);
		} else if (haul.carrier() != null) recall();
		if (haul.isTaken() && !haul.isBrought()) pursue();
	}

	private void put() {
		ServerLevel level = job.level();
		if (!level.isPositionEntityTicking(job.place())) return;
		Vec3 spot = Sites.hidden(level, job.place());
		if (spot == null) {
			if (++waited % PATIENCE == 0) job.elsewhere();
			return;
		}
		if (!BlockPos.containing(spot).equals(job.place())) job.move(BlockPos.containing(spot));
		Crate one = make(level);
		one.snapTo(spot.x, spot.y, spot.z, level.getRandom().nextInt(8) * 45, 0);
		crate = one.getUUID();
		at = safe = job.place();
		if (!job.bring(one, false)) crate = null;
	}

	private void lie(Crate box) {
		// Its land went away under it before anybody could tell it that it had fallen.
		if (box.isCarried() && !haul.isBrought()) box.release();
		at = box.blockPosition();
		// Nobody would ever get it back from there.
		if (at.getY() < job.level().getMinY() || job.level().getFluidState(at).is(FluidTags.LAVA)) {
			box.setDeltaMovement(Vec3.ZERO);
			box.snapTo(Vec3.atBottomCenterOf(safe));
		}
	}

	/** Whoever has it went far away at once, and the land where they were with it, before it could follow: that land has to come back for it. */
	private void recall() {
		if (mayCarry(player(haul.carrier()))) hold(at);
		else fall();
	}

	private void hold(BlockPos where) {
		job.level().getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, ChunkPos.containing(where), 2);
	}

	private void carry(Crate box) {
		ServerPlayer carrier = player(haul.carrier());
		if (!mayCarry(carrier)) {
			fall();
			return;
		}
		boolean stolen = isStolen();
		if (!stolen) haul.carry(); // nobody comes after it meanwhile
		// Whoever has it may be far away at once, and the land there not ready for it: it is not to be left behind in what is no longer loaded.
		if (!job.level().isPositionEntityTicking(carrier.blockPosition())) {
			hold(box.blockPosition());
			return;
		}
		if (!box.isCarried()) box.follow(carrier); // read again since, it does not know any more
		box.snapTo(carrier.position());
		at = carrier.blockPosition();
		job.roster().seen(crate, at.asLong()); // or it would be missed where it was a second ago
		if (carrier.onGround()) safe = at;
		Meeting to = stolen ? theirs : meeting;
		if (!to.isReached(carrier.position())) return;
		burden(carrier, false);
		haul.bring();
		stopped = stolen;
		Mob host = to.host(carrier.position());
		if (host != null) box.follow(host);
		else box.release();
		sound(SoundEvents.CHEST_CLOSE, 0.8f);
	}

	/** Out of the hands of whoever has it, to their feet. */
	private void fall() {
		ServerPlayer before = player(haul.carrier());
		if (before != null) burden(before, false);
		haul.drop(job.level().getGameTime());
		if (crate() instanceof Crate box) {
			box.release();
			lie(box);
		}
		sound(SoundEvents.WOOD_FALL, 0.7f);
		Contracts.save(job.level());
	}

	/** What it does to whoever has it. Never saved with them. */
	private static void burden(ServerPlayer player, boolean carries) {
		if (!carries) Crate.takeOff(player);
		var pace = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (pace == null) return;
		if (carries) pace.addOrUpdateTransientModifier(new AttributeModifier(BURDEN, -Haul.SLOWS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		else pace.removeModifier(BURDEN);
	}

	private void sound(net.minecraft.sounds.SoundEvent sound, float pitch) {
		job.level().playSound(null, at, sound, SoundSource.PLAYERS, 0.8f, pitch);
	}

	/** Those who come after it, wherever it is by then; not to the home of whoever went off with it. A rival who has it is one of theirs. */
	private void pursue() {
		ServerLevel level = job.level();
		ServerPlayer carrier = isStolen() ? null : player(haul.carrier());
		boolean around = Sites.flat(at, job.place().getX() + 0.5, job.place().getZ() + 0.5) <= Haul.FAR + UNTIL;
		if (haul.carrier() != null && !isStolen() && around) for (int wave = 1; wave <= haul.groups(meeting.left(at)); wave++) {
			if (muster.isComplete(wave)) continue;
			Mob one = muster.send(wave, type -> level.isPositionEntityTicking(at) ? job.put(type, false, Sites.unseen(level, at, 0, Math.PI, FROM, UNTIL), at, 8) : null);
			if (one != null && one.canAttack(carrier)) one.setTarget(carrier);
			break;
		}
		if (level.getGameTime() % 20 != 0) return;
		for (Mob one : job.foes()) {
			// Those who held it stay where they were, once they have lost sight of it.
			if (one.hasHome() && !one.getHomePosition().equals(job.place())) one.setHomeTo(at, 8);
			if (carrier != null && one.getTarget() == null && one.distanceTo(carrier) < SEES && one.canAttack(carrier)) one.setTarget(carrier);
		}
	}

	// ------------------------------------------------------------------------------------------------ what the players do

	@Override
	public boolean use(ServerPlayer player, Entity what) {
		if (!(what instanceof Crate box) || !box.getUUID().equals(crate) || !mayCarry(player) || !haul.take(player.getUUID(), job.level().getGameTime())) return false;
		box.follow(player);
		burden(player, true);
		sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.7f);
		// Not behind their backs.
		if (!isStolen() && job.foes().stream().anyMatch(one -> one.distanceTo(player) <= Haul.HEARD)) job.foes().stream().filter(one -> one.distanceTo(player) <= SEES && one.canAttack(player)).forEach(one -> one.setTarget(player));
		Contracts.save(job.level());
		job.refresh();
		return true;
	}

	@Override
	public void drop(ServerPlayer player) {
		if (!player.getUUID().equals(haul.carrier())) return;
		fall();
		job.refresh();
	}

	@Override
	public void fell(UUID one) {
		if (one.equals(crate)) lost = true;
	}

	// ------------------------------------------------------------------------------------------------ what is said of it

	@Override
	public BlockPos goal() {
		if (at == null) return job.place();
		return haul.carrier() != null && !isStolen() && meeting.at() != null ? meeting.at() : at;
	}

	@Override
	public BlockPos heart() {
		return at == null ? job.place() : at;
	}

	@Override
	public BlockPos rivalGoal() {
		return isStolen() && theirs.at() != null ? theirs.at() : heart();
	}

	@Override
	public String task() {
		return !job.isThere() || !haul.isTaken() ? super.task() : "contract.mcu.task.retrieve." + (haul.carrier() == null ? "again" : isStolen() ? "taken" : "bring");
	}

	@Override
	public String rivalTask() {
		return !haul.isTaken() ? super.rivalTask() : "contract.mcu.task.retrieve.rival." + (haul.carrier() == null ? "again" : isStolen() ? "bring" : "taken");
	}

	@Override
	public int total() {
		return 0;
	}

	@Override
	public boolean finished() {
		return haul.isBrought() && !stopped;
	}

	@Override
	public boolean stopped() {
		return stopped;
	}

	@Override
	public boolean lost() {
		return lost;
	}

	@Override
	public void clean() {
		ServerPlayer carrier = player(haul.carrier());
		if (carrier == null) return;
		burden(carrier, false);
		if (crate() instanceof Crate box) box.release();
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = new CompoundTag();
		muster.save(saved);
		meeting.save(saved);
		theirs.save(saved);
		saved.putBoolean("taken", haul.isTaken());
		saved.putInt("carried", haul.carried());
		if (crate == null) return saved;
		saved.store("crate", UUIDUtil.CODEC, crate);
		saved.putLong("at", at.asLong());
		saved.putLong("safe", safe.asLong());
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		muster.load(saved);
		meeting.load(saved);
		theirs.load(saved);
		haul = new Haul(saved.getBooleanOr("taken", false), saved.getIntOr("carried", 0));
		crate = saved.read("crate", UUIDUtil.CODEC).orElse(null);
		at = BlockPos.of(saved.getLongOr("at", 0));
		safe = BlockPos.of(saved.getLongOr("safe", 0));
		if (crate == null) at = safe = null;
	}
}
