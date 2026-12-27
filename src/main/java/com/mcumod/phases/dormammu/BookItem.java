package com.mcumod.phases.dormammu;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Read to the end, it is learnt for good, see {@link BookPowers}. It is not used up: somebody else can read it. */
public class BookItem extends Item {

	public BookItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!BookPowers.hasLearnt(player)) {
			player.startUsingItem(hand);
			return InteractionResult.CONSUME;
		}
		if (player instanceof ServerPlayer server) {
			server.sendSystemMessage(Component.translatable("message.mcu.book_known"));
			tell(server, player.getItemInHand(hand));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return BookRules.READS;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
		if (!(level instanceof ServerLevel server) || left % BookRules.PAGE != 0) return;
		server.playSound(null, user.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
		server.sendParticles(ParticleTypes.ENCHANT, user.getX(), user.getEyeY() + 0.3, user.getZ(), 12, 0.4, 0.3, 0.4, 0.5);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer player && BookPowers.learn(player)) {
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.6f);
			player.sendSystemMessage(Component.translatable("message.mcu.book_learnt"));
			tell(player, stack);
		}
		return stack;
	}

	/** What they can do with it now, and what it still waits for. */
	private static void tell(ServerPlayer player, ItemStack book) {
		player.getCooldowns().addCooldown(book, BookRules.SAID);
		if (!HeroPowers.has(player, MysticAbilities.PATH)) player.sendSystemMessage(Component.translatable("message.mcu.book_path"));
		boolean any = false;
		for (AbilityId id : new AbilityId[]{BookPowers.REWIND, BookPowers.LOOP}) {
			boolean ready = BookPowers.isReady(player, id);
			any |= ready;
			Component name = Component.translatable("skill.mcu." + id.path());
			player.sendSystemMessage(ready ? Component.translatable("message.mcu.book_ready", name)
					: Component.translatable("message.mcu.book_level", name, id.equals(BookPowers.REWIND) ? BookRules.REWIND_LEVEL : BookRules.LOOP_LEVEL));
		}
		if (any) player.sendSystemMessage(Component.translatable("message.mcu.book_keys"));
	}
}
