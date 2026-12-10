package com.hearthfolk.entity;

import com.hearthfolk.entity.goal.*;
import com.hearthfolk.registry.ModEntities;
import com.hearthfolk.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A Hearthman: a cosy villager-ish fellow with a trade. He can be befriended with gifts,
 * married with a wedding ring, and (once married) lives with you, works, protects you and
 * eventually starts a family.
 */
public class HearthmanEntity extends PathfinderMob {
	private static final EntityDataAccessor<Integer> DATA_JOB =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);

	public static final int AFFECTION_NEEDED = 5;
	public static final int MIN_PIGS_BEFORE_HUNTING = 4;
	private static final int DAY = 24000;
	private static final String[] NAMES = {
			"Oliver", "Henry", "Theo", "Elliot", "Jasper", "Wesley", "Arlo", "Finn", "Milo", "August",
			"Silas", "Rowan", "Callum", "Barnaby", "Hugo", "Ezra", "Felix", "Otis", "Linus", "Basil"};

	private final SimpleContainer inventory = new SimpleContainer(12);
	private UUID spouse;
	private boolean following;
	private int affection;
	private int giftCooldown;
	private BlockPos home;
	private long lastGiftDay = -1;
	private long marriedDay = -1;
	private long lastChildDay = -1;
	private long birthDay = -1;
	private boolean setupDone;

	public HearthmanEntity(EntityType<? extends HearthmanEntity> type, Level level) {
		super(type, level);
		if (getNavigation() instanceof GroundPathNavigation nav) {
			nav.setCanOpenDoors(true);
			nav.setCanFloat(true);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	// ------------------------------------------------------------------ data / setup

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_JOB, Job.WOODCUTTER.ordinal());
	}

	public Job getJob() {
		return Job.byIndex(entityData.get(DATA_JOB));
	}

	public void setJob(Job job) {
		entityData.set(DATA_JOB, job.ordinal());
	}

	public boolean isKid() {
		return getJob() == Job.KID;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
										MobSpawnType spawnType, SpawnGroupData spawnGroupData) {
		setJob(Job.byIndex(random.nextInt(4)));
		home = blockPosition();
		setup();
		return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
	}

	/** Used by the hamlet generator to make a specific villager with a specific home. */
	public void assignJob(Job job, BlockPos homePos) {
		setJob(job);
		home = homePos;
		applyJobGear();
	}

	/** Runs once on the server; safe for entities that were placed by a structure (no finalizeSpawn). */
	public void setup() {
		if (setupDone || level().isClientSide) return;
		setupDone = true;
		if (home == null) home = blockPosition();
		if (!hasCustomName()) setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)]));
		setPersistenceRequired();
		applyJobGear();
		applyScale(isKid());
	}

	private void applyScale(boolean kid) {
		AttributeInstance scale = getAttribute(Attributes.SCALE);
		if (scale != null) {
			scale.setBaseValue(kid ? 0.55 : 1.0);
			refreshDimensions();
		}
	}

	private void applyJobGear() {
		ItemStack gear = switch (getJob()) {
			case WOODCUTTER -> new ItemStack(Items.IRON_AXE);
			case FARMER -> new ItemStack(Items.IRON_HOE);
			case HUNTER -> new ItemStack(Items.STONE_SWORD);
			default -> ItemStack.EMPTY;
		};
		setItemSlot(EquipmentSlot.MAINHAND, gear);
		setDropChance(EquipmentSlot.MAINHAND, 0.0f);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ------------------------------------------------------------------ goals

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new SleepLockGoal(this));
		goalSelector.addGoal(1, new FloatGoal(this));
		goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		goalSelector.addGoal(1, new PanicGoal(this, 1.4) {
			@Override
			public boolean canUse() {
				return !isMarried() && getJob() != Job.HUNTER && super.canUse();
			}
		});
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
		goalSelector.addGoal(3, new FollowFamilyGoal(this, 1.1));
		goalSelector.addGoal(4, new DepositGoal(this));
		goalSelector.addGoal(5, new CookGoal(this));
		goalSelector.addGoal(6, new CollectItemsGoal(this));
		goalSelector.addGoal(7, new FellTreeGoal(this));
		goalSelector.addGoal(7, new HarvestCropsGoal(this));
		goalSelector.addGoal(8, new GoHomeGoal(this));
		goalSelector.addGoal(9, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(11, new RandomLookAroundGoal(this));

		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Pig.class, 10, true, false, this::shouldHunt));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 5, true, false, this::shouldDefendAgainst));
	}

	/** Hunters only hunt when there are plenty of adult pigs, so the herd never dies out. */
	private boolean shouldHunt(LivingEntity target) {
		if (getJob() != Job.HUNTER || !isWorkTime() || shouldFollowFamily()) return false;
		if (!(target instanceof Pig pig) || pig.isBaby() || pig.hasCustomName() || pig.isLeashed()) return false;
		List<Pig> herd = level().getEntitiesOfClass(Pig.class, getBoundingBox().inflate(16.0), p -> !p.isBaby());
		return herd.size() >= MIN_PIGS_BEFORE_HUNTING;
	}

	private boolean shouldDefendAgainst(LivingEntity target) {
		if (isKid() || !(target instanceof Monster) || target instanceof Creeper) return false;
		if (!(isMarried() || getJob() == Job.HUNTER)) return false;
		return distanceToSqr(target) < 144.0;
	}

	@Override
	public void setTarget(LivingEntity target) {
		// Never fight your spouse, and kids never fight.
		if (isKid()) return;
		if (target instanceof Player p && p.getUUID().equals(spouse)) return;
		super.setTarget(target);
	}

	// ------------------------------------------------------------------ state helpers used by goals

	public boolean isMarried() {
		return spouse != null && !isKid();
	}

	public boolean isFollowing() {
		return following;
	}

	public boolean shouldFollowFamily() {
		if (spouse == null) return false;
		return isKid() || following;
	}

	public boolean isWorkTime() {
		return level().isDay() && !level().isThundering();
	}

	public boolean isNightOrStorm() {
		return !level().isDay() || level().isThundering();
	}

	public boolean canWork() {
		return !isKid() && !isSleeping() && !shouldFollowFamily() && isWorkTime();
	}

	public BlockPos getHome() {
		return home != null ? home : blockPosition();
	}

	public boolean isNearHome(BlockPos pos, int radius) {
		return getHome().distSqr(pos) <= (double) radius * radius;
	}

	public Player getSpousePlayer() {
		return spouse == null ? null : level().getPlayerByUUID(spouse);
	}

	public SimpleContainer getInventory() {
		return inventory;
	}

	public boolean hasRoom() {
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).isEmpty()) return true;
		}
		return false;
	}

	/** Items a Hearthman of this job will walk over and pick up. */
	public boolean wantsItem(ItemStack s) {
		return switch (getJob()) {
			case WOODCUTTER -> s.is(ItemTags.LOGS) || s.is(ItemTags.SAPLINGS) || s.is(Items.STICK) || s.is(Items.APPLE);
			case FARMER -> s.is(Items.WHEAT) || s.is(Items.WHEAT_SEEDS) || s.is(Items.CARROT) || s.is(Items.POTATO)
					|| s.is(Items.BEETROOT) || s.is(Items.BEETROOT_SEEDS);
			case HUNTER -> s.is(Items.PORKCHOP);
			default -> false;
		};
	}

	/** What this stack becomes on a campfire, or EMPTY if it can't be cooked. */
	public ItemStack cookResult(ItemStack in) {
		if (in.isEmpty()) return ItemStack.EMPTY;
		return level().getRecipeManager()
				.getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(in), level())
				.map(h -> h.value().getResultItem(level().registryAccess()).copy())
				.orElse(ItemStack.EMPTY);
	}

	/** Cooks keep raw food to cook; woodcutters keep saplings; everything else goes in the chest. */
	public boolean isDepositable(ItemStack s) {
		if (s.isEmpty()) return false;
		return switch (getJob()) {
			case WOODCUTTER -> !s.is(ItemTags.SAPLINGS);
			case COOK -> cookResult(s).isEmpty();
			default -> true;
		};
	}

	public int countDepositable() {
		int n = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (isDepositable(s)) n += s.getCount();
		}
		return n;
	}

	public void hearts(int count) {
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + 0.2, getZ(), count, 0.4, 0.3, 0.4, 0.02);
		}
	}

	private long today() {
		return level().getDayTime() / DAY;
	}

	private String displayName() {
		return getName().getString();
	}

	private static void say(Player p, Component c) {
		p.displayClientMessage(c, true);
	}

	// ------------------------------------------------------------------ interaction

	private boolean isGift(ItemStack s) {
		return !s.isEmpty() && (s.has(DataComponents.FOOD) || s.is(ItemTags.FLOWERS) || s.is(Items.CAKE));
	}

	private boolean isFavorite(ItemStack s) {
		return switch (getJob()) {
			case WOODCUTTER -> s.is(Items.APPLE) || s.is(ModItems.MAPLE_SYRUP) || s.is(Items.BREAD);
			case FARMER -> s.is(ItemTags.SMALL_FLOWERS) || s.is(Items.SWEET_BERRIES) || s.is(Items.PUMPKIN_PIE);
			case HUNTER -> s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_MUTTON);
			case COOK -> s.is(Items.CAKE) || s.is(Items.COOKIE) || s.is(ModItems.HEARTH_STEW);
			case KID -> s.is(Items.COOKIE) || s.is(ModItems.MAPLE_SYRUP) || s.is(Items.SWEET_BERRIES);
		};
	}

	private String likes() {
		return switch (getJob()) {
			case WOODCUTTER -> "apples, bread and maple syrup";
			case FARMER -> "flowers, sweet berries and pumpkin pie";
			case HUNTER -> "cooked porkchops and steak";
			case COOK -> "cake, cookies and hearth stew";
			case KID -> "cookies, syrup and berries";
		};
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		boolean ring = held.is(ModItems.WEDDING_RING);
		boolean gift = isGift(held);
		if (!ring && !gift && !held.isEmpty()) return super.mobInteract(player, hand);
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);

		setup();
		if (ring) {
			propose(player, held);
		} else if (gift) {
			receiveGift(player, held);
		} else {
			emptyHandInteract(player);
		}
		return InteractionResult.sidedSuccess(false);
	}

	private void receiveGift(Player player, ItemStack held) {
		if (isMarried() || (affection >= AFFECTION_NEEDED && !isKid())) {
			say(player, Component.literal(displayName() + " smiles. \"You're too kind!\"").withStyle(ChatFormatting.LIGHT_PURPLE));
			hearts(3);
			return;
		}
		if (giftCooldown > 0) {
			say(player, Component.literal(displayName() + " is still enjoying your last gift.").withStyle(ChatFormatting.GRAY));
			return;
		}
		boolean fav = isFavorite(held);
		affection = Math.min(AFFECTION_NEEDED, affection + (fav ? 2 : 1));
		giftCooldown = 400;
		if (!player.getAbilities().instabuild) held.shrink(1);
		hearts(fav ? 8 : 4);
		playSound(SoundEvents.VILLAGER_YES, 1.0f, isKid() ? 1.6f : 1.0f);
		String msg = fav ? "\"My favourite!\" " : "\"Thank you!\" ";
		say(player, Component.literal(msg + displayName() + "  " + heartBar()).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (affection >= AFFECTION_NEEDED && !isKid()) {
			player.sendSystemMessage(Component.literal(displayName() + " adores you now... maybe it's time for a Wedding Ring?")
					.withStyle(ChatFormatting.GOLD));
		}
	}

	private void propose(Player player, ItemStack ring) {
		if (isKid()) {
			say(player, Component.literal(displayName() + " is far too young!").withStyle(ChatFormatting.RED));
			return;
		}
		if (isMarried()) {
			boolean mine = spouse.equals(player.getUUID());
			say(player, Component.literal(mine ? "We're already married, silly! ♥" : displayName() + " is already married.")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
			return;
		}
		if (affection < AFFECTION_NEEDED) {
			say(player, Component.literal("\"I hardly know you...\"  " + heartBar() + "  (give him food or flowers first)")
					.withStyle(ChatFormatting.RED));
			playSound(SoundEvents.VILLAGER_NO, 1.0f, 1.0f);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.0, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			}
			return;
		}
		spouse = player.getUUID();
		following = false;
		marriedDay = today();
		lastGiftDay = today();
		if (!player.getAbilities().instabuild) ring.shrink(1);
		setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.WEDDING_RING));
		setDropChance(EquipmentSlot.OFFHAND, 0.0f);
		hearts(25);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 1.5, getZ(), 30, 0.6, 0.6, 0.6, 0.1);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.0, getZ(), 20, 0.6, 0.6, 0.6, 0.1);
			level().playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0f, 1.0f);
			sl.getServer().getPlayerList().broadcastSystemMessage(
					Component.literal("♥ " + player.getName().getString() + " and " + displayName()
							+ " the " + getJob().title + " are now married! ♥").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
		player.sendSystemMessage(Component.literal("Tip: right-click " + displayName()
				+ " with an empty hand to make him follow you or stay and work; sneak + right-click to take what he's carried.")
				.withStyle(ChatFormatting.GRAY));
	}

	private void emptyHandInteract(Player player) {
		if (spouse != null && spouse.equals(player.getUUID()) && !isKid()) {
			if (player.isShiftKeyDown()) {
				int moved = giveInventoryTo(player);
				say(player, Component.literal(moved > 0
						? displayName() + " hands over everything he's gathered."
						: displayName() + " has nothing to give right now.").withStyle(ChatFormatting.LIGHT_PURPLE));
			} else {
				following = !following;
				if (!following) home = blockPosition();
				say(player, Component.literal(following
						? displayName() + " will follow you. ♥"
						: displayName() + " will stay and work around here.").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			hearts(2);
			return;
		}
		if (isKid()) {
			say(player, Component.literal(displayName() + " giggles.  Likes: " + likes()).withStyle(ChatFormatting.YELLOW));
			hearts(2);
			return;
		}
		String status = isMarried() ? "married ♥" : heartBar();
		say(player, Component.literal(displayName() + " the " + getJob().title + "  " + status + "  Likes: " + likes())
				.withStyle(ChatFormatting.YELLOW));
	}

	private String heartBar() {
		int full = Math.min(affection, AFFECTION_NEEDED);
		return "♥".repeat(full) + "♡".repeat(AFFECTION_NEEDED - full);
	}

	private int giveInventoryTo(Player player) {
		int moved = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (s.isEmpty()) continue;
			int count = s.getCount();
			ItemStack copy = s.copy();
			inventory.setItem(i, ItemStack.EMPTY);
			if (!player.getInventory().add(copy)) player.drop(copy, false);
			moved += count;
		}
		return moved;
	}

	// ------------------------------------------------------------------ ticking (family life)

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (giftCooldown > 0) giftCooldown--;
		if (isSleeping() && (level().isDay() || shouldFollowFamily())) stopSleeping();
		if (tickCount % 20 == 0) familyTick();
	}

	private void familyTick() {
		setup();
		if (isKid()) {
			kidTick();
			return;
		}
		if (!isMarried()) return;
		Player p = getSpousePlayer();
		if (p == null) return;
		long day = today();
		long timeOfDay = level().getDayTime() % DAY;

		// Being near your husband is lucky.
		if (distanceToSqr(p) < 64.0 && tickCount % 100 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, 0, true, true));
			hearts(1);
		}
		// One small gift per day.
		if (day != lastGiftDay && timeOfDay > 1000 && distanceToSqr(p) < 48 * 48) {
			lastGiftDay = day;
			giveDailyGift(p);
		}
		// A new little one every few days, as long as there's a bed nearby and room in the family.
		long years = day - marriedDay;
		if (years >= 3 && years % 3 == 0 && day != lastChildDay && timeOfDay > 2000 && hasBedNearby() && countKids() < 3) {
			lastChildDay = day;
			haveChild(p);
		}
	}

	private void giveDailyGift(Player p) {
		ItemStack gift = ItemStack.EMPTY;
		for (int i = 0; i < inventory.getContainerSize() && gift.isEmpty(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty() && s.has(DataComponents.FOOD)) gift = inventory.removeItem(i, Math.min(2, s.getCount()));
		}
		if (gift.isEmpty()) {
			var flowers = new net.minecraft.world.item.Item[]{Items.POPPY, Items.DANDELION, Items.CORNFLOWER,
					Items.AZURE_BLUET, Items.LILY_OF_THE_VALLEY, Items.OXEYE_DAISY, Items.ALLIUM};
			gift = new ItemStack(flowers[random.nextInt(flowers.length)]);
		}
		if (!p.getInventory().add(gift)) p.drop(gift, false);
		hearts(6);
		say(p, Component.literal(displayName() + " left you a little gift. ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private boolean hasBedNearby() {
		BlockPos c = getHome();
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, -2, -10), c.offset(10, 3, 10))) {
			if (level().getBlockState(p).is(BlockTags.BEDS)) return true;
		}
		return false;
	}

	private int countKids() {
		return level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(64.0),
				e -> e.isKid() && spouse != null && spouse.equals(e.spouse)).size();
	}

	private void haveChild(Player parent) {
		HearthmanEntity kid = ModEntities.HEARTHMAN.create(level());
		if (kid == null) return;
		kid.setJob(Job.KID);
		kid.spouse = spouse;
		kid.birthDay = today();
		kid.home = getHome();
		kid.moveTo(getX(), getY(), getZ(), getYRot(), 0.0f);
		kid.setup();
		level().addFreshEntity(kid);
		hearts(15);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.0, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
		}
		parent.sendSystemMessage(Component.literal("A little one has joined the family! Say hello to "
				+ kid.displayName() + ". ♥").withStyle(ChatFormatting.GOLD));
	}

	private void kidTick() {
		if (birthDay >= 0 && today() - birthDay >= 5) growUp();
	}

	private void growUp() {
		Player parent = getSpousePlayer();
		setJob(Job.byIndex(random.nextInt(4)));
		spouse = null;
		birthDay = -1;
		applyScale(false);
		applyJobGear();
		hearts(20);
		if (parent != null) {
			parent.sendSystemMessage(Component.literal(displayName() + " has grown up and become a "
					+ getJob().title + "!").withStyle(ChatFormatting.GOLD));
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (isSleeping()) stopSleeping();
		return super.hurt(source, amount);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!level().isClientSide) {
			Containers.dropContents(level(), blockPosition(), inventory);
			Player p = getSpousePlayer();
			if (p != null) p.sendSystemMessage(Component.literal(displayName() + " has died...").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}

	// ------------------------------------------------------------------ save / load

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Job", getJob().ordinal());
		tag.putBoolean("Following", following);
		tag.putInt("Affection", affection);
		if (spouse != null) tag.putUUID("Spouse", spouse);
		if (home != null) {
			tag.putInt("HomeX", home.getX());
			tag.putInt("HomeY", home.getY());
			tag.putInt("HomeZ", home.getZ());
		}
		tag.putLong("MarriedDay", marriedDay);
		tag.putLong("LastGiftDay", lastGiftDay);
		tag.putLong("LastChildDay", lastChildDay);
		tag.putLong("BirthDay", birthDay);
		tag.put("HearthInv", inventory.createTag(registryAccess()));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Job")) setJob(Job.byIndex(tag.getInt("Job")));
		following = tag.getBoolean("Following");
		affection = tag.getInt("Affection");
		spouse = tag.hasUUID("Spouse") ? tag.getUUID("Spouse") : null;
		if (tag.contains("HomeX")) home = new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
		if (tag.contains("MarriedDay")) marriedDay = tag.getLong("MarriedDay");
		if (tag.contains("LastGiftDay")) lastGiftDay = tag.getLong("LastGiftDay");
		if (tag.contains("LastChildDay")) lastChildDay = tag.getLong("LastChildDay");
		if (tag.contains("BirthDay")) birthDay = tag.getLong("BirthDay");
		if (tag.contains("HearthInv")) inventory.fromTag(tag.getList("HearthInv", 10), registryAccess());
	}
}
