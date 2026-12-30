package com.mcumod.phases.contract;

import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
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

	protected final Muster muster;
	protected final Post post;
	/** Where its radio is: null until it was found. */
	protected BlockPos radio;
	private int looked, tried;

	BaseErrand(Job job) {
		super(job);
		muster = new Muster(job);
		post = Bases.post(job.contract());
	}

	protected BlockPos origin() {
		return radio.subtract(post.at);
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
		job.move(origin());
	}

	/** At one of the posts of the place, where nobody sees it. */
	private Mob man(EntityType<?> type) {
		ServerLevel level = job.level();
		List<Post.Station> all = post.stations.stream().filter(one -> one.guard() != Post.Guard.FURY).toList();
		List<Post.Station> own = all.stream().filter(one -> Garrison.type(one.guard()) == type).toList();
		if (!own.isEmpty() && tried % 2 == 0) all = own;
		Post.Station station = all.get(level.getRandom().nextInt(all.size()));
		BlockPos at = origin().offset(station.at());
		Vec3 spot = Garrison.spot(level, Vec3.atBottomCenterOf(at), 0, 4, 12);
		Mob one = spot == null || Sites.isSeen(level, spot) ? null : job.put(type, false, spot, at, Math.max(4, station.radius()));
		if (one == null && ++tried > INSIDE) one = come(type);
		return one;
	}

	/** From outside, to where it happens. */
	protected Mob come(EntityType<?> type) {
		BlockPos origin = origin();
		return job.level().isPositionEntityTicking(origin) ? job.put(type, false, Sites.unseen(job.level(), origin, 0, Math.PI, OUTSIDE, FAR), origin, 8) : null;
	}

	@Override
	public boolean lost() {
		return looked >= LOOKS;
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = new CompoundTag();
		muster.save(saved);
		if (radio != null) saved.putLong("radio", radio.asLong());
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		muster.load(saved);
		radio = saved.getLong("radio").map(BlockPos::of).orElse(null);
	}
}
