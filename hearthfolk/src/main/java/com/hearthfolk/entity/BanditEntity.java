package com.hearthfolk.entity;

import com.hearthfolk.net.HearthNet;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A Bramble Bandit: a loose road ambusher with no camp. Goes for the player and for travellers (who run for it),
 * but can be bought off with a toll.
 */
public class BanditEntity extends Monster {
	private UUID tollPaid;
	private long tollUntil;
	private long nextBark;

	private static final String[] NAMES = {"Nettle", "Gorse", "Burr", "Thistle", "Sloe", "Briar", "Hob", "Knot", "Rook", "Ragwort"};

	public BanditEntity(EntityType<? extends BanditEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 22.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.FOLLOW_RANGE, 36.0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
		goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(10, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> true));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HearthmanEntity.class, 10, true, false,
				e -> e instanceof HearthmanEntity h && h.getJob() == Job.TRAVELER));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
										MobSpawnType spawnType, SpawnGroupData spawnGroupData) {
		int r = random.nextInt(3);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r == 0 ? Items.STONE_SWORD : r == 1 ? Items.STONE_AXE : Items.WOODEN_SWORD));
		setDropChance(EquipmentSlot.MAINHAND, 0.05f);
		return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return true;
	}

	public String callName() {
		return NAMES[Math.floorMod(getUUID().hashCode(), NAMES.length)] + " the Bandit";
	}

	@Override
	public void setTarget(LivingEntity target) {
		if (target instanceof Player p && p.getUUID().equals(tollPaid) && level().getGameTime() < tollUntil) return;
		super.setTarget(target);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof Player p && p.getUUID().equals(tollPaid)) tollUntil = 0;
		return super.hurt(source, amount);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide || tickCount % 40 != 0 || level().getGameTime() < nextBark) return;
		Player p = level().getNearestPlayer(this, 14.0);
		if (p == null || p.isCreative() || p.isSpectator()) return;
		RandomSource r = getRandom();
		if (getTarget() == p) {
			if (r.nextInt(3) != 0) return;
			bark(p, pick(r, "Your purse or your life!", "Nobody walks this road for free!", "Hand it over, friend!",
					"Nice boots. I'll have them.", "Run along, or you'll be sorry!"));
			nextBark = level().getGameTime() + 160;
		} else if (distanceToSqr(p) < 100.0 && r.nextInt(4) == 0) {
			bark(p, pick(r, "Hold it right there. This road has a toll.", "Gold, or turn around.", "You look like you're carrying something nice."));
			nextBark = level().getGameTime() + 300;
		}
	}

	private void bark(Player p, String line) {
		p.sendSystemMessage(Component.literal("<" + callName() + "> " + line).withStyle(ChatFormatting.DARK_GREEN));
	}

	private static String pick(RandomSource r, String... lines) {
		return lines[r.nextInt(lines.length)];
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level().isClientSide || !(level() instanceof ServerLevel)) return;
		if (source.getEntity() instanceof Player killer) {
			for (HearthmanEntity t : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(24.0),
					e -> e.getJob() == Job.TRAVELER && e.isAlive())) {
				t.speak("Thank you, friend!");
				t.addFeeling(killer.getUUID(), 3);
				t.hearts(8);
				t.spawnAtLocation(new ItemStack(Items.GOLD_NUGGET, 2));
			}
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		int n = random.nextInt(4);
		if (n > 0) spawnAtLocation(new ItemStack(Items.GOLD_NUGGET, n));
		if (random.nextInt(3) == 0) spawnAtLocation(new ItemStack(Items.BREAD, 1 + random.nextInt(2)));
		if (random.nextInt(4) == 0) spawnAtLocation(new ItemStack(Items.LEATHER, 1));
	}

	// ------------------------------------------------------------------ talking

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) openMenu(sp, null);
		return InteractionResult.sidedSuccess(false);
	}

	private void openMenu(net.minecraft.server.level.ServerPlayer p, String line) {
		getNavigation().stop();
		getLookControl().setLookAt(p, 30.0f, 30.0f);
		if (line == null) {
			line = level().getGameTime() < tollUntil && p.getUUID().equals(tollPaid)
					? "\"Paid up, aren't you. Move along.\""
					: pick(getRandom(), "\"Well, well. What have we here?\"", "\"State your business, traveller.\"");
		}
		List<HearthNet.Opt> o = new ArrayList<>();
		o.add(new HearthNet.Opt(80, "Talk"));
		o.add(new HearthNet.Opt(81, "Pay the toll (2 gold ingots)"));
		o.add(new HearthNet.Opt(82, "Tell him to leave the travellers alone"));
		o.add(new HearthNet.Opt(83, "Draw your weapon"));
		HearthNet.open(p, this, callName(), line, o);
	}

	public void choose(net.minecraft.server.level.ServerPlayer p, int id) {
		RandomSource r = getRandom();
		switch (id) {
			case 80 -> openMenu(p, pick(r, "\"Roads are free for those who pay. Everyone pays.\"",
					"\"Used to be a farmer. Then the harvest failed. Now, this.\"",
					"\"Don't look at me like that. A bandit's gotta eat.\"",
					"\"The wardens'd hang me, if they ever caught me. They won't.\""));
			case 81 -> {
				int have = 0;
				for (ItemStack s : p.getInventory().items) if (s.is(Items.GOLD_INGOT)) have += s.getCount();
				if (have < 2) {
					openMenu(p, "\"Two gold ingots. No less. Come back when you have them.\"");
					return;
				}
				int left = 2;
				for (ItemStack s : p.getInventory().items) {
					if (left <= 0) break;
					if (!s.is(Items.GOLD_INGOT)) continue;
					int take = Math.min(left, s.getCount());
					s.shrink(take);
					left -= take;
				}
				long until = level().getGameTime() + 6000L;
				for (BanditEntity b : level().getEntitiesOfClass(BanditEntity.class, getBoundingBox().inflate(30.0))) {
					b.tollPaid = p.getUUID();
					b.tollUntil = until;
					if (b.getTarget() == p) b.setTarget(null);
				}
				openMenu(p, "He pockets the gold with a grin. \"Pleasure. You're safe from us for a while. Not from the others, mind.\"");
			}
			case 82 -> openMenu(p, pick(r, "\"Ha! Make me.\"", "\"Nobody tells me where to rob, friend.\"", "\"They run, I chase. That's the game.\""));
			case 83 -> {
				tollUntil = 0;
				bark(p, "Oh, you want a fight? Fine!");
				super.setTarget(p);
				HearthNet.open(p, this, callName(), "He lunges at you.", List.of());
			}
			default -> {
			}
		}
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PILLAGER_DEATH;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (tollPaid != null) {
			tag.putUUID("TollPaid", tollPaid);
			tag.putLong("TollUntil", tollUntil);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		tollPaid = tag.hasUUID("TollPaid") ? tag.getUUID("TollPaid") : null;
		tollUntil = tag.getLong("TollUntil");
	}
}
