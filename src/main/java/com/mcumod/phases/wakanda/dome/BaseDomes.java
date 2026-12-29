package com.mcumod.phases.wakanda.dome;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.energy.DomeGrounds;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/** The generators players own: where they stand, that no dome outlives its own, and who hears of it when one falls. Ids are frozen. */
public final class BaseDomes {

	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("base_dome_generator"));
	/** Hard as the one of the city, but for those who may take it ({@link BaseDomeBlock}). */
	public static final Block GENERATOR = Registry.register(BuiltInRegistries.BLOCK, KEY, new BaseDomeBlock(BlockBehaviour.Properties.of().setId(KEY).mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3600000f)
			.noOcclusion().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(BaseDomeBlock.ON) ? 12 : s.getValue(BaseDomeBlock.REACTOR) ? 6 : 0)));
	public static final Item ITEM = item();
	public static final BlockEntityType<BaseDomeBlockEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("base_dome_generator"),
			FabricBlockEntityTypeBuilder.create(BaseDomeBlockEntity::new, GENERATOR).build());

	/** Where one stands, and whose it is: known even when its place is not loaded. */
	private record Base(BlockPos source, UUID owner) {
		static final Codec<Base> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("source").forGetter(Base::source), UUIDUtil.CODEC.fieldOf("owner").forGetter(Base::owner)).apply(i, Base::new));
	}

	private static final AttachmentType<List<Base>> BASES = AttachmentRegistry.create(McuMod.id("base_domes"), b -> b.persistent(Base.CODEC.listOf()));
	private static final int ROUND = 20;

	/** What Shuri asks for another one, with a Stark circuit, which holds one more. */
	public static final int INGOTS = 15;

	private BaseDomes() {
	}

	private static Item item() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id("base_dome_generator"));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(GENERATOR, new Item.Properties().setId(key).useBlockDescriptionPrefix().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
	}

	public static void register() {
		BaseDomePayloads.register();
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % ROUND == 0) sweep(level);
		});
		// A creative hand asks nobody how hard a block is.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
			if (!state.is(GENERATOR) || !(entity instanceof BaseDomeBlockEntity generator) || generator.mayUse(player)) return true;
			if (player instanceof ServerPlayer server) generator.open(server); // says whose it is
			return false;
		});
		EnergyDomes.FELL.register(BaseDomes::fell);
	}

	/** Whoever may change the world with commands. */
	public static boolean isOperator(Player player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private static List<Base> all(ServerLevel level) {
		List<Base> bases = level.getAttached(BASES);
		return bases == null ? List.of() : bases;
	}

	/** Remembers it. */
	static void keep(ServerLevel level, BlockPos source, UUID owner) {
		Base base = new Base(source.immutable(), owner);
		if (all(level).contains(base)) return;
		List<Base> bases = new ArrayList<>(all(level));
		bases.removeIf(other -> other.source.equals(source));
		bases.add(base);
		level.setAttached(BASES, List.copyOf(bases));
	}

	/** Its dome goes with it. */
	static void gone(ServerLevel level, BlockPos source) {
		EnergyDomes.remove(level, source);
		DomeGrounds.forget(level, source);
		List<Base> bases = new ArrayList<>(all(level));
		if (bases.removeIf(base -> base.source.equals(source))) level.setAttached(BASES, List.copyOf(bases));
	}

	/** Some commands take a block away without a word. */
	private static void sweep(ServerLevel level) {
		for (Base base : all(level)) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(base.source.getX() >> 4, base.source.getZ() >> 4);
			if (chunk != null && !chunk.getBlockState(base.source).is(GENERATOR)) gone(level, base.source);
		}
	}

	/** What keeps a dome from standing there, null if nothing does. */
	static Component inTheWay(ServerLevel level, BlockPos source, int radius) {
		Vec3 centre = Vec3.atCenterOf(source);
		for (EnergyDome other : EnergyDomes.all(level)) {
			if (other.source().equals(source) || !BaseDomeRules.clash(centre, radius, other.centre(), other.radius())) continue;
			boolean base = all(level).stream().anyMatch(one -> one.source.equals(other.source()));
			if (base && !other.powered()) continue; // it is out: it will be the one to give way
			int room = (int) Math.floor(centre.distanceTo(other.centre()) - other.radius() - BaseDomeRules.APART);
			return room >= BaseDomeRules.LEAST ? Component.translatable("message.mcu.base_dome_close", Math.min(room, BaseDomeRules.MOST)) : Component.translatable("message.mcu.base_dome_too_close");
		}
		return null;
	}

	static void tell(ServerLevel level, UUID owner, Component what) {
		ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
		if (player != null) player.sendSystemMessage(what);
	}

	/** Its owner hears of it wherever they are. */
	private static void fell(ServerLevel level, EnergyDome dome) {
		for (Base base : all(level)) if (base.source.equals(dome.source())) {
			ServerPlayer owner = level.getServer().getPlayerList().getPlayer(base.owner);
			if (owner == null) return;
			int back = Math.round(dome.rules().absence() / 20f);
			Alerts.send(owner, new Alert(Component.translatable("alert.mcu.base_dome"), Component.translatable("alert.mcu.base_dome.text", base.source.getX(), base.source.getZ(), back), Alert.HOSTILE,
					SoundEvents.BEACON_DEACTIVATE, 140));
			return;
		}
	}
}
