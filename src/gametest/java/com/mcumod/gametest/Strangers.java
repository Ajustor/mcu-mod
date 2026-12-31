package com.mcumod.gametest;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.authlib.services.response.NameAndId;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.Services;
import net.minecraft.server.players.ProfileResolver;

/** The accounts of the game, as Mojang's servers would tell of them. Those answer when they please, and not at all to a machine that shares its address with too many others. */
public final class Strangers {

	/** The only one there is. */
	static final String KNOWN = "jeb_";
	public static final String SKIN = "http://textures.minecraft.net/texture/6d63755f67616d6574657374";
	private static final NameAndId ONE = new NameAndId(UUID.nameUUIDFromBytes(KNOWN.getBytes(StandardCharsets.UTF_8)), KNOWN);

	private static final GameProfileRepository NAMES = new GameProfileRepository() {
		@Override
		public void findProfilesByNames(String[] names, ProfileLookupCallback callback) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Optional<NameAndId> findProfileByName(String name) {
			return name.equals(KNOWN) ? Optional.of(ONE) : Optional.empty();
		}
	};

	/** @param real whom anybody else is asked of, such as whose head lies about */
	private record Profiles(ProfileResolver real) implements ProfileResolver {
		@Override
		public Optional<GameProfile> fetchByName(String name) {
			return name.equals(KNOWN) ? fetchById(ONE.id()) : real.fetchByName(name);
		}

		@Override
		public Optional<GameProfile> fetchById(UUID id) {
			if (!id.equals(ONE.id())) return real.fetchById(id);
			String looks = "{\"timestamp\":0,\"profileId\":\"" + id.toString().replace("-", "") + "\",\"profileName\":\"" + KNOWN + "\",\"textures\":{\"SKIN\":{\"url\":\"" + SKIN + "\"}}}";
			Property textures = new Property("textures", Base64.getEncoder().encodeToString(looks.getBytes(StandardCharsets.UTF_8)));
			return Optional.of(new GameProfile(id, KNOWN, new PropertyMap(ImmutableMultimap.of("textures", textures))));
		}
	}

	private Strangers() {
	}

	public static Services instead(Services real) {
		return new Services(real.sessionService(), real.servicesKeySet(), NAMES, real.nameToIdCache(), new Profiles(real.profileResolver()));
	}
}
