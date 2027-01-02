package com.mcumod.phases.phase3.nidavellir;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Nidavellir, the ring the dwarves built around a dying star. Only Eitri is left; the weapons of Thor are forged there. */
public final class Nidavellir {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("nidavellir"));
	private static final int G = NidavellirPlan.GROUND;
	/** Facing the crucible and the star. */
	private static final float NORTH = 180f;
	public static final BlockPos ARRIVAL = new BlockPos(0, G, NidavellirPlan.FORGE_Z + 6);
	public static final BlockPos CRUCIBLE = new BlockPos(0, G + 1, NidavellirPlan.CRUCIBLE_Z);
	static final RealmKeeper.Post EITRI = new RealmKeeper.Post(Asgardian.Role.EITRI, new BlockPos(7, G, NidavellirPlan.FORGE_Z), 0, 90f);
	private static final RealmKeeper KEEPER = new RealmKeeper(KEY, ARRIVAL, NORTH, () -> NidavellirBlocks.STEEL.defaultBlockState(),
			"message.mcu.nidavellir_caught", List.of(EITRI), List.of());

	private Nidavellir() {
	}

	public static void register() {
		NidavellirBlocks.bootstrap();
		CrucibleMenu.bootstrap();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("nidavellir"), NidavellirGenerator.CODEC);
		Realms.register(new Realm(McuMod.id("nidavellir"), KEY, level -> new PortalMark(GlobalPos.of(KEY, ARRIVAL), NORTH)));
		KEEPER.register();
	}

	public static boolean isNidavellir(Level level) {
		return Universes.is(level, KEY);
	}
}
