package com.mcumod.phases.rival;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import java.util.Arrays;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;

/** Who comes for whom, and where he waits in the end. */
public enum RivalKind {

	CROSSBONES("crossbones", Serum.PATH, "mcu:hydra_fortress", 0xC8342C, () -> RivalEntities.CROSSBONES),
	WHIPLASH("whiplash", HeroProfile.IRON_MAN, "mcu:drone_factory", 0x6FD6FF, () -> RivalEntities.WHIPLASH),
	MORDO("mordo", MysticAbilities.PATH, "mcu:sanctum", 0x5FBF6A, () -> RivalEntities.MORDO),
	ABOMINATION("abomination", HulkAbilities.PATH, "mcu:mjolnir_crater", 0x9A8F5A, () -> RivalEntities.ABOMINATION),
	KILLMONGER("killmonger", PantherAbilities.PATH, "mcu:vibranium_meteorite", 0xE3B23C, () -> RivalEntities.KILLMONGER);

	private final String id, path, lair;
	private final int light;
	private final Supplier<EntityType<? extends Rival>> type;

	RivalKind(String id, String path, String lair, int light, Supplier<EntityType<? extends Rival>> type) {
		this.id = id;
		this.path = path;
		this.lair = lair;
		this.light = light;
		this.type = type;
	}

	public String id() {
		return id;
	}

	/** Of the hero he is the rival of. */
	public String path() {
		return path;
	}

	/** Near what the duel takes place. */
	public String lair() {
		return lair;
	}

	public int light() {
		return light;
	}

	public EntityType<? extends Rival> type() {
		return type.get();
	}

	/** What the missions call what happens with him: a meeting he left, the trial of his hero, his fall. */
	public String met() {
		return "mcu:" + id + "_met";
	}

	public String again() {
		return "mcu:" + id + "_again";
	}

	public String trial() {
		return "mcu:" + id + "_trial";
	}

	public String beaten() {
		return "mcu:" + id + "_beaten";
	}

	public static RivalKind byId(String id) {
		return Arrays.stream(values()).filter(one -> one.id.equals(id)).findFirst().orElse(null);
	}
}
