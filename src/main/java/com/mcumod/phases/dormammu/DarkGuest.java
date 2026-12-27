package com.mcumod.phases.dormammu;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

/** Where somebody who went into the Dark Dimension came from, and which way they looked. Kept until they are back. */
public record DarkGuest(GlobalPos from, float yaw) {

	public static final Codec<DarkGuest> CODEC = RecordCodecBuilder.create(i -> i.group(
			GlobalPos.CODEC.fieldOf("from").forGetter(DarkGuest::from),
			Codec.FLOAT.fieldOf("yaw").forGetter(DarkGuest::yaw)).apply(i, DarkGuest::new));
}
