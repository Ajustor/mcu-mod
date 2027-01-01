package com.mcumod.phases;

import com.mcumod.McuMod;
import com.mcumod.core.McuConfig;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.OpenStartPayload;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * What one begins the game as: an ordinary human, or a hero with everything their power depends on. {@link McuConfig}
 * says how it is decided, the game rule whether this world does it at all. Only newcomers are concerned.
 */
public final class StartingPower {

	/** Also offered by the game among the rules of a world being created. */
	public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
			.buildAndRegister(McuMod.id("starting_power"));

	private StartingPower() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> joined(connection.player));
	}

	private static void joined(ServerPlayer player) {
		String how = McuConfig.startingPower();
		if (how.equals(McuConfig.NONE) || !player.level().getGameRules().get(RULE)) return;
		if (isChoosing(player)) { // left before saying
			ask(player);
			return;
		}
		boolean isNew = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0 && HeroPowers.profile(player).paths().isEmpty();
		if (!isNew) return;
		if (how.equals(McuConfig.CHOICE)) {
			offer(player, false);
			return;
		}
		List<String> open = StartChoices.open(paths(), McuConfig.allStartingPowers());
		give(player, how.equals(McuConfig.RANDOM) ? open.get(player.getRandom().nextInt(open.size())) : how, true); // named: the will of whoever runs the server
	}

	private static List<String> paths() {
		return HeroPath.all().stream().map(HeroPath::id).toList();
	}

	/** What this player may answer now. */
	public static List<String> open(ServerPlayer player) {
		return StartChoices.open(paths(), McuConfig.allStartingPowers() || isFree(player));
	}

	/** An operator asked for all of them, and has not answered yet. */
	public static boolean isFree(ServerPlayer player) {
		return player.getAttachedOrElse(McuAttachments.CHOOSING_ANY, false);
	}

	private static void ask(ServerPlayer player) {
		ServerPlayNetworking.send(player, new OpenStartPayload(open(player)));
	}

	public static boolean isChoosing(ServerPlayer player) {
		return player.getAttachedOrElse(McuAttachments.CHOOSING_POWER, false);
	}

	/** Lets them choose, now or later. @param any also what is to be found in the world: an operator asked */
	public static void offer(ServerPlayer player, boolean any) {
		player.setAttached(McuAttachments.CHOOSING_POWER, true);
		if (any) player.setAttached(McuAttachments.CHOOSING_ANY, true);
		else player.removeAttached(McuAttachments.CHOOSING_ANY);
		ask(player);
	}

	/** Their answer, once: empty to stay human. What their screen would not let them click is not heard. */
	public static void choose(ServerPlayer player, String path) {
		if (!isChoosing(player) || !player.isAlive() || !StartChoices.allows(open(player), path)) return;
		player.setAttached(McuAttachments.CHOOSING_POWER, false);
		player.removeAttached(McuAttachments.CHOOSING_ANY);
		if (!path.isEmpty()) give(player, path, true);
	}

	/** The power and what it cannot do without, in the course of the game. Nothing for those who already have it. */
	public static void give(ServerPlayer player, String path) {
		give(player, path, false);
	}

	/** @param begins it is what they begin the game as: see {@link StartChoices#withSuit} */
	private static void give(ServerPlayer player, String path, boolean begins) {
		if (HeroPowers.profile(player).has(path) || HeroPowers.refuses(player, path)) return;
		if (path.equals(ThorAbilities.PATH)) {
			HeroProfile profile = HeroPowers.profile(player);
			player.setAttached(McuAttachments.HERO_PROFILE, profile.withValor(Math.max(profile.valor(), Worthiness.REQUIRED)));
		}
		HeroPowers.remember(player);
		boolean suit = StartChoices.withSuit(begins, player.getAttachedOrElse(McuAttachments.HAD_REACTOR, false)); // asked first: the reactor of the kit counts as well
		for (ItemStack stack : suit ? kit(path) : needs(path)) equip(player, stack);
		if (path.equals(Serum.PATH)) HeroPowers.inject(player, Serum.ERSKINE); // the kit is that of Captain America
		else HeroPowers.grantPath(player, path);
	}

	/** What comes with a power had later than at the start: the kit, but for Iron Man, whose suits are then his to build. */
	public static List<ItemStack> needs(String path) {
		return path.equals(HeroProfile.IRON_MAN) ? List.of(new ItemStack(Phase1Items.ARC_REACTOR)) : kit(path);
	}

	/** What one begins with. Also read by the client, to show what comes with each power. */
	public static List<ItemStack> kit(String path) {
		return switch (path) {
			case HeroProfile.IRON_MAN -> with(Phase1Suits.MARK_I, new ItemStack(Phase1Items.ARC_REACTOR)); // the next ones are theirs to build
			case SoldierAbilities.PATH -> with(Costumes.CAPTAIN_AMERICA, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
			case ThorAbilities.PATH -> with(Costumes.ASGARDIAN, new ItemStack(Phase1Items.MJOLNIR));
			case HulkAbilities.PATH -> List.of(); // it is in the blood
			case MysticAbilities.PATH -> with(Costumes.MYSTIC_ROBES, new ItemStack(Phase2Items.SLING_RING));
			case AgentAbilities.PATH -> with(Costumes.SHIELD_SUIT, new ItemStack(Phase2Items.SHIELD_BADGE),
					new ItemStack(Phase2Items.WIDOW_BITE), new ItemStack(Phase2Items.GRAPPLE_GUN), new ItemStack(Phase2Items.ICER));
			case PantherAbilities.PATH -> with(Phase3Suits.BLACK_PANTHER);
			case SpiderAbilities.PATH -> with(Phase3Suits.SPIDER_MAN, new ItemStack(Phase3Items.WEB_SHOOTERS));
			case AntAbilities.PATH -> with(Phase3Suits.ANT_MAN);
			case Octopus.PATH -> List.of(new ItemStack(OctopusItems.ARMS));
			case com.mcumod.phases.falcon.Falcon.PATH -> List.of(new ItemStack(com.mcumod.phases.falcon.FalconItems.WINGS));
			case com.mcumod.phases.loki.LokiPath.PATH -> with(Phase3Suits.LOKI, new ItemStack(com.mcumod.phases.story.item.StoryItems.LOKI_DAGGER), new ItemStack(com.mcumod.phases.story.item.StoryItems.LOKI_DAGGER));
			case com.mcumod.phases.chaos.ChaosPath.PATH -> with(Costumes.SCARLET_WITCH);
			case com.mcumod.phases.cosmic.CosmicPath.PATH -> with(Costumes.COSMIC);
			default -> List.of();
		};
	}

	private static List<ItemStack> with(SuitDefinition suit, ItemStack... items) {
		List<ItemStack> all = new ArrayList<>(List.of(items));
		all.addAll(pieces(suit));
		return all;
	}

	private static List<ItemStack> pieces(SuitDefinition suit) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) if (suit.pieces().contains(piece)) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
		return pieces;
	}

	/** Worn where it is worn if that place is free, in the inventory otherwise. */
	private static void equip(ServerPlayer player, ItemStack stack) {
		if (stack.has(DataComponents.EQUIPPABLE)) {
			EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
			if (slot.isArmor() && player.getItemBySlot(slot).isEmpty()) {
				player.setItemSlot(slot, stack);
				return;
			}
		}
		for (GearSlot slot : GearSlot.values()) {
			if (!slot.accepts(stack) || !Gear.get(player, slot).isEmpty()) continue;
			Gear.set(player, slot, stack);
			return;
		}
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}
}
