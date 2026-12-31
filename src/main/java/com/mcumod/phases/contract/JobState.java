package com.mcumod.phases.contract;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;

/**
 * A {@link Job} as it is saved with its level.
 *
 * @param accepted when, in game time
 * @param arrived  when somebody was there, {@link ContractRules#NEVER} until then
 * @param settled  whether its exact place is known
 * @param helpers  of their own side, still to come
 * @param people   there for it, loaded or not. Whoever says so and is not on it goes away
 * @param errand   what is particular to its kind
 * @param rivals   of the other side, there to stop it
 * @param disputed when the first of them came, {@link ContractRules#NEVER} until then
 */
public record JobState(UUID id, String contract, long accepted, long arrived, BlockPos place, boolean settled, int helpers, List<Member> members, List<Roster.Person> people, int fallen, CompoundTag errand,
		List<Member> rivals, long disputed) {

	public record Member(UUID id, String name) {
		static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id), Codec.STRING.fieldOf("name").forGetter(Member::name)).apply(i, Member::new));
	}

	public static final Codec<JobState> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(JobState::id),
			Codec.STRING.fieldOf("contract").forGetter(JobState::contract),
			Codec.LONG.fieldOf("accepted").forGetter(JobState::accepted),
			Codec.LONG.fieldOf("arrived").forGetter(JobState::arrived),
			BlockPos.CODEC.fieldOf("place").forGetter(JobState::place),
			Codec.BOOL.fieldOf("settled").forGetter(JobState::settled),
			Codec.INT.optionalFieldOf("helpers", 0).forGetter(JobState::helpers),
			Member.CODEC.listOf().fieldOf("members").forGetter(JobState::members),
			Roster.Person.CODEC.listOf().fieldOf("people").forGetter(JobState::people),
			Codec.INT.fieldOf("fallen").forGetter(JobState::fallen),
			CompoundTag.CODEC.fieldOf("errand").forGetter(JobState::errand),
			Member.CODEC.listOf().optionalFieldOf("rivals", List.of()).forGetter(JobState::rivals),
			Codec.LONG.optionalFieldOf("disputed", ContractRules.NEVER).forGetter(JobState::disputed)).apply(i, JobState::new));
}
