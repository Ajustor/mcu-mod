package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a JARVIS server knows on its network. */
public enum DeviceKind implements StringRepresentable {

	/** Another server: only the oldest of them works. */
	SERVER,
	SPEAKER, RELAY, SENSOR,
	/** A suit charging station plugged into the network: it is read as it is, without a sensor. */
	STATION,
	/** A suit-up platform, likewise. */
	PLATFORM,
	/** The ring one walks through, likewise. */
	RING,
	/** The ramp of the pod of the Mark VII, likewise. */
	POD_STATION,
	/** A production line of suits, likewise. */
	LINE,
	/** Where things are made for the base, likewise. */
	WORKSHOP;

	public static final com.mojang.serialization.Codec<DeviceKind> CODEC = StringRepresentable.fromEnum(DeviceKind::values);
	public static final StreamCodec<ByteBuf, DeviceKind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], DeviceKind::ordinal);

	/** Its owner gives it a name. */
	public boolean isNamed() {
		return isSmall() || dresses();
	}

	/** They count together among the {@link JarvisRules#DEVICES} of a server. */
	boolean isSmall() {
		return this == RELAY || this == SENSOR;
	}

	/** It puts one of the first suits on somebody. */
	public boolean dresses() {
		return this == PLATFORM || this == RING;
	}

	/** It has something to say when it is asked. */
	public boolean isRead() {
		return this == SENSOR || this == WORKSHOP || holdsSuit();
	}

	/** A suit can be in there. */
	public boolean holdsSuit() {
		return this == STATION || dresses() || this == POD_STATION || this == LINE;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
