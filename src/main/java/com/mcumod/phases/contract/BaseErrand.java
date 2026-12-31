package com.mcumod.phases.contract;

import com.mcumod.phases.phase2.world.HydraBaseRooms;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Layout;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Something to do in a base of the other side that stands already. More of its people are there for the occasion; those who live there have nothing to do with it. */
abstract class BaseErrand extends Errand {

	abstract static class Type implements Errand.Type {
		@Override
		public BlockPos place(ServerLevel level, Vec3 from, Contract contract, double near, double far) {
			return Bases.find(level, from, contract.where());
		}

		@Override
		public boolean isPossible(Contract contract) {
			return Bases.post(contract) != null && Muster.isPossible(contract, 0);
		}

		@Override
		public boolean mayBe(ServerLevel level, Vec3 from, Contract contract) {
			return Bases.mayBe(level, from, contract.where());
		}
	}

	/** Looks for the radio that many times, twice a second, before there is no base after all; and for a place inside for one of its people before they come from outside. */
	private static final int LOOKS = 40, INSIDE = 60;
	/** Around the place, from outside of its walls. */
	private static final double OUTSIDE = 18, FAR = 56;
	/** In front of the gate of one that has a fence, and how wide. Then how close to somebody one does not come out of a room, and how far that is of no use. */
	private static final double GATE = 26, WIDE = 0.5, CLOSE = 10, USEFUL = 32;

	protected final Muster muster;
	protected final Post post;
	/** Where its radio is, and the middle of the place: null until it was found. */
	protected BlockPos radio;
	private BlockPos origin;
	/** Where those who live there stand, from the radio. */
	private List<Layout.Stand> stands = List.of();
	private int looked, tried;

	BaseErrand(Job job) {
		super(job);
		muster = new Muster(job);
		post = Bases.post(job.contract());
	}

	protected BlockPos origin() {
		return origin;
	}

	/** The radio itself, or null when it is not there now. */
	protected final TransmitterBlockEntity machine() {
		return radio != null && job.level().isPositionEntityTicking(radio) && job.level().getBlockEntity(radio) instanceof TransmitterBlockEntity one ? one : null;
	}

	/** Those of a base that was drawn room by room; null in the others. */
	protected final HydraBaseRooms rooms() {
		return machine() instanceof TransmitterBlockEntity one ? one.rooms() : null;
	}

	/** Somebody does what cannot be hidden: it rings, where there is something to ring with and as long as the radio works. */
	protected final void ring(BlockPos where) {
		if (machine() instanceof TransmitterBlockEntity one) one.alarm().raise(job.level(), where);
	}

	/** Every tick once the base was found, whether it is loaded or not. */
	protected abstract void act();

	@Override
	public boolean ready() {
		return radio != null;
	}

	@Override
	public final void tick() {
		muster.tick();
		if (radio == null) {
			seek();
			return;
		}
		if (job.level().isPositionEntityTicking(origin())) muster.send(0, this::man);
		act();
	}

	private void seek() {
		if (job.level().getGameTime() % 10 != 0 || !job.level().isPositionEntityTicking(job.place())) return;
		TransmitterBlockEntity found = Bases.radio(job.level(), job.place(), post);
		if (found == null) {
			looked++;
			return;
		}
		radio = found.getBlockPos().immutable();
		origin = found.origin().immutable();
		job.move(origin());
	}

	/** At one of the posts of the place, where nobody sees it. */
	private Mob man(EntityType<?> type) {
		ServerLevel level = job.level();
		// Not up the tower either: there is room for one.
		if (stands.isEmpty() && machine() instanceof TransmitterBlockEntity one) stands = one.stands().stream().filter(stand -> stand.guard() != Post.Guard.FURY && (one.layout() == null || stand.radius() > 1)).toList();
		if (stands.isEmpty()) return come(type);
		List<Layout.Stand> all = stands, own = all.stream().filter(one -> Garrison.type(one.guard()) == type).toList();
		if (!own.isEmpty() && tried % 2 == 0) all = own;
		Layout.Stand station = all.get(level.getRandom().nextInt(all.size()));
		BlockPos at = radio.offset(station.at());
		Vec3 spot = Garrison.spot(level, Vec3.atBottomCenterOf(at), 0, 4, 12);
		Mob one = spot == null || Sites.isSeen(level, spot) ? null : job.put(type, false, spot, at, Math.max(4, station.radius()));
		// Where one can go unseen, they see no better than those who live there.
		if (one instanceof HydraAgent agent && rooms() != null) agent.watches(List.of());
		if (one == null && ++tried > INSIDE) one = come(type);
		return one;
	}

	/** From outside, to where it happens; or out of another room, where that would be two floors away. */
	protected Mob come(EntityType<?> type) {
		if (!job.level().isPositionEntityTicking(origin)) return null;
		HydraBaseRooms rooms = rooms();
		if (rooms == null) return job.put(type, false, Sites.unseen(job.level(), origin, 0, Math.PI, OUTSIDE, FAR), origin, 8);
		Vec3 at = inside(rooms);
		if (at == null) at = Sites.unseen(job.level(), origin, Math.atan2(rooms.south().getZ(), rooms.south().getX()), WIDE, GATE, FAR);
		return at == null ? null : job.put(type, false, at, BlockPos.containing(at), 12);
	}

	private Vec3 inside(HydraBaseRooms rooms) {
		List<BlockPos> all = new ArrayList<>(rooms.inside());
		Collections.shuffle(all, new java.util.Random(job.level().getRandom().nextLong()));
		for (BlockPos room : all) {
			Vec3 middle = Vec3.atBottomCenterOf(room);
			if (job.nearest(middle, CLOSE) != null || job.nearest(middle, USEFUL) == null) continue;
			Vec3 at = Garrison.spot(job.level(), middle, 0, 1.8, 6);
			if (at != null && !Sites.isSeen(job.level(), at)) return at;
		}
		return null;
	}

	@Override
	public boolean lost() {
		return looked >= LOOKS;
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = new CompoundTag();
		muster.save(saved);
		if (radio == null) return saved;
		saved.putLong("radio", radio.asLong());
		saved.putLong("origin", origin.asLong());
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		muster.load(saved);
		radio = saved.getLong("radio").map(BlockPos::of).orElse(null);
		if (radio != null) origin = saved.getLong("origin").map(BlockPos::of).orElse(radio.subtract(post.at));
	}
}
