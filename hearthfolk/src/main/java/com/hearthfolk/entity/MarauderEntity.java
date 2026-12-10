package com.hearthfolk.entity;

import com.hearthfolk.entity.goal.CaptureGoal;
import com.hearthfolk.entity.goal.RaidMarchGoal;
import com.hearthfolk.entity.goal.ReturnToOutpostGoal;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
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
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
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

/**
 * A Marauder: a raider from the outposts. Hostile to the player, to grown men and to elders,
 * but never to women or children. When no one is left to fight, marauders carry women off to their outpost.
 */
public class MarauderEntity extends Monster {
	private BlockPos outpost;      // the cage at the outpost (where captives are held)
	private BlockPos raidTarget;   // the village this raider marches on
	private boolean raider;        // true for raiding parties: they retreat at dawn
	private boolean kidMarauder;   // a little Marauder: harmless, stays at the outpost
	private float shownHealth = -1f;

	public MarauderEntity(EntityType<? extends MarauderEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.1);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new OpenDoorGoal(this, false));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
		goalSelector.addGoal(3, new CaptureGoal(this));
		goalSelector.addGoal(4, new RaidMarchGoal(this));
		goalSelector.addGoal(5, new ReturnToOutpostGoal(this));
		goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(10, new RandomLookAroundGoal(this));

		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return !kidMarauder && super.canUse();
			}
		});
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> !kidMarauder));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HearthmanEntity.class, 10, true, false,
				e -> !kidMarauder && isEnemyOf(e)));
	}

	/** Men and elders are enemies; women and children are left alone. */
	public static boolean isEnemyOf(LivingEntity e) {
		if (!(e instanceof HearthmanEntity h)) return false;
		if (h.isKid()) return false;
		if (h.getJob() == Job.ELDER) return true;
		return !h.isFemale();
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
										MobSpawnType spawnType, SpawnGroupData spawnGroupData) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(random.nextInt(3) == 0 ? Items.IRON_SWORD : Items.IRON_AXE));
		setDropChance(EquipmentSlot.MAINHAND, 0.05f);
		return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
	}

	// ------------------------------------------------------------------ state

	public boolean isKidMarauder() {
		return kidMarauder;
	}

	/** Makes this a little Marauder: small, gentle and tied to its outpost. */
	public void makeKid(BlockPos outpostPos) {
		kidMarauder = true;
		outpost = outpostPos;
		raider = false;
		setPersistenceRequired();
		setTarget(null);
		var scale = getAttribute(Attributes.SCALE);
		if (scale != null) scale.setBaseValue(0.55);
		var hp = getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) hp.setBaseValue(10.0);
		setHealth(10.0f);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		refreshDimensions();
	}

	@Override
	public void setTarget(LivingEntity target) {
		if (kidMarauder) return;
		super.setTarget(target);
	}

	/** The health bar floats over the head as the name: [|||||.....] */
	private void updateHealthBar() {
		float hp = getHealth();
		if (hp == shownHealth) return;
		shownHealth = hp;
		int total = 10;
		int filled = Math.max(hp > 0 ? 1 : 0, Math.round(hp / getMaxHealth() * total));
		net.minecraft.network.chat.MutableComponent bar = Component.literal(kidMarauder ? "Little Marauder " : "Marauder ")
				.withStyle(ChatFormatting.DARK_RED);
		bar.append(Component.literal("|".repeat(filled)).withStyle(ChatFormatting.RED));
		bar.append(Component.literal("|".repeat(total - filled)).withStyle(ChatFormatting.DARK_GRAY));
		setCustomName(bar);
		setCustomNameVisible(true);
	}

	public BlockPos getOutpost() {
		return outpost;
	}

	public void setOutpost(BlockPos pos) {
		this.outpost = pos;
	}

	public BlockPos getRaidTarget() {
		return raidTarget;
	}

	public boolean isRaider() {
		return raider;
	}

	public void joinRaid(BlockPos village, BlockPos outpostCell) {
		this.raider = true;
		this.raidTarget = village;
		this.outpost = outpostCell;
		setPersistenceRequired();
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide) updateHealthBar();
		// a raiding party gives up at daybreak and slips away
		if (!level().isClientSide && raider && level().isDay() && tickCount > 400 && getTarget() == null) {
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
			}
			discard();
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return outpost == null || raider;
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PILLAGER_DEATH;
	}

	// ------------------------------------------------------------------ save / load

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Raider", raider);
		tag.putBoolean("Kid", kidMarauder);
		if (outpost != null) {
			tag.putInt("OutX", outpost.getX());
			tag.putInt("OutY", outpost.getY());
			tag.putInt("OutZ", outpost.getZ());
		}
		if (raidTarget != null) {
			tag.putInt("RaidX", raidTarget.getX());
			tag.putInt("RaidY", raidTarget.getY());
			tag.putInt("RaidZ", raidTarget.getZ());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		raider = tag.getBoolean("Raider");
		if (tag.getBoolean("Kid")) {
			kidMarauder = true;
			var scale = getAttribute(Attributes.SCALE);
			if (scale != null) scale.setBaseValue(0.55);
		}
		if (tag.contains("OutX")) outpost = new BlockPos(tag.getInt("OutX"), tag.getInt("OutY"), tag.getInt("OutZ"));
		if (tag.contains("RaidX")) raidTarget = new BlockPos(tag.getInt("RaidX"), tag.getInt("RaidY"), tag.getInt("RaidZ"));
	}
}
