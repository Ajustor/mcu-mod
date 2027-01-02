package com.mcumod.phases.multiverse;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.stark.power.MachineBuffer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Three universes: the same worlds, grown from other seeds, each with six stones of its own. */
public final class MultiverseModule {

	public static final Block BREACHER = block();
	public static final BlockEntityType<BreacherBlockEntity> BREACHER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("universe_breacher"),
			FabricBlockEntityTypeBuilder.create(BreacherBlockEntity::new, BREACHER).build());

	/** Never saved: none outlives the game. */
	public static final EntityType<SkyRift> SKY_RIFT = sky();

	private static EntityType<SkyRift> sky() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id("sky_rift"));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<SkyRift>of(SkyRift::new, MobCategory.MISC).sized(4f, 4f).clientTrackingRange(14).fireImmune().noSave().noSummon().build(key));
	}

	private MultiverseModule() {
	}

	private static Block block() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id("universe_breacher"));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, new BreacherBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4f, 12f)
				.requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion().lightLevel(s -> s.getValue(BreacherBlock.RUNNING) ? 13 : 3).setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id("universe_breacher"));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, ItemHints.hint(new Item.Properties().rarity(Rarity.RARE), "universe_breacher").setId(item).useBlockDescriptionPrefix()));
		return block;
	}

	public static void register() {
		MachineBuffer.register(BREACHER_ENTITY);
		Universes.register();
		Rifts.register();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BreacherBlockEntity.forget());
		PayloadTypeRegistry.clientboundPlay().register(BreacherPayload.TYPE, BreacherPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BreacherPayload.Wish.TYPE, BreacherPayload.Wish.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BreacherPayload.Wish.TYPE, (payload, context) -> BreacherBlockEntity.wished(context.player(), payload));
		// Before anybody joins: they may have left the game from one of them.
		ServerLifecycleEvents.SERVER_STARTED.register(Universes::reopen);
		ServerTickEvents.END_SERVER_TICK.register(Universes::openAsked);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (Universes.of(from) != Universes.of(to)) player.sendOverlayMessage(Component.translatable("message.mcu.universe", Universes.of(to) + 1));
		});
	}
}
