package com.mcumod.phases.loki;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/**
 * The look somebody has borrowed.
 *
 * @param type  of the creature it was taken from
 * @param held  what that one had in the hand
 * @param side  of the soldier it was taken from, see {@code Side}: all of those are fooled. Empty for anything else
 * @param since when, by the time of the game
 * @param until when they are themselves again
 */
public record Face(Identifier type, ItemStack held, String side, long since, long until) {

	public static final StreamCodec<RegistryFriendlyByteBuf, Face> STREAM_CODEC = StreamCodec.composite(Identifier.STREAM_CODEC, Face::type,
			ItemStack.OPTIONAL_STREAM_CODEC, Face::held, ByteBufCodecs.STRING_UTF8, Face::side, ByteBufCodecs.VAR_LONG, Face::since, ByteBufCodecs.VAR_LONG, Face::until, Face::new);

	public EntityType<?> entity() {
		return BuiltInRegistries.ENTITY_TYPE.getValue(type);
	}
}
