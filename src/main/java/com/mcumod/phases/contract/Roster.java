package com.mcumod.phases.contract;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** Those who are there for one contract, and those of them who fell. Nobody else's death counts, nor what came before. */
public final class Roster {

	/**
	 * @param wanted whether the contract is about them; the others only came to help
	 * @param at     where they were last seen, as a packed block
	 */
	public record Person(UUID id, boolean wanted, long at) {
		static final Codec<Person> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Person::id),
				Codec.BOOL.optionalFieldOf("wanted", true).forGetter(Person::wanted),
				Codec.LONG.fieldOf("at").forGetter(Person::at)).apply(i, Person::new));
	}

	private final Map<UUID, Person> people = new LinkedHashMap<>();
	private int fallen;

	public Roster() {
	}

	public Roster(List<Person> people, int fallen) {
		for (Person one : people) this.people.put(one.id(), one);
		this.fallen = fallen;
	}

	public List<Person> people() {
		return List.copyOf(people.values());
	}

	public boolean has(UUID one) {
		return people.containsKey(one);
	}

	public void enlist(UUID one, boolean wanted, long at) {
		people.put(one, new Person(one, wanted, at));
	}

	public void seen(UUID one, long at) {
		people.computeIfPresent(one, (id, before) -> before.at() == at ? before : new Person(id, before.wanted(), at));
	}

	/** @return whether that one was wanted, and had not fallen yet */
	public boolean fell(UUID one) {
		Person person = people.remove(one);
		if (person == null || !person.wanted()) return false;
		fallen++;
		return true;
	}

	public int fallen() {
		return fallen;
	}

	/** Of those who are wanted. */
	public int left() {
		return (int) people.values().stream().filter(Person::wanted).count();
	}
}
