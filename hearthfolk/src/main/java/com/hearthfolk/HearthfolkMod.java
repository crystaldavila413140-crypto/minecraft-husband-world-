package com.hearthfolk;

import com.hearthfolk.registry.ModBlocks;
import com.hearthfolk.registry.ModEntities;
import com.hearthfolk.registry.ModItems;
import com.hearthfolk.registry.ModTabs;
import com.hearthfolk.world.ModStructures;
import com.hearthfolk.raid.RaidManager;
import com.hearthfolk.registry.Handbook;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.hearthfolk.entity.HearthmanEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Hearthfolk - a cozy family mod. */
public class HearthfolkMod implements ModInitializer {
	public static final String MOD_ID = "hearthfolk";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModEntities.init();
		ModBlocks.init();
		ModItems.init();
		ModTabs.init();
		ModStructures.init();
		com.hearthfolk.net.HearthNet.init();
		com.hearthfolk.world.RoadFeature.init();
		// a stalker follows his player through portals and after respawns, like a loyal dog
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
				HearthmanEntity.followAcross(player, origin));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
				HearthmanEntity.followAcross(newPlayer, oldPlayer.serverLevel()));
		RaidManager.init();
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register(com.hearthfolk.entity.Kidnap::allowDeath);
		// travellers set out along the village roads now and then
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.getGameTime() % 600 != 0 || !level.isDay() || level.players().isEmpty()) return;
			if (level.random.nextInt(2) != 0) return;
			ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
			com.hearthfolk.world.RoadFeature.spawnTraveler(level, p);
		});
		// fairy caravans set out from Fairy Glen with soup to trade
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.getGameTime() % 1200 != 0 || !level.isDay() || level.players().isEmpty()) return;
			if (level.random.nextInt(2) != 0) return;
			ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
			com.hearthfolk.world.RoadFeature.spawnFairyCaravan(level, p);
		});
		// Bramble Bandits ambush the roads now and then
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.getGameTime() % 400 != 0 || level.players().isEmpty()) return;
			if (level.random.nextInt(3) != 0) return;
			ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
			if (p.isCreative() || p.isSpectator()) return;
			com.hearthfolk.world.RoadFeature.spawnBandits(level, p);
		});
		// soft pink rain: when it rains over Maple Hollow, petals drift down around every player
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.getGameTime() % 8 != 0 || !level.isRaining()) return;
			for (ServerPlayer p : level.players()) {
				BlockPos head = p.blockPosition();
				if (!level.getBiome(head).is(com.hearthfolk.world.MapleRegion.MAPLE_HOLLOW)) continue;
				if (!level.canSeeSky(head)) continue;
				level.sendParticles(ParticleTypes.CHERRY_LEAVES, p.getX(), p.getY() + 6.0, p.getZ(), 14, 7.0, 1.5, 7.0, 0.02);
			}
		});
		// every player gets the Hearthfolk Handbook the first time they join
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			net.minecraft.server.level.ServerPlayer p = handler.getPlayer();
			if (p.getTags().contains("hearthfolk_handbook")) return;
			p.addTag("hearthfolk_handbook");
			ItemStack book = Handbook.create();
			if (!p.getInventory().add(book)) p.drop(book, false);
		});
		// tap a maple log with a glass bottle to collect sap
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!held.is(Items.GLASS_BOTTLE) || player.isSpectator()) return InteractionResult.PASS;
			if (!world.getBlockState(hit.getBlockPos()).is(ModBlocks.MAPLE_LOG)) return InteractionResult.PASS;
			if (player.getCooldowns().isOnCooldown(Items.GLASS_BOTTLE)) return InteractionResult.PASS;
			if (world.isClientSide) return InteractionResult.SUCCESS;
			player.getCooldowns().addCooldown(Items.GLASS_BOTTLE, 40);
			if (world.random.nextInt(3) != 0) {
				player.displayClientMessage(Component.literal("The sap is slow today...").withStyle(ChatFormatting.GRAY), true);
				return InteractionResult.SUCCESS;
			}
			world.playSound(null, hit.getBlockPos(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0f, 1.0f);
			if (!player.getAbilities().instabuild) held.shrink(1);
			ItemStack sap = new ItemStack(ModItems.MAPLE_SAP);
			if (!player.getInventory().add(sap)) player.drop(sap, false);
			player.displayClientMessage(Component.literal("You tapped some maple sap!").withStyle(ChatFormatting.GOLD), true);
			return InteractionResult.SUCCESS;
		});
		LOGGER.info("Hearthfolk loaded - the hearth is warm!");
	}
}
