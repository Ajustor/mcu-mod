package com.mcumod.phases.contract;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What happens on the spot, one class for each {@link Contract.Kind}: {@link #register} it, and its contracts are offered.
 *
 * <p>The {@link Job} does all the rest: the place, the players, the time they have, the pay, saving, and sending everybody home however it ends. An
 * errand is made anew, then {@link #load}ed, when the world is opened again; it keeps nothing but what it {@link #save}s, and asks the job for whoever
 * is there. Its people only ever come through {@link Job#send} or {@link Job#enlist}, or they would be left behind.
 *
 * <ul>
 * <li>One that ends elsewhere than it began (retrieve): change what {@link #goal} says once the thing is found; {@link #finished} when it is brought there.
 * <li>One in a base that exists (sabotage, extraction): a {@link Type#place} of its own; send in its people from {@link #tick}, look at the machine of the base there.
 * <li>One that comes in waves (defence): {@link #tick} sends the next one once {@link Roster#left} is 0; {@link #total} counts them all.
 * </ul>
 */
public abstract class Errand {

	/** Of a kind. */
	@FunctionalInterface
	public interface Type {

		Errand make(Job job);

		/**
		 * Where it takes place, asked once as somebody accepts. No land may be made to find it: the job looks for the exact ground later, when it is there.
		 *
		 * @return null when there is no such place, and it is refused
		 */
		default BlockPos place(ServerLevel level, Vec3 from, Contract contract, double near, double far) {
			return contract.where().equals(Contract.WILD) ? Sites.wild(level, from, near, far) : null;
		}

		/** Not in a peaceful world. */
		default boolean fights() {
			return true;
		}

		/** Whether this world has all it takes: it is not offered otherwise. */
		default boolean isPossible(Contract contract) {
			return true;
		}

		/** Whether the other side may be called to stop it: then the errand says what they have to do, and when they have done it. */
		default boolean mayBeDisputed(Contract contract) {
			return false;
		}

		/** Whether there may be such a place around: asked every second, so nothing is looked for. */
		default boolean mayBe(ServerLevel level, Vec3 from, Contract contract) {
			return true;
		}
	}

	private static final Map<Contract.Kind, Type> TYPES = new EnumMap<>(Contract.Kind.class);

	public static void register(Contract.Kind kind, Type type) {
		TYPES.put(kind, type);
	}

	/** Null for a kind nobody plays yet. */
	static Type type(Contract.Kind kind) {
		return TYPES.get(kind);
	}

	protected final Job job;

	protected Errand(Job job) {
		this.job = job;
	}

	/** Somebody is there: nobody joins any more, {@link Job#players} is final. Once. */
	public void arrive() {
	}

	/** Whether what they come for is there: nobody has arrived before that. */
	public boolean ready() {
		return true;
	}

	/** Every tick from the moment its place is loaded for the first time, before anybody is there and until the end. The place may not be loaded any more. */
	public abstract void tick();

	/** One of its people fell, or is nowhere to be found any more. */
	public void fell(UUID one) {
	}

	/** One of the players, a rival too, on the spot, uses something that is there for it. @return whether that did something */
	public boolean use(ServerPlayer player, Entity what) {
		return false;
	}

	/** One of the players uses the radio of a base, wherever it is. @return whether it is this one's: nothing else happens then */
	public boolean use(ServerPlayer player, BlockPos radio) {
		return false;
	}

	/** One of the players, a rival too, lets go of what they carry. */
	public void drop(ServerPlayer player) {
	}

	/** Where the players have to go now. */
	public BlockPos goal() {
		return job.place();
	}

	/** The key of what they have to do now, given {@link #count} and {@link #total}. */
	public String task() {
		return "contract.mcu.task." + job.contract().kind().id() + (job.isThere() ? ".there" : ".go");
	}

	/** Where what it is about is by now: whoever is there has arrived. */
	public BlockPos heart() {
		return job.place();
	}

	/** {@link #goal} for the rivals. */
	public BlockPos rivalGoal() {
		return heart();
	}

	/** {@link #task} for the rivals. */
	public String rivalTask() {
		return "contract.mcu.task." + job.contract().kind().id() + ".rival" + (job.isDisputed() ? ".there" : ".go");
	}

	public int count() {
		return job.roster().fallen();
	}

	/** 0 when there is nothing to count. */
	public abstract int total();

	/** Only asked once somebody is there. They are paid as soon as one of them is alive to be. */
	public abstract boolean finished();

	/** Whether the rivals have done what they came for. */
	public boolean stopped() {
		return false;
	}

	/** Whether it cannot be done any more. */
	public boolean lost() {
		return false;
	}

	/** It is over, whichever way. Its people leave by themselves; whatever else it put there goes now, or by itself if that is not loaded. */
	public void clean() {
	}

	public CompoundTag save() {
		return new CompoundTag();
	}

	public void load(CompoundTag saved) {
	}
}
