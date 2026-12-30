package com.mcumod.phases.contract;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * All that a client is told of contracts, its own player's only: see {@link Contracts#view}. What a contract says is in the registry, by its id.
 *
 * @param offers     of today, without those already taken; none for whoever nobody gives work yet
 * @param renewed    the game time at which there are others
 * @param current    the one they are on
 * @param invitation of somebody else, waiting for an answer
 */
public record ContractView(List<Offer> offers, long renewed, Optional<Current> current, Optional<Invitation> invitation) {

	public static final ContractView NONE = new ContractView(List.of(), 0, Optional.empty(), Optional.empty());

	/** @param open whether they are trusted enough: {@link ContractRules#trust} says how much it takes */
	public record Offer(String contract, int rank, boolean open) {
		static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Offer::contract, ByteBufCodecs.VAR_INT, Offer::rank, ByteBufCodecs.BOOL, Offer::open, Offer::new);
	}

	/**
	 * @param there   whether one of them has reached the place
	 * @param goal    where to go now, in the overworld; its height is only right once somebody is near
	 * @param task    the key of what to do now, given {@code count} and {@code total}
	 * @param total   0 when there is nothing to count
	 * @param members their names, whoever has left the game too
	 * @param until   the game time at which it is lost
	 * @param rival   whether they are there to stop those it was given to: all of the above is then theirs, not of the others
	 */
	public record Current(String contract, boolean there, BlockPos goal, String task, int count, int total, List<String> members, long until, boolean rival) {
		static final StreamCodec<ByteBuf, Current> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Current::contract, ByteBufCodecs.BOOL, Current::there, BlockPos.STREAM_CODEC, Current::goal, ByteBufCodecs.STRING_UTF8, Current::task,
				ByteBufCodecs.VAR_INT, Current::count, ByteBufCodecs.VAR_INT, Current::total, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Current::members,
				ByteBufCodecs.VAR_LONG, Current::until, ByteBufCodecs.BOOL, Current::rival, Current::new);
	}

	/**
	 * @param joins whether saying yes also means joining the side it is for
	 * @param until the game time at which it is too late
	 * @param rival whether they are called to stop it
	 */
	public record Invitation(String contract, String from, boolean joins, long until, boolean rival) {
		static final StreamCodec<ByteBuf, Invitation> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Invitation::contract, ByteBufCodecs.STRING_UTF8, Invitation::from,
				ByteBufCodecs.BOOL, Invitation::joins, ByteBufCodecs.VAR_LONG, Invitation::until, ByteBufCodecs.BOOL, Invitation::rival, Invitation::new);
	}

	public static final StreamCodec<ByteBuf, ContractView> STREAM_CODEC = StreamCodec.composite(
			Offer.CODEC.apply(ByteBufCodecs.list()), ContractView::offers, ByteBufCodecs.VAR_LONG, ContractView::renewed,
			ByteBufCodecs.optional(Current.CODEC), ContractView::current, ByteBufCodecs.optional(Invitation.CODEC), ContractView::invitation, ContractView::new);
}
