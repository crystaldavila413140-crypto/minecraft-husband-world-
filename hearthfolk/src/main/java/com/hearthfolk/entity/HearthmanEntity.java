package com.hearthfolk.entity;

import com.hearthfolk.entity.goal.*;
import com.hearthfolk.registry.ModEntities;
import com.hearthfolk.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

	private static final EntityDataAccessor<Boolean> DATA_FEMALE =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.BOOLEAN);

	private static final EntityDataAccessor<Integer> DATA_EMOTE =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);

	/** Little animations the client draws (see StoryModel). */
	public static final int EMOTE_NONE = 0, EMOTE_WAVE = 1, EMOTE_HUG = 2, EMOTE_KISS = 3, EMOTE_CHEER = 4,
			EMOTE_SCARED = 5, EMOTE_EAT = 6, EMOTE_CAPTIVE = 7;
	private static final EntityDataAccessor<Integer> DATA_HUNGER =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HYGIENE =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FUN =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOVE =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_EMOTION =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_INFANT =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.BOOLEAN);
	public static final int EMOTE_WASH = 8, EMOTE_FISH = 9;
	private int activityKind;           // 0 none, 1 fishing, 2 picnic, 3 cooking together
	private BlockPos activityPos;
	private BlockPos activityWater;
	private long lastActivityTick = -1;
	public int activityProgress;
	private static final EntityDataAccessor<Integer> DATA_TRAIT =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	/** What this villager is saying right now (shown beside their name for a few seconds), or "". */
	private static final EntityDataAccessor<String> DATA_SAY =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.STRING);
	private int sayUntil;
	/** Which hand-made skin this villager wears (the noble families), or -1 for the normal skin of their job. */
	private static final EntityDataAccessor<Integer> DATA_REGION =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SKIN =
			SynchedEntityData.defineId(HearthmanEntity.class, EntityDataSerializers.INT);
	/** Day number until which this villager has heard a scandal about the player and gives a cold shoulder. */
	private long scandalUntil = -1;
	private long lastFavDay = -1;
	private long lastInteract = -1;
	private long lastCheckInTick = -1;
	private long checkInAt = -1;
	private boolean awaitingReply;
	private boolean pendingCheckIn;
	private int checkTimer;
	private long sulkUntilDay = -1;
	private final java.util.ArrayList<String> memories = new java.util.ArrayList<>();
	private boolean needsInit = true;
	private int emoteTicks;
	private long nextWave;
	private long lastHugDay = -1;

	public static final int AFFECTION_NEEDED = 5;
	public static final int MIN_PIGS_BEFORE_HUNTING = 2;
	private static final int DAY = 24000;
	/** First little one 20 minutes after the wedding, then another every 40 minutes (max three). */
	private static final long FIRST_CHILD_TICKS = 24000L;
	private static final long NEXT_CHILD_TICKS = 48000L;
	private static final String[] NAMES = {
			"Oliver", "Henry", "Theo", "Elliot", "Jasper", "Wesley", "Arlo", "Finn", "Milo", "August",
			"Silas", "Rowan", "Callum", "Barnaby", "Hugo", "Ezra", "Felix", "Otis", "Linus", "Basil"};

	private static final String[] FEMALE_NAMES = {
			"Rosalind", "Clara", "Edith", "Iris", "Hazel", "Ivy", "Nora", "Willa", "Mabel", "Poppy",
			"Daisy", "June", "Opal", "Fern", "Lottie", "Pearl", "Winnie", "Tilly", "Ada", "Marigold"};

	private final SimpleContainer inventory = new SimpleContainer(12);
	private UUID spouse;
	private boolean following;
	private int affection;
	// --- stalker state (only used by Job.STALKER)
	private UUID stalkerOwner;
	private int stalkerMood = 4;
	private long lastCareTick;
	private boolean stalkerAngry;
	private int stalkerAttackAt;   // when furious he warns first and only strikes after this tick
	private int stalkerGrudge;      // each time he has gone furious makes him a bit touchier
	private boolean morningGift;
	private long lastStashTick;
	/** How this Hearthman feels about each neighbour: -10 (can't stand them) .. +10 (best friends). */
	private final java.util.Map<UUID, Integer> feelings = new java.util.HashMap<>();
	private int giftCooldown;
	private BlockPos home;
	/** Held captive at a marauder outpost (frozen in place until a player frees her). */
	private boolean captive;
	/** The mine route: door, top of the stairs, bottom of the stairs, work site. Null if this villager has no mine. */
	private BlockPos[] mine;
	public long lastMineDay = -1;
	/** True while out on a mining trip (so other chores don't drag him off). */
	public boolean onTrip;
	private long capturedAt;
	private UUID rescuer;
	private long rescueUntil;
	private long lastGiftDay = -1;
	private long marriedDay = -1;
	private long lastChildDay = -1;
	private long marriedTick = -1;
	private long lastChildTick = -1;
	private long birthDay = -1;
	private long lastHerdDay = -1;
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
		builder.define(DATA_FEMALE, false);
		builder.define(DATA_EMOTE, 0);
		builder.define(DATA_HUNGER, 100);
		builder.define(DATA_HYGIENE, 100);
		builder.define(DATA_FUN, 70);
		builder.define(DATA_LOVE, 0);
		builder.define(DATA_EMOTION, 0);
		builder.define(DATA_INFANT, false);
		builder.define(DATA_TRAIT, -1);
		builder.define(DATA_SAY, "");
		builder.define(DATA_SKIN, -1);
		builder.define(DATA_REGION, 0);
	}

	public boolean isFemale() {
		return entityData.get(DATA_FEMALE);
	}

	public void setFemale(boolean female) {
		entityData.set(DATA_FEMALE, female);
	}

	private String he() {
		return isFemale() ? "she" : "he";
	}

	private String him() {
		return isFemale() ? "her" : "him";
	}

	private String his() {
		return isFemale() ? "her" : "his";
	}

	private String randomName() {
		String[] pool = isFemale() ? FEMALE_NAMES : NAMES;
		return pool[random.nextInt(pool.length)];
	}

	public Job getJob() {
		return Job.byIndex(entityData.get(DATA_JOB));
	}

	public void setJob(Job job) {
		entityData.set(DATA_JOB, job.ordinal());
	}

	public boolean isStalker() {
		return getJob() == Job.STALKER;
	}

	public boolean isElder() {
		return getJob() == Job.ELDER;
	}

	/** Used by the hamlet generator: a child who lives in the village and grows up on their own. */
	public void assignKid(BlockPos homePos, boolean female) {
		setFemale(female);
		setCustomName(Component.literal(randomName()));
		setJob(Job.KID);
		home = homePos;
		birthDay = today() - 2; // village children start as toddlers
		setupDone = false;
		setup();
		applyScale(true);
	}

	public boolean isKid() {
		return getJob() == Job.KID;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
										MobSpawnType spawnType, SpawnGroupData spawnGroupData) {
		setJob(Job.byIndex(random.nextInt(4)));
		setFemale(random.nextBoolean());
		if (!isFemale() && random.nextInt(5) == 0) setJob(Job.KNIGHT);
		else if (random.nextInt(8) == 0) setJob(Job.ELDER);
		home = blockPosition();
		setup();
		return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
	}

	/** Used by the hamlet generator to make a specific villager with a specific home. */
	public void assignJob(Job job, BlockPos homePos, boolean female) {
		setFemale(job != Job.KNIGHT && job != Job.STALKER && female); // knights and stalkers are always men
		setCustomName(Component.literal(randomName()));
		assignJob(job, homePos);
	}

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
		if (!hasCustomName()) setCustomName(Component.literal(randomName()));
		setPersistenceRequired();
		applyJobGear();
		applyScale(isKid());
		if (!isStalker()) setCustomNameVisible(true);
		if (!isStalker() && entityData.get(DATA_TRAIT) < 0) entityData.set(DATA_TRAIT, random.nextInt(Trait.values().length));
	}

	// ------------------------------------------------------------------ personality, memories, check-ins, drama

	public Trait getTrait() {
		int i = entityData.get(DATA_TRAIT);
		return i < 0 ? null : Trait.byIndex(i);
	}

	public boolean isNoble() {
		return getJob() == Job.NOBLE || getSkin() >= 0;
	}

	public int getSkin() {
		return entityData.get(DATA_SKIN);
	}

	public void setSkin(int variant) {
		entityData.set(DATA_SKIN, variant);
	}

	/** Say something out loud: it shows beside the name for a few seconds. */
	public void speak(String text) {
		if (level().isClientSide) return;
		entityData.set(DATA_SAY, text);
		sayUntil = tickCount + 90;
	}

	public String getSay() {
		return entityData.get(DATA_SAY);
	}

	/** Lets neighbours add to this villager's memory list (shown on the info card). */
	public void remember(String text) {
		addMemory(text);
	}

	private boolean coldShoulder(Player p) {
		return scandalUntil >= 0 && today() < scandalUntil && !(spouse != null && spouse.equals(p.getUUID()));
	}

	/** Gossip reaches this villager: for a few days they won't warm to the player. */
	private void hearScandal(Player player, String who) {
		scandalUntil = today() + (isNoble() ? 4 : 3);
		addMemory("Heard that " + player.getName().getString() + " married " + who + " while already wed");
		if (!isStalker() && !isKid()) speak(isNoble() ? "Scandalous!" : "Did you hear? Shocking...");
	}

	private void snub(Player player) {
		lookAt(player, 30.0f, 30.0f);
		getNavigation().stop();
		speak(getTrait() == Trait.GRUMPY ? "Hmph." : isNoble() ? "We do not speak to your sort." : "I've heard what you did...");
		say(player, Component.literal(displayName() + " turns away. The village is still talking about the scandal.")
				.withStyle(ChatFormatting.GRAY));
	}

	private void addMemory(String text) {
		memories.add("Day " + (today() + 1) + ": " + text);
		while (memories.size() > 8) memories.remove(0);
	}

	private boolean isSulking(Player p) {
		return sulkUntilDay >= 0 && today() < sulkUntilDay && spouse != null && spouse.equals(p.getUUID());
	}

	/** Called whenever the player spends time with this villager. */
	private void touch(Player player) {
		lastInteract = level().getGameTime();
		pendingCheckIn = false;
		if (awaitingReply && spouse != null && spouse.equals(player.getUUID())) {
			awaitingReply = false;
			addFeeling(player.getUUID(), 2);
			addMemory("Spent time with " + player.getName().getString() + " after a long while");
			hearts(10);
			say(player, Component.literal(displayName() + " beams. \"Thank you for making time for me.\" \u2665")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
			startActivity(player, pickActivity());
		}
	}

	public int getActivityKind() {
		return activityKind;
	}

	public BlockPos getActivityPos() {
		return activityPos;
	}

	public BlockPos getActivityWater() {
		return activityWater;
	}

	public Player getActivityPlayer() {
		return getSpousePlayer();
	}

	public boolean isFollowingPlayer() {
		return following;
	}

	private int pickActivity() {
		Trait t = getTrait();
		if (t == Trait.ADVENTUROUS || t == Trait.GRUMPY) return 1;
		if (t == Trait.ROMANTIC || t == Trait.HOMEBODY || t == Trait.SHY) return random.nextBoolean() ? 2 : 3;
		return 1 + random.nextInt(3);
	}

	/** Looks for a pond edge to fish from: [standing cell, water cell], or null. */
	private BlockPos[] findShore(int radius) {
		BlockPos centre = blockPosition();
		BlockPos[] best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos w : BlockPos.betweenClosed(centre.offset(-radius, -3, -radius), centre.offset(radius, 2, radius))) {
			if (!level().getBlockState(w).is(net.minecraft.world.level.block.Blocks.WATER) || !level().getBlockState(w.above()).isAir()) continue;
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos q = w.relative(d);
				if (level().getBlockState(q).isAir() && level().getBlockState(q.above()).isAir()
						&& level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), net.minecraft.core.Direction.UP)) {
					double dist = q.distSqr(centre);
					if (dist < bd) {
						bd = dist;
						best = new BlockPos[]{q.immutable(), w.immutable()};
					}
				}
			}
		}
		return best;
	}

	/** Looks for a campfire to cook beside: [standing cell, campfire], or null. */
	private BlockPos[] findHearth(int radius) {
		BlockPos centre = blockPosition();
		BlockPos[] best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos w : BlockPos.betweenClosed(centre.offset(-radius, -3, -radius), centre.offset(radius, 3, radius))) {
			if (!(level().getBlockState(w).getBlock() instanceof net.minecraft.world.level.block.CampfireBlock)) continue;
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos q = w.relative(d);
				if (level().getBlockState(q).isAir() && level().getBlockState(q.above()).isAir()
						&& level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), net.minecraft.core.Direction.UP)) {
					double dist = q.distSqr(centre);
					if (dist < bd) {
						bd = dist;
						best = new BlockPos[]{q.immutable(), w.immutable()};
					}
				}
			}
		}
		return best;
	}

	public void startActivity(Player player, int kind) {
		if (activityKind != 0 || isInfant() || isKid() || captive || isSleeping() || isSulking(player)) return;
		BlockPos[] shore = null;
		if (kind == 1) {
			shore = findShore(24);
			if (shore == null) kind = 2;
		}
		BlockPos[] hearth = null;
		if (kind == 3) {
			hearth = findHearth(24);
			if (hearth == null) kind = 2;
		}
		activityKind = kind;
		activityProgress = 0;
		pendingCheckIn = false;
		awaitingReply = false;
		following = false;
		lastActivityTick = level().getGameTime();
		if (kind == 1) {
			activityPos = shore[0];
			activityWater = shore[1];
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
		} else if (kind == 3) {
			activityPos = hearth[0];
			activityWater = hearth[1];
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COOKED_BEEF));
		} else {
			activityPos = blockPosition();
			activityWater = null;
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BREAD));
		}
		hearts(4);
		String line = kind == 1 ? "Let's go fishing! Meet me by the water." : kind == 3 ? "Let's cook something together by the fire! Meet me there." : "Come and have a picnic with me. I'll wait right here.";
		player.sendSystemMessage(Component.literal(displayName() + ": \"" + line + "\"  (stay close for a minute)")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	public void endActivity(boolean success, Player player) {
		int kind = activityKind;
		activityKind = 0;
		activityPos = null;
		activityWater = null;
		activityProgress = 0;
		applyJobGear();
		if (player == null) return;
		if (success) {
			lastInteract = level().getGameTime();
			addFeeling(player.getUUID(), 3);
			addMemory((kind == 1 ? "Went fishing with " : kind == 3 ? "Cooked a meal with " : "Had a picnic with ") + player.getName().getString());
			emote(EMOTE_CHEER, 60);
			hearts(12);
			ItemStack gift = kind == 1 ? new ItemStack(Items.COOKED_SALMON, 2)
					: kind == 3 ? Dishes.ALL[random.nextInt(Dishes.ALL.length)].create() : new ItemStack(Items.COOKIE, 4);
			offerGift(player, gift);
			player.sendSystemMessage(Component.literal(displayName() + ": \"That was lovely. Thank you for spending the time with me.\" \u2665")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		} else {
			player.sendSystemMessage(Component.literal(displayName() + " shrugs. \"Maybe next time.\"").withStyle(ChatFormatting.GRAY));
		}
	}

	public boolean isCheckInPending() {
		return pendingCheckIn;
	}

	public Player getCheckInTarget() {
		return getSpousePlayer();
	}

	private String checkInLine() {
		Trait t = getTrait();
		if (t == null) return "It's been a while... could we spend some time together?";
		return switch (t) {
			case CHEERFUL -> "Hi, stranger! It's been ages. Come and spend a little time with me?";
			case SHY -> "Um... I've missed you. Could we... do something together?";
			case ADVENTUROUS -> "I'm restless! Let's go and do something, anything, together!";
			case HOMEBODY -> "The house feels so quiet without you. Stay a while?";
			case GRUMPY -> "Hmph. You've been busy. Not that I noticed. Come and sit with me.";
			case ROMANTIC -> "My heart has been aching for you... spend the evening with me?";
		};
	}

	public void deliverCheckIn(Player player) {
		if (anniversaryPending) {
			deliverAnniversary(player);
			return;
		}
		pendingCheckIn = false;
		awaitingReply = true;
		long now = level().getGameTime();
		checkInAt = now;
		lastCheckInTick = now;
		emote(EMOTE_WAVE, 60);
		hearts(3);
		player.sendSystemMessage(Component.literal(displayName() + ": \"" + checkInLine() + "\"  (right-click to spend time together)")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private void checkInTick(Player p) {
		long now = level().getGameTime();
		if (lastInteract < 0) lastInteract = now;
		// a sulk ends on its own after a few days
		if (sulkUntilDay >= 0 && today() >= sulkUntilDay) {
			sulkUntilDay = -1;
			addMemory("Calmed down and forgave " + p.getName().getString());
			addFeeling(p.getUUID(), 3);
			p.sendSystemMessage(Component.literal(displayName() + " has calmed down, and doesn't seem angry any more.")
					.withStyle(ChatFormatting.GRAY));
		}
		if (sulkUntilDay >= 0) {
			if (tickCount % 100 == 0) sparks(ParticleTypes.ANGRY_VILLAGER, 2);
			pendingCheckIn = false;
			return;
		}
		if (awaitingReply) {
			if (now - checkInAt > DAY) {
				awaitingReply = false;
				addFeeling(p.getUUID(), -2);
				addMemory("Felt forgotten by " + p.getName().getString());
				sparks(ParticleTypes.ANGRY_VILLAGER, 3);
			}
			return;
		}
		if (pendingCheckIn) {
			if (++checkTimer > 2400 || following || getTarget() != null) {
				pendingCheckIn = false;
				anniversaryPending = false;
				lastCheckInTick = now;
			}
			return;
		}
		if (tickCount % 40 != 0 || following || isSleeping() || getTarget() != null || onTrip || captive || isKid()) return;
		if (activityKind == 0 && level().isDay() && now - lastInteract > DAY / 2 && (lastActivityTick < 0 || now - lastActivityTick > 2L * DAY)
				&& distanceToSqr(p) < 14.0 * 14.0 && random.nextInt(10) == 0) {
			startActivity(p, pickActivity());
			return;
		}
		anniversaryCheck(p);
		if (pendingCheckIn) return;
		boolean due = now - lastInteract > 3L * DAY && (lastCheckInTick < 0 || now - lastCheckInTick > DAY);
		if (due && distanceToSqr(p) < 64.0 * 64.0 && level().isDay()) {
			pendingCheckIn = true;
			checkTimer = 0;
		}
	}

	/** Called on the existing spouses when the player marries somebody else. */
	private void betrayal(Player player) {
		java.util.List<HearthmanEntity> wronged = level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(80.0),
				e -> e != this && e.isMarried() && player.getUUID().equals(e.spouse));
		for (HearthmanEntity h : wronged) {
			if (h.isStalker()) h.stalkerBetrayed(player, this);
			else h.feelBetrayed(player, this);
		}
		if (wronged.isEmpty()) return;
		// the whole village hears about it
		for (HearthmanEntity h : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(70.0),
				e -> e != this && !e.isKid() && !e.isStalker() && !wronged.contains(e))) {
			h.hearScandal(player, displayName());
		}
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 90, 25));
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.literal("Word is spreading through the village...").withStyle(ChatFormatting.GRAY)));
			sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.literal("Caught in a scandal!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
		}
	}

	private void feelBetrayed(Player player, HearthmanEntity rival) {
		Trait t = getTrait();
		int days = t == null ? 2 : t.forgiveDays;
		sulkUntilDay = today() + days;
		following = false;
		awaitingReply = false;
		pendingCheckIn = false;
		addFeeling(player.getUUID(), t == Trait.GRUMPY ? -8 : t == Trait.CHEERFUL ? -4 : -6);
		addMemory("Heard that " + player.getName().getString() + " married " + rival.displayName());
		sparks(ParticleTypes.ANGRY_VILLAGER, 6);
		playSound(SoundEvents.PLAYER_BREATH, 0.8f, 0.7f);
		String line = t == null ? "I thought you loved me." : switch (t) {
			case CHEERFUL -> "I... I thought we had something. I'll be okay. Eventually.";
			case SHY -> "...I see. I thought... never mind.";
			case ADVENTUROUS -> "So that's how it is! I'm not sticking around to watch.";
			case HOMEBODY -> "I waited at home for you, and you...";
			case GRUMPY -> "Hmph! Figures. Don't speak to me.";
			case ROMANTIC -> "You broke my heart. How could you?";
		};
		player.sendSystemMessage(Component.literal(displayName() + ": \"" + line + "\"  (a gift might help mend this)")
				.withStyle(ChatFormatting.DARK_RED));
	}

	private void forgiveByGift(Player player, ItemStack held) {
		boolean flower = held.is(net.minecraft.tags.ItemTags.FLOWERS);
		boolean fav = isFavorite(held) || (getTrait() == Trait.ROMANTIC && flower);
		if (!player.getAbilities().instabuild) held.shrink(1);
		if (fav) {
			sulkUntilDay = -1;
			addFeeling(player.getUUID(), 3);
			addMemory("Forgave " + player.getName().getString() + " after a thoughtful gift");
			hearts(12);
			say(player, Component.literal(displayName() + " sighs. \"...Fine. I forgive you.\" \u2665").withStyle(ChatFormatting.LIGHT_PURPLE));
		} else {
			sulkUntilDay = Math.max(today(), sulkUntilDay - 1);
			hearts(3);
			say(player, Component.literal(displayName() + " takes it, still looking hurt.").withStyle(ChatFormatting.GRAY));
		}
	}

	private String hugReaction(boolean kiss) {
		Trait t = getTrait();
		if (t == null) return displayName() + (kiss ? " kisses you back." : " hugs you back.");
		return switch (t) {
			case CHEERFUL -> displayName() + " giggles happily.";
			case SHY -> displayName() + " blushes and holds on a little shyly.";
			case ADVENTUROUS -> displayName() + " squeezes you tight, then bounces on " + his() + " toes.";
			case HOMEBODY -> displayName() + " sighs contentedly.";
			case GRUMPY -> displayName() + " huffs, but doesn't let go.";
			case ROMANTIC -> displayName() + " melts into your arms.";
		};
	}

	// ------------------------------------------------------------------ needs: hunger and hygiene, babies

	public int getHunger() {
		return entityData.get(DATA_HUNGER);
	}

	public int getHygiene() {
		return entityData.get(DATA_HYGIENE);
	}

	public void addHunger(int d) {
		entityData.set(DATA_HUNGER, net.minecraft.util.Mth.clamp(getHunger() + d, 0, 100));
	}

	public void addHygiene(int d) {
		entityData.set(DATA_HYGIENE, net.minecraft.util.Mth.clamp(getHygiene() + d, 0, 100));
	}

	public boolean isInfant() {
		return entityData.get(DATA_INFANT);
	}

	public void setInfant(boolean infant) {
		entityData.set(DATA_INFANT, infant);
		if (!level().isClientSide) {
			applyScale(isKid());
			AttributeInstance spd = getAttribute(Attributes.MOVEMENT_SPEED);
			if (spd != null) spd.setBaseValue(infant ? 0.12 : 0.28);
		}
	}

	/** Hungry enough to go and find something to eat. */
	public boolean wantsFood() {
		return isHurt() || (!isInfant() && !playerKid() && getHunger() < 50);
	}

	public boolean stillHungry() {
		return isHurt() || (!isInfant() && !playerKid() && getHunger() < 75);
	}

	/** Dirty enough to want a quick dip. */
	public boolean wantsWash() {
		return getHygiene() < 35 && !isInfant() && !isStalker() && !captive && !isSleeping() && getTarget() == null
				&& !onTrip && !following;
	}

	private void needsTick() {
		if (needsInit) {
			needsInit = false;
			entityData.set(DATA_HUNGER, 70 + random.nextInt(31));
			entityData.set(DATA_HYGIENE, 75 + random.nextInt(26));
		}
		if (playerKid()) {
			// your own little ones get hungry: feed them milk or maple syrup
			if (isInfant()) entityData.set(DATA_HYGIENE, 100);
			else if (tickCount % 800 == 0 && getHygiene() > 0) addHygiene(-1);
			if (tickCount % 150 == 0 && !isSleeping() && getHunger() > 0) addHunger(-1);
			cryTick();
			return;
		}
		if (isStalker() || isInfant()) {
			if (isInfant()) {
				entityData.set(DATA_HUNGER, 100);
				entityData.set(DATA_HYGIENE, 100);
			}
			return;
		}
		if (tickCount % 400 == 0 && !isSleeping() && getHunger() > 0) addHunger(-1);
		if (tickCount % 800 == 0 && getHygiene() > 0) addHygiene(-1);
	}

	private static Component needBar(String label, int value, ChatFormatting colour) {
		int on = Math.round(value / 20.0f);
		return Component.literal(label + " ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal("|".repeat(on)).withStyle(value < 30 ? ChatFormatting.RED : colour))
				.append(Component.literal("|".repeat(5 - on)).withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Their name with the two needs bars beside it, always shown above the head. */
	@Override
	public Component getDisplayName() {
		Component base = super.getDisplayName();
		if (isStalker()) return base;
		if (!isKid()) {
			Emotion em = Emotion.byIndex(entityData.get(DATA_EMOTION));
			base = Component.empty().append(base).append(Component.literal(" (" + em.label + ")").withStyle(em.colour));
		}
		String say = getSay();
		if (!say.isEmpty()) {
			return Component.empty().append(base).append(Component.literal("  "))
					.append(Component.literal("\u201c" + say + "\u201d").withStyle(isNoble() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.WHITE, ChatFormatting.ITALIC));
		}
		return Component.empty().append(base).append(Component.literal("  "))
				.append(needBar("Food", getHunger(), ChatFormatting.GOLD)).append(Component.literal("  "))
				.append(needBar("Clean", getHygiene(), ChatFormatting.AQUA)).append(Component.literal("  "))
				.append(needBar("Fun", getFun(), ChatFormatting.LIGHT_PURPLE))
				.append(getLove() > 0 ? Component.literal("  ").append(needBar("\u2665", getLove(), ChatFormatting.RED)) : Component.empty());
	}

	private void applyScale(boolean kid) {
		AttributeInstance scale = getAttribute(Attributes.SCALE);
		if (scale != null) {
			scale.setBaseValue(kid ? (isInfant() ? 0.3 : 0.55) : 1.0);
			refreshDimensions();
		}
	}

	/** Puts the job's usual tool back in hand (after a goal borrowed the hand for something else). */
	public void restoreJobGear() {
		applyJobGear();
	}

	private void applyJobGear() {
		ItemStack gear = switch (getJob()) {
			case WOODCUTTER -> new ItemStack(Items.IRON_AXE);
			case FARMER -> new ItemStack(Items.IRON_HOE);
			case HUNTER -> new ItemStack(Items.STONE_SWORD);
			case KNIGHT -> new ItemStack(Items.IRON_SWORD);
			case STALKER -> new ItemStack(Items.POPPY);
			case BLACKSMITH, MINER -> new ItemStack(Items.IRON_PICKAXE);
			case FISHERMAN -> new ItemStack(Items.FISHING_ROD);
			case LODGEKEEPER -> new ItemStack(Items.LANTERN);
			case TRAVELER -> new ItemStack(Items.STICK);
			case HEALER -> new ItemStack(ModItems.HEALING_DRAUGHT);
			case PRIEST -> new ItemStack(Items.BOOK);
			case SORTER -> new ItemStack(Items.COPPER_INGOT);
			case TEACHER -> new ItemStack(Items.BOOK);
			default -> ItemStack.EMPTY;
		};
		boolean knight = getJob() == Job.KNIGHT;
		AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
		AttributeInstance dmg = getAttribute(Attributes.ATTACK_DAMAGE);
		boolean elder = getJob() == Job.ELDER;
		AttributeInstance spd = getAttribute(Attributes.MOVEMENT_SPEED);
		boolean stalker = getJob() == Job.STALKER;
		if (spd != null) spd.setBaseValue(isInfant() ? 0.12 : elder ? 0.22 : stalker ? (stalkerAngry ? 0.36 : 0.31) : 0.28);
		if (hp != null) hp.setBaseValue(knight ? 40.0 : stalker ? 30.0 : elder ? 18.0 : 24.0);
		if (dmg != null) dmg.setBaseValue(knight ? 7.0 : stalker ? (stalkerAngry ? 6.0 + 1.5 * stalkerGrudge : 4.0) : 3.0);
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
				return !isMarried() && getJob() != Job.HUNTER && getJob() != Job.KNIGHT && super.canUse();
			}
		});
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
		goalSelector.addGoal(2, new EatGoal(this));
		goalSelector.addGoal(3, new FollowFamilyGoal(this, 1.1));
		goalSelector.addGoal(4, new DepositGoal(this));
		goalSelector.addGoal(2, new GiftWalkGoal(this));
		goalSelector.addGoal(6, new FetchBabyGoal(this));
		goalSelector.addGoal(5, new StayNearParentGoal(this));
		goalSelector.addGoal(4, new DinnerGoal(this));
		goalSelector.addGoal(6, new HobbyGoal(this));
		goalSelector.addGoal(5, new CookGoal(this));
		goalSelector.addGoal(6, new CollectItemsGoal(this));
		goalSelector.addGoal(7, new FellTreeGoal(this));
		goalSelector.addGoal(7, new HarvestCropsGoal(this));
		goalSelector.addGoal(6, new TravelGoal(this));
		goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.AvoidEntityGoal<>(this, BanditEntity.class, 18.0f, 1.0, 1.4) {
			@Override
			public boolean canUse() {
				return getJob() == Job.TRAVELER && super.canUse();
			}
		});
		goalSelector.addGoal(3, new HealGoal(this));
		goalSelector.addGoal(3, new com.hearthfolk.entity.goal.ShearMooshroomGoal(this));
		goalSelector.addGoal(7, new FishGoal(this));
		goalSelector.addGoal(7, new TendFireGoal(this));
		goalSelector.addGoal(8, new NeighborGiftGoal(this));
		goalSelector.addGoal(8, new NeighborSocialGoal(this));
		goalSelector.addGoal(7, new PartyGoal(this));
		goalSelector.addGoal(5, new SortChestsGoal(this));
		goalSelector.addGoal(2, new SchoolGoal(this));
		goalSelector.addGoal(2, new TeachGoal(this));
		goalSelector.addGoal(3, new KidPlayGoal(this));
		goalSelector.addGoal(1, new StalkerCreeperGuardGoal(this));
		goalSelector.addGoal(2, new StalkerShyGoal(this));
		goalSelector.addGoal(3, new StalkerGuardGoal(this));
		goalSelector.addGoal(3, new StalkerFollowGoal(this));
		goalSelector.addGoal(5, new StalkerGiftGoal(this));
		goalSelector.addGoal(2, new StalkerCookGoal(this));
		goalSelector.addGoal(3, new RescuedFollowGoal(this));
		goalSelector.addGoal(3, new CheckInGoal(this));
		goalSelector.addGoal(3, new ActivityGoal(this));
		goalSelector.addGoal(6, new MineGoal(this));
		goalSelector.addGoal(5, new WashGoal(this));
		goalSelector.addGoal(5, new DishGoal(this));
		goalSelector.addGoal(7, new BlacksmithGoal(this));
		goalSelector.addGoal(8, new ElderStoryGoal(this));
		goalSelector.addGoal(8, new GoHomeGoal(this));
		goalSelector.addGoal(9, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(11, new RandomLookAroundGoal(this));

		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Pig.class, 10, true, false, this::shouldHunt));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, this::isGrudgeTarget));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 5, true, false, this::shouldDefendAgainst));
	}

	/** Hunters only hunt when there are plenty of adult pigs, so the herd never dies out. */
	private boolean shouldHunt(LivingEntity target) {
		if (getJob() != Job.HUNTER || !isWorkTime() || shouldFollowFamily()) return false;
		if (!(target instanceof Pig pig) || pig.isBaby() || pig.hasCustomName() || pig.isLeashed()) return false;
		List<Pig> herd = level().getEntitiesOfClass(Pig.class, getBoundingBox().inflate(24.0), p -> !p.isBaby());
		return herd.size() > MIN_PIGS_BEFORE_HUNTING - 1;
	}

	private boolean shouldDefendAgainst(LivingEntity target) {
		if (isKid() || !(target instanceof Monster) || target instanceof Creeper) return false;
		if (isStalker()) {
			// like a dog: goes for anything nasty that gets near his player
			Player owner = stalkerPlayer();
			return !stalkerAngry && owner != null && owner.distanceToSqr(target) < 256.0 && distanceToSqr(target) < 400.0;
		}
		boolean knight = getJob() == Job.KNIGHT;
		if (!(isMarried() || getJob() == Job.HUNTER || getJob() == Job.MINER || knight)) return false;
		return distanceToSqr(target) < (knight ? 576.0 : 144.0);
	}

	@Override
	public void setTarget(LivingEntity target) {
		// Never fight your spouse, and kids never fight.
		if (isKid()) return;
		if (isStalker() && target instanceof Player && (!stalkerAngry || tickCount < stalkerAttackAt)) return; // only when furious, and not before the warning is over
		if (target instanceof Player p && p.getUUID().equals(spouse) && !(isStalker() && stalkerAngry)) return;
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
		if (isKid()) return crib == null;
		return following;
	}

	public boolean isWorkTime() {
		return level().isDay() && !level().isThundering() && !isLeisureTime();
	}

	public boolean isNightOrStorm() {
		return !level().isDay() || level().isThundering();
	}

	public boolean canWork() {
		return !isKid() && !isStalker() && !isSleeping() && !shouldFollowFamily() && isWorkTime();
	}

	/** Stalkers pick up loot at any time and anywhere; everyone else only while at work. */
	public boolean canCollect() {
		return isStalker() ? !isSleeping() : canWork();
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

	private static final java.util.Set<net.minecraft.world.item.Item> STALKER_LOOT = java.util.Set.of(
			Items.BONE, Items.STRING, Items.GUNPOWDER, Items.SPIDER_EYE, Items.ROTTEN_FLESH, Items.ARROW, Items.FEATHER,
			Items.LEATHER, Items.SLIME_BALL, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.GHAST_TEAR, Items.PHANTOM_MEMBRANE,
			Items.GOLD_NUGGET, Items.MAGMA_CREAM, Items.COAL);

	/** Items a Hearthman of this job will walk over and pick up. */
	public boolean wantsItem(ItemStack s) {
		return switch (getJob()) {
			case WOODCUTTER -> s.is(ItemTags.LOGS) || s.is(ItemTags.SAPLINGS) || s.is(Items.STICK) || s.is(Items.APPLE);
			case FARMER -> s.is(Items.WHEAT) || s.is(Items.WHEAT_SEEDS) || s.is(Items.CARROT) || s.is(Items.POTATO)
					|| s.is(Items.BEETROOT) || s.is(Items.BEETROOT_SEEDS);
			case HUNTER -> s.is(Items.PORKCHOP);
			case FISHERMAN -> s.is(Items.COD) || s.is(Items.SALMON);
			case STALKER -> s.has(DataComponents.FOOD) || s.is(ItemTags.FLOWERS) || STALKER_LOOT.contains(s.getItem());
			default -> false;
		};
	}

	/** What this stack becomes on a campfire, or EMPTY if it can't be cooked. */
	public ItemStack cookResult(ItemStack in) {
		if (in.isEmpty()) return ItemStack.EMPTY;
		// Fairy cooks turn gathered mushrooms into soup
		if (in.is(Items.RED_MUSHROOM) || in.is(Items.BROWN_MUSHROOM)) return new ItemStack(Items.MUSHROOM_STEW);
		return level().getRecipeManager()
				.getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(in), level())
				.map(h -> h.value().getResultItem(level().registryAccess()).copy())
				.filter(r -> !ItemStack.isSameItem(r, in)) // dishes made by re-heating the same food are for players
				.orElse(ItemStack.EMPTY);
	}

	/** Cooks keep raw food to cook; woodcutters keep saplings; everything else goes in the chest. */
	public boolean isDepositable(ItemStack s) {
		if (s.isEmpty()) return false;
		return switch (getJob()) {
			case WOODCUTTER -> !s.is(ItemTags.SAPLINGS);
			case COOK -> cookResult(s).isEmpty();
			case SORTER -> false;
			case BLACKSMITH -> !(s.is(Items.IRON_INGOT) || s.is(Items.COAL) || s.is(Items.RAW_IRON) || s.is(Items.IRON_ORE));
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

	public int getFeeling(UUID other) {
		return feelings.getOrDefault(other, 0);
	}

	public void addFeeling(UUID other, int delta) {
		feelings.put(other, net.minecraft.util.Mth.clamp(getFeeling(other) + delta, -10, 10));
	}

	public void sparks(net.minecraft.core.particles.ParticleOptions type, int count) {
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(type, getX(), getY() + getBbHeight() + 0.2, getZ(), count, 0.4, 0.3, 0.4, 0.02);
		}
	}

	public boolean isHurt() {
		return getHealth() <= getMaxHealth() * 0.75f;
	}

	/** Index of the first edible item in the pockets, or -1. */
	public int findFoodSlot() {
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty() && s.has(DataComponents.FOOD) && !dislikesItem(s)) return i;
		}
		return -1;
	}

	/** Eats one item from the given slot: restores health by the food's nutrition. */
	public void eatSlot(int slot) {
		ItemStack s = inventory.getItem(slot);
		if (s.isEmpty() || !s.has(DataComponents.FOOD)) return;
		int nutrition = s.get(DataComponents.FOOD).nutrition();
		Dishes.Dish dish = dishOf(s);
		boolean loved = dish != null && dish == favouriteDish();
		heal(Math.max(2, nutrition) + (loved ? 2 : 0));
		addHunger(Math.max(10, nutrition * 8) + (loved ? 10 : 0));
		inventory.removeItem(slot, 1);
		playSound(SoundEvents.GENERIC_EAT, 0.6f, 1.0f);
		emote(EMOTE_EAT, 25);
		hearts(loved ? 8 : 2);
		if (loved && lastFavDay != today()) {
			lastFavDay = today();
			addMemory("Enjoyed " + dish.name() + ", " + his() + " favourite");
		}
	}

	public boolean likesItem(ItemStack s) {
		return isFavorite(s);
	}

	public boolean dislikesItem(ItemStack s) {
		if (s.isEmpty()) return false;
		if (s.is(Items.ROTTEN_FLESH) || s.is(Items.SPIDER_EYE) || s.is(Items.POISONOUS_POTATO) || s.is(Items.PUFFERFISH)) return true;
		Dishes.Dish dish = dishOf(s);
		if (dish != null && dish == dislikedDish()) return true;
		return switch (getJob()) {
			case WOODCUTTER, HUNTER, KNIGHT -> s.is(ItemTags.FLOWERS);
			case FARMER -> s.is(Items.PORKCHOP) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.BEEF) || s.is(Items.COOKED_BEEF)
					|| s.is(Items.MUTTON) || s.is(Items.COOKED_MUTTON);
			case COOK -> s.has(DataComponents.FOOD) && !cookResult(s).isEmpty();
			default -> false;
		};
	}

	public void hearts(int count) {
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + 0.2, getZ(), count, 0.4, 0.3, 0.4, 0.02);
		}
	}

	/** Counts real elapsed game days (not the time-of-day clock, which /time set can rewind). */
	// ------------------------------------------------------------------ daily life (v29)

	private BlockPos hall;
	private long lastDinnerDay = -1;
	private long lastHobbyDay = -1;
	private final java.util.List<String> gossip = new java.util.ArrayList<>();

	public void setHall(BlockPos p) {
		hall = p;
	}

	/** Village style this person grew up in: 0 Maple Hollow, 1 Maple Coast, 2 Frostbloom Hollow. */
	// ------------------------------------------------------------------ conversations (v41)

	private long talkDay = -1;
	private int talkCount;
	private long spaceUntil;

	public boolean isSpouseOf(Player p) {
		return spouse != null && spouse.equals(p.getUUID());
	}

	/** Counts a chat for today. True once they've had their fill (more than five a day). */
	public boolean talkTired() {
		long d = today();
		if (d != talkDay) {
			talkDay = d;
			talkCount = 0;
		}
		talkCount++;
		return talkCount > 5;
	}

	public String lastMemory() {
		if (memories.isEmpty()) return null;
		String m = memories.get(memories.size() - 1);
		int i = m.indexOf(": ");
		return i >= 0 ? m.substring(i + 2) : m;
	}

	public void doCuddle(Player p, boolean kiss) {
		cuddle(p, kiss);
	}

	public boolean toggleFollowing() {
		following = !following;
		if (!following) home = blockPosition();
		return following;
	}

	public int collectFor(Player p) {
		return giveInventoryTo(p);
	}

	public void showCardPublic(Player p) {
		showCard(p);
	}

	public void openMenu(net.minecraft.server.level.ServerPlayer p) {
		setup();
		getNavigation().stop();
		getLookControl().setLookAt(p, 30.0f, 30.0f);
		Conversation.open(this, p, null);
	}

	public void choose(net.minecraft.server.level.ServerPlayer p, int id) {
		setup();
		getLookControl().setLookAt(p, 30.0f, 30.0f);
		Conversation.choose(this, p, id);
	}

	public boolean isGivenSpace() {
		return level().getGameTime() < spaceUntil;
	}

	/** Everything the Stalker says. Returns his reply. */
	public String stalkerConverse(int id, net.minecraft.server.level.ServerPlayer p) {
		long now = level().getGameTime();
		boolean tired = talkTired();
		switch (id) {
			case Conversation.S_GENTLE -> {
				if (stalkerAngry) {
					return "He says nothing. His fists unclench, just slightly.";
				}
				lastCareTick = now;
				if (tired) return "He just listens, smiling faintly. He doesn't need more words.";
				stalkerFeel(1, p);
				hearts(3);
				return stalkerMood < 3 ? "\"...You're talking to me?\" He blinks, as if he can't believe it.\n\n(A little warmer.)"
						: "\"I like hearing your voice.\" He says it quietly.\n\n(He seems happier.)";
			}
			case Conversation.S_WHY -> {
				String[] lines = isMarried()
						? new String[]{"\"You're mine. I mean... we're together. I just like to be near you, love.\"", "\"Why wouldn't I follow? I'd follow you anywhere.\""}
						: new String[]{"\"You were the first to look at me. Nobody looks at me.\"", "\"I'm not following. I'm... accompanying.\"",
						"\"I just want to be near you. Is that so wrong?\""};
				return lines[random.nextInt(lines.length)];
			}
			case Conversation.S_LIKE -> {
				if (stalkerAngry) return "\"Don't. Don't say that now.\"";
				lastCareTick = now;
				if (tired) return "\"Say it again tomorrow. I'll still be here.\"";
				if (stalkerMood >= 6) {
					stalkerFeel(1, p);
					hearts(10);
					return "He freezes. \"Say it again. Please.\" His voice cracks.\n\n(♥)";
				}
				stalkerFeel(1, p);
				hearts(4);
				return "\"...Do you mean it?\" He studies your face for a long time.\n\n(He's warming to you.)";
			}
			case Conversation.S_SPACE -> {
				if (stalkerAngry) return "\"No.\" That's all he says.";
				if (stalkerMood >= 5) {
					spaceUntil = now + 3600L;
					lastCareTick = now;
					return "\"...If that's what you want. I'll be nearby.\" He slowly turns away.\n\n(He'll give you about three minutes.)";
				}
				stalkerFeel(-1, p);
				return "\"You don't want me around?\" He looks wounded.\n\n(That hurt him.)";
			}
			case Conversation.S_APOLOGISE -> {
				if (!stalkerAngry) return "\"For what?\"";
				int odds = stalkerGrudge == 0 ? 70 : stalkerGrudge == 1 ? 50 : stalkerGrudge == 2 ? 30 : 10;
				if (random.nextInt(100) < odds) {
					stalkerFeel(-stalkerMood + 1, p);
					return "He breathes out slowly. \"...Alright. Alright. Just don't leave me out like that.\"\n\n(He calms down.)";
				}
				stalkerAttackAt = Math.max(tickCount + 60, stalkerAttackAt - 40);
				return "\"Sorry doesn't undo it.\" He doesn't look at you.\n\n(It didn't work. Try a favourite gift, or run!)";
			}
			case Conversation.S_DAY -> {
				if (tired) return "\"We've talked all day. It was perfect.\"";
				lastCareTick = now;
				stalkerFeel(1, p);
				String[] lines = {"\"I watched you work today. You're wonderful at it.\"", "\"I counted the flowers I picked for you. Eleven.\"",
						"\"Thank you for letting me stay close.\""};
				return lines[random.nextInt(lines.length)] + "\n\n(♥)";
			}
			default -> {
				return "He tilts his head.";
			}
		}
	}

	/** The priest's prayer: calms every furious Stalker that belongs to this player. Returns how many calmed down. */
	public int pacifyStalkers(Player p) {
		int n = 0;
		for (HearthmanEntity h : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(64.0),
				e -> e.isStalker() && e.stalkerAngry && p.getUUID().equals(e.stalkerOwner))) {
			h.stalkerFeel(-h.stalkerMood + 1, p);
			n++;
		}
		return n;
	}

	public int getStalkerMood() {
		return stalkerMood;
	}

	// ------------------------------------------------------------------ social life (v47)

	private UUID crush;
	private UUID jealousOf;
	private long jealousUntil = -1;
	private UUID makeUpWith;
	private long makeUpAt = -1;
	private boolean funInit = true;
	private final java.util.ArrayList<Object[]> lineQueue = new java.util.ArrayList<>();
	/** Where this villager is dancing right now (others nearby may join), or null. */
	public BlockPos danceSpot;

	public int getFun() {
		return entityData.get(DATA_FUN);
	}

	public void addFun(int d) {
		entityData.set(DATA_FUN, net.minecraft.util.Mth.clamp(getFun() + d, 0, 100));
	}

	public int getLove() {
		return entityData.get(DATA_LOVE);
	}

	public UUID getCrush() {
		return crush;
	}

	public void setCrush(UUID id) {
		crush = id;
	}

	public void setJealous(UUID rival, long until) {
		jealousOf = rival;
		jealousUntil = until;
	}

	public UUID takeJealousy() {
		if (jealousOf == null || level().getGameTime() > jealousUntil) {
			jealousOf = null;
			return null;
		}
		UUID r = jealousOf;
		jealousOf = null;
		return r;
	}

	public void scheduleMakeUp(UUID other, long at) {
		makeUpWith = other;
		makeUpAt = at;
	}

	public UUID takeMakeUp() {
		if (makeUpWith == null || level().getGameTime() < makeUpAt) return null;
		UUID u = makeUpWith;
		makeUpWith = null;
		return u;
	}

	/** Say something a little later (for conversations, where each person speaks in turn). */
	public void sayLater(String text, int delayTicks) {
		lineQueue.add(new Object[]{tickCount + delayTicks, text});
	}

	private void queueTick() {
		if (lineQueue.isEmpty() || tickCount % 10 != 0) return;
		Object[] first = lineQueue.get(0);
		if (tickCount >= (Integer) first[0]) {
			lineQueue.remove(0);
			speak((String) first[1]);
			sayUntil = tickCount + 100;
		}
	}

	/** Fun slowly drains; whoever they are fond of is tracked as a crush, and the love bar follows their feeling. */
	private void socialTick() {
		if (level().isClientSide || isStalker()) return;
		if (isInfant() || isKid()) {
			entityData.set(DATA_FUN, 100);
			return;
		}
		if (funInit) {
			funInit = false;
			entityData.set(DATA_FUN, 45 + random.nextInt(46));
		}
		if (tickCount % 300 == 0 && !isSleeping() && getFun() > 0) addFun(-1);
		if (getFun() < 25 && tickCount % 1200 == 0 && !isSleeping()) speak("I'm so bored...");
		if (tickCount % 40 == 0) emotionTick();
		if (tickCount % 100 == 0) ambitionCheck();
		jobTick();
		if (tickCount % (secret() == SecretDrive.ROMANTIC ? 200 : 400) == 0 && canCourt()) {
			HearthmanEntity cur = null;
			if (crush != null) {
				for (HearthmanEntity e : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(48.0), e -> e.getUUID().equals(crush))) cur = e;
			}
			if (cur == null || !canCourt(cur)) {
				crush = null;
				int best = 0;
				for (HearthmanEntity c : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(40.0), e -> e != this && e.isAlive())) {
					if (canCourt(c) && getFeeling(c.getUUID()) > best) {
						best = getFeeling(c.getUUID());
						crush = c.getUUID();
					}
				}
			}
		}
		int love = 0;
		if (crush != null && canCourt()) love = net.minecraft.util.Mth.clamp(getFeeling(crush) * 10, 0, 100);
		else if (mate != null) love = net.minecraft.util.Mth.clamp(60 + getFeeling(mate) * 4, 60, 100);
		if (love != getLove()) entityData.set(DATA_LOVE, love);
	}

	// ------------------------------------------------------------------ travellers (v40)

	private int[] route;
	private int routeIdx;
	private int routeDir = 1;
	private long lingerUntil;

	public void setRoute(int[] xz, int idx, int dir) {
		route = xz;
		routeIdx = idx;
		routeDir = dir;
	}

	public int routeLength() {
		return route == null ? 0 : route.length / 2;
	}

	public int getRouteIdx() {
		return routeIdx;
	}

	public void setRouteIdx(int i) {
		routeIdx = i;
	}

	public int getRouteDir() {
		return routeDir;
	}

	public boolean isLingering() {
		return tickCount < lingerUntil;
	}

	/** The route point's block position at ground level, or null if its chunk isn't loaded. */
	public BlockPos routePoint(int i) {
		if (route == null || i < 0 || i >= route.length / 2) return null;
		int x = route[i * 2];
		int z = route[i * 2 + 1];
		if (!level().hasChunk(x >> 4, z >> 4)) return null;
		return new BlockPos(x, level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
	}

	/** Reached the end of the road: greet the village, share news, rest a while, then walk back the way they came. */
	public void travelerArrive() {
		routeDir = -routeDir;
		routeIdx = Math.max(0, Math.min(routeLength() - 1, routeIdx + routeDir));
		lingerUntil = tickCount + 700;
		String[] lines = {"What a fine village!", "Ah, rest at last.", "Greetings, neighbours!", "The road was kind today."};
		speak(lines[random.nextInt(lines.length)]);
		shareNews("A traveller arrived with news from the next village", 30.0);
		addMemory("Reached a village after a long walk");
	}

	private void travelerTick() {
		if (route == null) {
			discard();
			return;
		}
		if (tickCount % 60 == 0 && level().getNearestPlayer(this, 150.0) == null) discard();
	}

	public void setRegion(int r) {
		entityData.set(DATA_REGION, r);
	}

	public int getRegion() {
		return entityData.get(DATA_REGION);
	}

	public BlockPos getHall() {
		return hall;
	}

	/** Mid-afternoon free time for ordinary villagers: no chores, time for a hobby and a chat. */
	public boolean isLeisureTime() {
		if (isKid() || isStalker() || isNoble() || isCaptive()) return false;
		Job j = getJob();
		if (j == Job.KNIGHT || j == Job.MINER) return false;
		if (!level().isDay() || level().isThundering()) return false;
		if (j == Job.UNEMPLOYED) return true;
		long t = level().getDayTime() % 24000L;
		return t >= 8500L && t < 11000L;
	}

	/** True while there's free time to chat or give gifts, as well as during work hours. */
	public boolean canMingle() {
		return canWork() || (isLeisureTime() && !isSleeping() && !shouldFollowFamily());
	}

	public boolean dinnerTime() {
		long t = level().getDayTime() % 24000L;
		return t >= 11000L && t < 13200L && !level().isThundering();
	}

	public boolean wantsDinner() {
		if (!dinnerTime() || hall == null || lastDinnerDay == today()) return false;
		if (isInfant() || isNoble() || isStalker() || isCaptive() || isSleeping() || shouldFollowFamily() || following || onTrip) return false;
		if (activityKind != 0 || getTarget() != null) return false;
		return getJob() != Job.KNIGHT && getJob() != Job.MINER;
	}

	public void markDinner() {
		lastDinnerDay = today();
	}

	public boolean hobbyDoneToday() {
		return lastHobbyDay == today();
	}

	public void markHobby() {
		lastHobbyDay = today();
	}

	public Hobby getHobby() {
		return Hobby.of(getUUID(), getRegion());
	}

	public void holdItem(ItemStack stack) {
		setItemSlot(EquipmentSlot.MAINHAND, stack);
		setDropChance(EquipmentSlot.MAINHAND, 0.0f);
	}

	public void restoreGear() {
		applyJobGear();
	}

	/** How the day is going: negative is glum, positive is cheerful. */
	public int moodScore() {
		int s = 0;
		if (getHunger() < 25) s -= 2;
		else if (getHunger() < 45) s -= 1;
		else if (getHunger() >= 80) s += 1;
		if (getHygiene() < 25) s -= 1;
		else if (getHygiene() >= 80) s += 1;
		if (scandalUntil >= 0 && today() < scandalUntil) s -= 2;
		if (lastDinnerDay == today()) s += 1;
		if (lastHobbyDay == today()) s += 1;
		if (!isKid() && getFun() < 20) s -= 1;
		else if (getFun() >= 80) s += 1;
		return s;
	}

	public boolean isGlum() {
		return moodScore() <= -2;
	}

	/** Spreads a piece of news to everyone in earshot. */
	public void shareNews(String text, double radius) {
		hearNews(text);
		for (HearthmanEntity e : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(radius, 8.0, radius),
				e -> e != this && !e.isInfant() && !e.isStalker() && e.isAlive())) {
			e.hearNews(text);
		}
	}

	public void hearNews(String text) {
		if (gossip.contains(text)) return;
		gossip.add(text);
		while (gossip.size() > 3) gossip.remove(0);
		addMemory("Heard: " + text);
	}

	public String pickGossip() {
		return gossip.isEmpty() ? null : gossip.get(random.nextInt(gossip.size()));
	}

	public boolean knows(String text) {
		return gossip.contains(text);
	}

	// ------------------------------------------------------------------ villagers marrying villagers (v30)

	private UUID mate;
	private String mateName = "";

	public boolean isMated() {
		return mate != null;
	}

	public UUID getMate() {
		return mate;
	}

	/** Single grown-up villagers (not knights, nobles or elders) can fall for one another. */
	public boolean canCourt() {
		return spouse == null && mate == null && !isKid() && !isInfant() && !isElder() && !isStalker() && !isNoble()
				&& !isCaptive() && getJob() != Job.KNIGHT && (getJob() != Job.TRAVELER || isLingering()) && getJob() != Job.PRIEST;
	}

	public boolean canCourt(HearthmanEntity other) {
		return canCourt() && other.canCourt() && isFemale() != other.isFemale();
	}

	private void settleWith(HearthmanEntity partner) {
		route = null;
		routeIdx = 0;
		lingerUntil = 0;
		setJob(isFemale() ? Job.COOK : Job.FARMER);
		home = partner.home != null ? partner.home : partner.blockPosition();
		applyJobGear();
		setPersistenceRequired();
	}

	/** Two villagers marry: the bride moves in with the groom. */
	public void wed(HearthmanEntity other) {
		// a traveller who marries a villager settles down in the villager's village
		if (getJob() == Job.TRAVELER) settleWith(other);
		if (other.getJob() == Job.TRAVELER) other.settleWith(this);
		mate = other.getUUID();
		mateName = other.displayName();
		other.mate = getUUID();
		other.mateName = displayName();
		family = isFemale() ? getUUID() : other.getUUID();
		other.family = family;
		long wedTick = level().getGameTime();
		marriedTick = wedTick;
		other.marriedTick = wedTick;
		lastChildTick = -1;
		other.lastChildTick = -1;
		if (isFemale() && !other.isFemale()) {
			if (other.home != null) home = other.home;
		} else if (home != null) {
			other.home = home;
		}
		for (HearthmanEntity e : new HearthmanEntity[]{this, other}) {
			e.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.WEDDING_RING));
			e.setDropChance(EquipmentSlot.OFFHAND, 0.0f);
			e.hearts(15);
			e.addMemory("Married " + (e == this ? other.displayName() : displayName()) + " \u2665");
			e.speak("We're wed!");
		}
		playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.8, getZ(), 12, 0.6, 0.5, 0.6, 0.1);
			sl.sendParticles(ParticleTypes.HEART, other.getX(), other.getY() + 1.8, other.getZ(), 12, 0.6, 0.5, 0.6, 0.1);
		}
		shareNews(displayName() + " and " + other.displayName() + " got married", 40.0);
		for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48.0))) {
			p.sendSystemMessage(Component.literal("\u2665 " + displayName() + " and " + other.displayName()
					+ " have fallen in love and married!").withStyle(ChatFormatting.GOLD));
		}
	}

	// ------------------------------------------------------------------ gifts handed over in person, villager families (v31)

	private ItemStack pendingGift = ItemStack.EMPTY;
	private UUID giftFor;
	private int giftTimer;
	private long restoreGearAt = -1;
	private UUID family;
	private int kidsBorn;
	private long lastAnniversary = -1;
	private boolean anniversaryPending;

	public boolean hasPendingGift() {
		return !pendingGift.isEmpty() && giftFor != null;
	}

	public Player getGiftPlayer() {
		return giftFor == null ? null : level().getPlayerByUUID(giftFor);
	}

	public int bumpGiftTimer() {
		return ++giftTimer;
	}

	/** The villager will now walk up to the player and hand this over. */
	public void offerGift(Player p, ItemStack gift) {
		if (gift.isEmpty()) return;
		if (hasPendingGift()) {
			ItemStack rest = inventory.addItem(gift);
			if (!rest.isEmpty()) spawnAtLocation(rest);
			return;
		}
		pendingGift = gift;
		giftFor = p.getUUID();
		giftTimer = 0;
		holdItem(gift.copy());
	}

	public void cancelGift() {
		if (!pendingGift.isEmpty()) {
			ItemStack rest = inventory.addItem(pendingGift);
			if (!rest.isEmpty()) spawnAtLocation(rest);
		}
		pendingGift = ItemStack.EMPTY;
		giftFor = null;
		applyJobGear();
	}

	public void handOverGift(Player p) {
		ItemStack g = pendingGift;
		pendingGift = ItemStack.EMPTY;
		giftFor = null;
		applyJobGear();
		tossTo(p, g);
	}

	/** Holds the item out and flicks it to the player, who picks it up as it lands. */
	public void tossTo(Player p, ItemStack g) {
		if (g.isEmpty()) return;
		swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		lookAt(p, 30.0f, 30.0f);
		net.minecraft.world.entity.item.ItemEntity it = new net.minecraft.world.entity.item.ItemEntity(level(), getX(), getEyeY() - 0.3, getZ(), g);
		double dx = p.getX() - getX();
		double dz = p.getZ() - getZ();
		double len = Math.max(0.2, Math.sqrt(dx * dx + dz * dz));
		it.setDeltaMovement(dx / len * 0.22, 0.18, dz / len * 0.22);
		it.setPickUpDelay(12);
		it.setTarget(p.getUUID());
		level().addFreshEntity(it);
		playSound(SoundEvents.ITEM_PICKUP, 0.6f, 1.2f);
		p.displayClientMessage(Component.literal(displayName() + " hands you " + g.getHoverName().getString() + " \u2665")
				.withStyle(ChatFormatting.LIGHT_PURPLE), true);
	}

	/** A neighbour is briefly seen holding what they were just given. */
	public void showHeld(ItemStack stack, int ticks) {
		holdItem(stack);
		restoreGearAt = tickCount + ticks;
	}

	private void villageCoupleTick() {
		if (tickCount % 100 != 0 || family == null || kidsBorn >= 3 || isSleeping()) return;
		long now = level().getGameTime();
		if (marriedTick < 0) marriedTick = now;
		long since = lastChildTick < 0 ? marriedTick : lastChildTick;
		if (now - since < 48000L || !level().isDay() || !hasBedNearby()) return;
		HearthmanEntity partner = null;
		for (HearthmanEntity e : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(64.0), e -> e.getUUID().equals(mate))) {
			partner = e;
		}
		if (partner == null) return;
		lastChildTick = now;
		partner.lastChildTick = now;
		haveVillagerChild(partner);
	}

	private void haveVillagerChild(HearthmanEntity partner) {
		HearthmanEntity kid = ModEntities.HEARTHMAN.create(level());
		if (kid == null) return;
		kid.setJob(Job.KID);
		kid.setInfant(true);
		kid.setFemale(random.nextBoolean());
		kid.family = family;
		kid.parentId = getUUID();
		kid.birthDay = today();
		kid.home = getHome();
		// a village child takes after one of its parents's villages, picked at random
		kid.setRegion(random.nextBoolean() ? getRegion() : partner.getRegion());
		kid.moveTo(getX(), getY(), getZ(), getYRot(), 0.0f);
		kid.setup();
		level().addFreshEntity(kid);
		startCarry(kid);
		speak("Welcome, little one!");
		partner.speak("Our little one!");
		kidsBorn++;
		partner.kidsBorn = kidsBorn;
		hearts(15);
		partner.hearts(15);
		addMemory("Welcomed baby " + kid.displayName());
		partner.addMemory("Welcomed baby " + kid.displayName());
		shareNews("A baby was born to " + displayName() + " and " + partner.displayName(), 40.0);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.0, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
		}
		for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48.0))) {
			p.sendSystemMessage(Component.literal("A baby was born to " + displayName() + " and " + partner.displayName()
					+ "! Say hello to " + kid.displayName() + ". \u2665").withStyle(ChatFormatting.GOLD));
		}
	}

	/** A weekly wedding anniversary: the spouse walks over, wishes you well and hands you a dish. */
	private void anniversaryCheck(Player p) {
		if (marriedDay < 0 || pendingCheckIn || anniversaryPending) return;
		long days = today() - marriedDay;
		if (days <= 0 || days % 7 != 0 || lastAnniversary == today() || !level().isDay()) return;
		if (distanceToSqr(p) > 64.0 * 64.0) return;
		lastAnniversary = today();
		anniversaryPending = true;
		pendingCheckIn = true;
		checkTimer = 0;
	}

	private void deliverAnniversary(Player player) {
		anniversaryPending = false;
		pendingCheckIn = false;
		long now = level().getGameTime();
		long days = today() - marriedDay;
		lastCheckInTick = now;
		lastInteract = now;
		emote(EMOTE_CHEER, 60);
		hearts(12);
		addFeeling(player.getUUID(), 3);
		addMemory("Celebrated " + days + " days of marriage with " + player.getName().getString());
		speak("Happy anniversary!");
		player.sendSystemMessage(Component.literal(displayName() + ": \"It's been " + days
				+ " days since we wed. Happy anniversary, my love!\" \u2665").withStyle(ChatFormatting.LIGHT_PURPLE));
		offerGift(player, favouriteDish().create());
	}

	// ------------------------------------------------------------------ parents and their little ones (v33)

	private UUID parentId;
	private int carryUntil;
	private int nextCarry;
	private int nextRecognize;

	public UUID getParentId() {
		return parentId;
	}

	public boolean isParentOf(HearthmanEntity kid) {
		if (kid == this || !kid.isKid()) return false;
		if (kid.parentId != null && kid.parentId.equals(getUUID())) return true;
		return family != null && family.equals(kid.family);
	}

	// ------------------------------------------------------------------ inner life (v51): skills, ambitions, secrets, moods, job changes

	private int[] skillXp = new int[Job.values().length];
	private long lastSkillGain;
	private int ambIdx = -1;
	private int ambDone;
	private long ambPause;
	private int chatCount;
	private int hobbyCount;
	private int secretIdx = -1;
	private boolean secretKnown;
	private int unrest;
	private long lastUnrestDay = -1;
	private int joblessDays;
	private int formerJob = -1;
	private long inspiredUntil;
	private long nextThought = 1500;

	private static final int[] SKILL_STEPS = {0, 40, 150, 350, 700};
	private static final String[] SKILL_NAMES = {"Novice", "Apprentice", "Skilled", "Expert", "Master"};

	public void awardSkill(int n) {
		if (hasSkills()) gainSkill(n);
	}

	public boolean hasSkills() {
		return switch (getJob()) {
			case WOODCUTTER, FARMER, HUNTER, COOK, BLACKSMITH, FISHERMAN, LODGEKEEPER, HEALER, MINER, SORTER, TEACHER -> true;
			default -> false;
		};
	}

	public int skillLevel() {
		if (!hasSkills()) return 0;
		int xp = skillXp[getJob().ordinal()];
		int lvl = 0;
		for (int i = 0; i < SKILL_STEPS.length; i++) if (xp >= SKILL_STEPS[i]) lvl = i;
		return lvl;
	}

	public String skillTitle() {
		return hasSkills() ? SKILL_NAMES[skillLevel()] : "";
	}

	/** Experienced workers sometimes get a little extra out of what they make. */
	public boolean skillBonus() {
		return random.nextInt(100) < skillLevel() * 10;
	}

	@Override
	public void swing(InteractionHand hand, boolean updateSelf) {
		super.swing(hand, updateSelf);
		if (!level().isClientSide && hasSkills() && canWork() && tickCount - lastSkillGain >= 40) {
			lastSkillGain = tickCount;
			gainSkill(1);
		}
	}

	private void gainSkill(int n) {
		int before = skillLevel();
		skillXp[getJob().ordinal()] += n;
		if (skillLevel() > before) {
			speak("I'm getting really good at this!");
			hearts(6);
			addFun(10);
			sparks(ParticleTypes.HAPPY_VILLAGER, 8);
			inspiredUntil = level().getGameTime() + 2400;
			remember("Became a " + skillTitle() + " " + getJob().title.toLowerCase());
		}
	}

	// --- ambitions

	public Ambition ambition() {
		if (ambIdx < 0) ambIdx = Math.floorMod(getUUID().hashCode() >> 4, Ambition.values().length);
		Ambition a = Ambition.byIndex(ambIdx);
		if (a == Ambition.MASTER && !hasSkills()) return Ambition.SOCIALITE;
		return a;
	}

	public void noteChat() {
		chatCount++;
	}

	public void noteHobby() {
		hobbyCount++;
	}

	private int bestFriends() {
		int n = 0;
		for (int v : feelings.values()) if (v >= 8) n++;
		return n;
	}

	public int ambitionProgress() {
		return switch (ambition()) {
			case MASTER -> Math.min(100, skillLevel() * 25);
			case FAMILY -> Math.min(100, kidsBorn * 50);
			case FRIENDS -> Math.min(100, bestFriends() * 34);
			case SOCIALITE -> Math.min(100, chatCount * 4);
			case HOBBYIST -> Math.min(100, hobbyCount * 100 / 15);
			case SWEETHEART -> (spouse != null || mate != null) ? 100 : Math.min(60, getLove() / 2);
		};
	}

	private void ambitionCheck() {
		if (level().getGameTime() < ambPause || ambitionProgress() < 100) return;
		Ambition done = ambition();
		ambDone++;
		ambPause = level().getGameTime() + 6000;
		chatCount = 0;
		hobbyCount = 0;
		speak("I did it! " + done.title + "!");
		hearts(12);
		addFun(60);
		sparks(ParticleTypes.HAPPY_VILLAGER, 20);
		sparks(ParticleTypes.NOTE, 6);
		inspiredUntil = level().getGameTime() + 4800;
		remember("Achieved a life goal: " + done.title);
		for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24.0))) {
			p.sendSystemMessage(Component.literal(displayName() + " achieved a life goal: " + done.title + "! \u2605").withStyle(ChatFormatting.GOLD));
		}
		shareNews(displayName() + " achieved a life goal: " + done.title, 30.0);
		int old = ambIdx;
		int n = Ambition.values().length;
		for (int i = 1; i <= n; i++) {
			ambIdx = Math.floorMod(old + i, n);
			if (ambition() == Ambition.byIndex(ambIdx) && ambitionProgress() < 100) break;
		}
	}

	// --- secret drives

	public SecretDrive secret() {
		if (secretIdx < 0) secretIdx = Math.floorMod(getUUID().hashCode() >> 9, SecretDrive.values().length);
		return SecretDrive.byIndex(secretIdx);
	}

	public boolean isSecretKnown() {
		return secretKnown;
	}

	public void revealSecret() {
		secretKnown = true;
		remember("Confided a secret: " + secret().title.toLowerCase());
	}

	private String secretHint() {
		return switch (secret()) {
			case WANDERLUST -> "I wonder what lies beyond the hills...";
			case ARTIST -> "Roses are red... no, that's not right...";
			case ROMANTIC -> "Is that a sparkle in their eye?";
			case GOSSIP -> "If only I knew what they were whispering about.";
			case KIND -> "I hope everyone has eaten today.";
		};
	}

	// --- moods and thoughts

	public Emotion getEmotion() {
		return Emotion.byIndex(entityData.get(DATA_EMOTION));
	}

	private Emotion computeEmotion() {
		long now = level().getGameTime();
		if (jealousOf != null && now < jealousUntil) return Emotion.JEALOUS;
		if (scandalUntil >= 0 && today() < scandalUntil) return Emotion.ANGRY;
		if (unrest >= 2) return Emotion.RESTLESS;
		if (getLove() >= 50 && canCourt()) return Emotion.FLIRTY;
		if (getHunger() < 30) return Emotion.HUNGRY;
		if (getHygiene() < 25) return Emotion.GRUBBY;
		if (getFun() < 25) return Emotion.BORED;
		if (now < inspiredUntil) return Emotion.INSPIRED;
		int m = moodScore();
		if (m <= -2) return Emotion.SAD;
		if (m >= 2) return Emotion.HAPPY;
		return Emotion.CONTENT;
	}

	private void emotionTick() {
		if (isKid() || isStalker() || isCaptive()) return;
		Emotion e = computeEmotion();
		if (e.ordinal() != entityData.get(DATA_EMOTION)) entityData.set(DATA_EMOTION, e.ordinal());
		if (tickCount % 160 == 0 && !isSleeping() && level() instanceof ServerLevel sl) {
			switch (e) {
				case ANGRY, JEALOUS -> sparks(ParticleTypes.ANGRY_VILLAGER, 1);
				case FLIRTY -> sparks(ParticleTypes.HEART, 1);
				case HAPPY, INSPIRED -> sparks(ParticleTypes.HAPPY_VILLAGER, 2);
				case SAD -> sl.sendParticles(ParticleTypes.FALLING_WATER, getX(), getEyeY(), getZ(), 3, 0.15, 0.05, 0.15, 0.0);
				case RESTLESS -> sparks(ParticleTypes.SMOKE, 2);
				default -> { }
			}
		}
		if (tickCount >= nextThought) {
			nextThought = tickCount + 1800 + random.nextInt(1800);
			if (!isSleeping() && getSay().isEmpty() && level().getNearestPlayer(this, 18.0) != null) {
				String t;
				int roll = random.nextInt(100);
				if (roll < 20 && ambitionProgress() < 100) t = "Someday I'd like to " + ambition().text + ".";
				else if (roll < 35 && !secretKnown) t = secretHint();
				else t = e.thoughts[random.nextInt(e.thoughts.length)];
				speak("(" + t + ")");
			}
		}
	}

	// --- relationships

	public String relationTo(HearthmanEntity o) {
		UUID id = o.getUUID();
		if (id.equals(mate)) return "Sweetheart";
		if (id.equals(parentId) || getUUID().equals(o.parentId) || (family != null && family.equals(o.family))) return "Family";
		if (id.equals(crush)) return "Crush";
		int f = getFeeling(id);
		if (f >= 8) return "Best friend";
		if (f >= 4) return "Friend";
		if (f <= -8) return "Enemy";
		if (f <= -4) return "Rival";
		if (f >= 1) return "Acquaintance";
		return "Stranger";
	}

	private void lifeCard(Player player) {
		if (isKid() || isStalker()) return;
		Emotion em = getEmotion();
		player.sendSystemMessage(Component.literal("Feeling: " + em.label).withStyle(em.colour));
		if (hasSkills()) {
			player.sendSystemMessage(Component.literal("Skill: " + skillTitle() + " " + getJob().title.toLowerCase()
					+ " (" + skillXp[getJob().ordinal()] + " xp)").withStyle(ChatFormatting.AQUA));
		}
		Ambition a = ambition();
		player.sendSystemMessage(Component.literal("Life goal: " + a.title + " (" + ambitionProgress() + "%)"
				+ (ambDone > 0 ? "   Goals achieved: " + ambDone : "")).withStyle(ChatFormatting.GOLD));
		player.sendSystemMessage(Component.literal("Secret: " + (secretKnown ? secret().title : "??? (win their trust with a deep talk)"))
				.withStyle(ChatFormatting.DARK_PURPLE));
		java.util.List<HearthmanEntity> others = new java.util.ArrayList<>(level().getEntitiesOfClass(HearthmanEntity.class,
				getBoundingBox().inflate(64.0, 16.0, 64.0), e -> e != this && e.isAlive() && !e.isStalker() && !e.isCaptive()
						&& (feelings.containsKey(e.getUUID()) || !relationTo(e).equals("Stranger"))));
		others.sort((x, y) -> Integer.compare(Math.abs(getFeeling(y.getUUID())), Math.abs(getFeeling(x.getUUID()))));
		int shown = 0;
		for (HearthmanEntity o : others) {
			String rel = relationTo(o);
			if (rel.equals("Stranger") || rel.equals("Acquaintance")) continue;
			ChatFormatting col = rel.equals("Rival") || rel.equals("Enemy") ? ChatFormatting.RED : rel.equals("Sweetheart") || rel.equals("Crush") ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN;
			player.sendSystemMessage(Component.literal(rel + ": " + o.displayName()).withStyle(col));
			if (++shown >= 5) break;
		}
	}

	/** The short extra line in the talk box: how they feel and what they are working towards. */
	public String talkLine() {
		if (isKid() || isStalker()) return "";
		return getEmotion().label + " \u00b7 Goal: " + ambition().title;
	}

	// --- changing jobs

	private static boolean in(Job j, Job... list) {
		for (Job x : list) if (x == j) return true;
		return false;
	}

	private boolean traitClashes(Job j) {
		return switch (getTrait()) {
			case SHY -> in(j, Job.HEALER, Job.LODGEKEEPER);
			case ADVENTUROUS -> in(j, Job.FARMER, Job.COOK, Job.BLACKSMITH, Job.LODGEKEEPER);
			case HOMEBODY -> in(j, Job.HUNTER, Job.FISHERMAN, Job.WOODCUTTER);
			case GRUMPY -> in(j, Job.HEALER, Job.LODGEKEEPER);
			case ROMANTIC -> in(j, Job.BLACKSMITH, Job.WOODCUTTER);
			case CHEERFUL -> false;
		};
	}

	private boolean hobbyClashes(Job j) {
		return switch (getHobby()) {
			case READING -> j == Job.HUNTER;
			case GARDENING -> j == Job.WOODCUTTER;
			case BIRDWATCHING -> j == Job.HUNTER;
			case SINGING -> j == Job.BLACKSMITH;
			default -> false;
		};
	}

	private boolean hobbyMatches(Job j) {
		return switch (getHobby()) {
			case WHITTLING -> j == Job.WOODCUTTER;
			case GARDENING -> j == Job.FARMER;
			case FISHING -> j == Job.FISHERMAN;
			case KNITTING -> j == Job.LODGEKEEPER;
			case READING -> j == Job.HEALER;
			default -> false;
		};
	}

	/** How badly a job suits this person's nature: 2 or more means they will grow unhappy in it. */
	private int clash(Job j) {
		int s = 0;
		if (traitClashes(j)) s += 2;
		if (hobbyClashes(j)) s += 1;
		if (hobbyMatches(j)) s -= 1;
		if (j == getJob() && secret() == SecretDrive.WANDERLUST) s += 1;
		return Math.max(0, s);
	}

	private String clashReason(Job j) {
		if (traitClashes(j)) return "a " + getTrait().title.toLowerCase() + " person doesn't suit " + j.title.toLowerCase() + " work";
		if (hobbyClashes(j)) return "it keeps them from their love of " + getHobby().title.toLowerCase();
		return "it was never really for them";
	}

	private boolean canQuit(Job j) {
		return in(j, Job.WOODCUTTER, Job.FARMER, Job.HUNTER, Job.COOK, Job.BLACKSMITH, Job.FISHERMAN, Job.LODGEKEEPER, Job.HEALER);
	}

	private boolean workplaceExists(Job j) {
		if (!(level() instanceof ServerLevel)) return false;
		BlockPos h = getHome();
		if (j == Job.HUNTER) return level().getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, getBoundingBox().inflate(24.0), p -> !p.isBaby()).size() >= 3;
		if (j == Job.FARMER && getRegion() == 3) {
			return !level().getEntitiesOfClass(net.minecraft.world.entity.animal.MushroomCow.class, getBoundingBox().inflate(30.0)).isEmpty();
		}
		boolean logs = false, farm = false, fire = false, chest = false;
		for (BlockPos p : BlockPos.betweenClosed(h.offset(-20, -4, -20), h.offset(20, 5, 20))) {
			if (!level().isLoaded(p)) continue;
			BlockState b = level().getBlockState(p);
			if (b.is(net.minecraft.tags.BlockTags.LOGS)) logs = true;
			else if (b.is(Blocks.FARMLAND)) farm = true;
			else if (b.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock && b.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) fire = true;
			else if (b.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) chest = true;
		}
		return switch (j) {
			case WOODCUTTER -> logs;
			case FARMER -> farm;
			case COOK -> fire && chest;
			case FISHERMAN -> getRegion() == 1;
			case LODGEKEEPER -> getRegion() == 2 && fire;
			default -> false;
		};
	}

	private java.util.List<Job> openJobs() {
		java.util.List<Job> pool = new java.util.ArrayList<>();
		if (getRegion() == 3) {
			pool.add(Job.FARMER);
			pool.add(Job.COOK);
		} else {
			pool.add(Job.WOODCUTTER);
			pool.add(Job.FARMER);
			pool.add(Job.HUNTER);
			pool.add(Job.COOK);
			if (getRegion() == 1) pool.add(Job.FISHERMAN);
			if (getRegion() == 2) pool.add(Job.LODGEKEEPER);
		}
		java.util.List<Job> ok = new java.util.ArrayList<>();
		for (Job j : pool) {
			if (j != getJob() && clash(j) < 2 && workplaceExists(j)) ok.add(j);
		}
		return ok;
	}

	private void takeJob(Job j, String why) {
		Job old = getJob();
		formerJob = old.ordinal();
		setJob(j);
		applyJobGear();
		unrest = 0;
		joblessDays = 0;
		inspiredUntil = level().getGameTime() + 3600;
		speak("A new start: " + j.title.toLowerCase() + "!");
		hearts(6);
		sparks(ParticleTypes.HAPPY_VILLAGER, 10);
		remember(old == Job.UNEMPLOYED ? "Found work as a " + j.title.toLowerCase() : "Switched from " + old.title.toLowerCase() + " to " + j.title.toLowerCase() + ": " + why);
		shareNews(displayName() + " is now working as a " + j.title.toLowerCase(), 40.0);
	}

	private void quitJob(String why) {
		Job old = getJob();
		formerJob = old.ordinal();
		setJob(Job.UNEMPLOYED);
		applyJobGear();
		unrest = 0;
		joblessDays = 0;
		getNavigation().stop();
		speak("I quit! It just wasn't for me.");
		remember("Quit work as a " + old.title.toLowerCase() + ": " + why);
		shareNews(displayName() + " quit their job as a " + old.title.toLowerCase() + " (" + why + ")", 40.0);
		for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(32.0))) {
			p.sendSystemMessage(Component.literal(displayName() + " quit their job as a " + old.title.toLowerCase() + " because " + why + ".")
					.withStyle(ChatFormatting.GRAY));
		}
	}

	private void jobTick() {
		if (isKid() || isStalker() || isCaptive() || spouse != null || isNoble() || level().isClientSide) return;
		long day = today();
		if (day == lastUnrestDay) return;
		lastUnrestDay = day;
		Job j = getJob();
		if (j == Job.UNEMPLOYED) {
			joblessDays++;
			if (joblessDays >= 3 && random.nextInt(100) < 35) {
				java.util.List<Job> ok = openJobs();
				if (!ok.isEmpty()) takeJob(ok.get(random.nextInt(ok.size())), "");
			}
			return;
		}
		if (!canQuit(j)) return;
		if (clash(j) >= 2) unrest++;
		else if (unrest > 0) unrest--;
		if (unrest >= 3 && random.nextInt(100) < 60) {
			String why = clashReason(j);
			java.util.List<Job> ok = openJobs();
			if (!ok.isEmpty()) takeJob(ok.get(random.nextInt(ok.size())), why);
			else quitJob(why);
		}
	}

	// ------------------------------------------------------------------ baby care (cribs, hunger, crying)

	private BlockPos crib;
	private long lastCryMessage = -10000;

	/** One of the player's own babies or toddlers (the ones that need feeding). */
	public boolean playerKid() {
		return isKid() && spouse != null;
	}

	public boolean isChildOf(Player p) {
		return playerKid() && spouse.equals(p.getUUID());
	}

	public BlockPos getCrib() {
		return crib;
	}

	public void tuckIn(BlockPos pos) {
		crib = pos.immutable();
		getNavigation().stop();
		if (isPassenger()) stopRiding();
		setDeltaMovement(0, 0, 0);
		teleportTo(pos.getX() + 0.5, pos.getY() + 0.375, pos.getZ() + 0.5);
		if (!isInfant()) restrictTo(crib, 6);
		hearts(4);
		level().playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.8f, 1.2f);
	}

	public void releaseCrib() {
		crib = null;
		clearRestriction();
		hearts(2);
	}

	private void cribTick() {
		if (crib == null) return;
		if (!(level().getBlockState(crib).getBlock() instanceof com.hearthfolk.registry.CribBlock)) {
			releaseCrib();
			return;
		}
		if (isInfant() && tickCount % 5 == 0 && !isPassenger()) {
			double dx = getX() - (crib.getX() + 0.5);
			double dz = getZ() - (crib.getZ() + 0.5);
			if (dx * dx + dz * dz > 0.3 || Math.abs(getY() - (crib.getY() + 0.375)) > 0.6) {
				teleportTo(crib.getX() + 0.5, crib.getY() + 0.375, crib.getZ() + 0.5);
			}
			getNavigation().stop();
		}
	}

	/** Crying when hungry: tears, a head-shake, a whimper and a message to the parent. */
	private void cryTick() {
		if (getHunger() >= 30 || isSleeping()) return;
		setYHeadRot(getYHeadRot() + ((tickCount / 4) % 2 == 0 ? 6.0f : -6.0f));
		if (level() instanceof ServerLevel sl && tickCount % 8 == 0) {
			sl.sendParticles(ParticleTypes.FALLING_WATER, getX() - 0.1, getEyeY() - 0.05, getZ(), 2, 0.12, 0.02, 0.12, 0.0);
		}
		if (tickCount % 80 == 0) {
			level().playSound(null, blockPosition(), SoundEvents.PANDA_WORRIED_AMBIENT, SoundSource.NEUTRAL, 0.9f, 1.7f);
			speak("Waaah!");
		}
		long now = level().getGameTime();
		if (now - lastCryMessage > 600) {
			lastCryMessage = now;
			Player parent = getSpousePlayer();
			if (parent != null && parent.distanceToSqr(this) < 64.0 * 64.0) {
				parent.displayClientMessage(Component.literal(displayName() + " is crying: " + he() + "'s hungry! Feed " + him()
						+ " a bucket of milk or some maple syrup.").withStyle(ChatFormatting.RED), false);
			}
		}
	}

	private InteractionResult feedKid(Player player, ItemStack held) {
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);
		if (getHunger() >= 95) {
			player.displayClientMessage(Component.literal(displayName() + " isn't hungry right now.").withStyle(ChatFormatting.GRAY), true);
			return InteractionResult.sidedSuccess(false);
		}
		boolean milk = held.is(Items.MILK_BUCKET);
		addHunger(milk ? 45 : 25);
		if (!player.getAbilities().instabuild) {
			if (milk) player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
			else held.shrink(1);
		}
		level().playSound(null, blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.8f, 1.4f);
		hearts(5);
		speak(milk ? "Mmm, milk!" : "Mmm, sweet!");
		addFeeling(player.getUUID(), 1);
		player.displayClientMessage(Component.literal(displayName() + " drinks up happily. Hunger " + getHunger() + "%. \u2665")
				.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return InteractionResult.sidedSuccess(false);
	}

	/** A baby of mine that needs picking up, or null. */
	public HearthmanEntity findBabyToCarry(double range) {
		if (isKid() || isSleeping() || getTarget() != null || tickCount < nextCarry || !level().isDay()) return null;
		for (HearthmanEntity k : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(range, 3.0, range),
				k -> k.isInfant() && k.isAlive() && !k.isPassenger() && !k.isSleeping() && k.crib == null && isParentOf(k))) {
			return k;
		}
		return null;
	}

	public void startCarry(HearthmanEntity kid) {
		if (kid.startRiding(this, true)) {
			carryUntil = tickCount + 600 + random.nextInt(600);
			kid.hearts(4);
			hearts(3);
			speak("Come here, little one.");
			playSound(SoundEvents.WOOL_PLACE, 0.8f, 1.4f);
		}
	}

	private void parentTick() {
		if (tickCount % 20 != 0) return;
		HearthmanEntity carried = null;
		for (net.minecraft.world.entity.Entity e : getPassengers()) {
			if (e instanceof HearthmanEntity k) carried = k;
		}
		if (carried != null) {
			if (tickCount >= carryUntil || isSleeping() || getTarget() != null || !carried.isInfant()) {
				carried.stopRiding();
				carried.hearts(3);
				nextCarry = tickCount + 2400;
			}
			return;
		}
		if (isSleeping()) return;
		HearthmanEntity baby = findBabyToCarry(2.5);
		if (baby != null) {
			startCarry(baby);
			return;
		}
		if (tickCount < nextRecognize || random.nextInt(4) != 0) return;
		for (HearthmanEntity k : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(7.0, 2.0, 7.0),
				k -> k.isAlive() && isParentOf(k))) {
			nextRecognize = tickCount + 3000;
			lookAt(k, 30.0f, 30.0f);
			speak(k.isInfant() ? "There's my little one!" : random.nextBoolean() ? "My darling " + (k.isFemale() ? "girl!" : "boy!") : "Come give me a hug!");
			k.hearts(2);
			hearts(2);
			break;
		}
	}

	private long today() {
		return level().getGameTime() / DAY;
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

	/** Which named dish this stack is, or null. */
	private static Dishes.Dish dishOf(ItemStack s) {
		if (s.isEmpty() || !s.has(DataComponents.CUSTOM_NAME)) return null;
		String name = s.getHoverName().getString();
		for (Dishes.Dish d : Dishes.ALL) {
			if (d.name().equals(name)) return d;
		}
		return null;
	}

	/** Every villager has one favourite dish and one they can't stand, fixed by who they are. */
	public Dishes.Dish favouriteDish() {
		int n = Dishes.ALL.length;
		return Dishes.ALL[Math.floorMod(getUUID().hashCode(), n)];
	}

	public Dishes.Dish dislikedDish() {
		int n = Dishes.ALL.length;
		int fav = Math.floorMod(getUUID().hashCode(), n);
		return Dishes.ALL[(fav + 1 + Math.floorMod(getUUID().hashCode() >>> 8, n - 1)) % n];
	}

	private String moodText(Player player) {
		if (isSulking(player)) return "hurt and sulking";
		if (getHunger() < 25) return "starving";
		if (getHygiene() < 20) return "grubby";
		if (getHunger() < 45) return "peckish";
		if (getFeeling(player.getUUID()) >= 5) return "happy to see you";
		if (getFeeling(player.getUUID()) <= -3) return "cold towards you";
		return "content";
	}

	private boolean isFavorite(ItemStack s) {
		Dishes.Dish dish = dishOf(s);
		if (dish != null && dish == favouriteDish()) return true;
		return switch (getJob()) {
			case WOODCUTTER -> s.is(Items.APPLE) || s.is(ModItems.MAPLE_SYRUP) || s.is(Items.BREAD);
			case FARMER -> s.is(ItemTags.SMALL_FLOWERS) || s.is(Items.SWEET_BERRIES) || s.is(Items.PUMPKIN_PIE);
			case HUNTER -> s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_MUTTON);
			case COOK -> s.is(Items.CAKE) || s.is(Items.COOKIE) || s.is(ModItems.HEARTH_STEW);
			case KID -> s.is(Items.COOKIE) || s.is(ModItems.MAPLE_SYRUP) || s.is(Items.SWEET_BERRIES);
			case KNIGHT -> s.is(Items.GOLDEN_APPLE) || s.is(Items.COOKED_BEEF) || s.is(Items.BREAD);
			case ELDER -> s.is(Items.PUMPKIN_PIE) || s.is(Items.CAKE) || s.is(Items.BREAD) || s.is(ModItems.MAPLE_SYRUP);
			case STALKER -> s.is(ItemTags.FLOWERS) || s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES) || s.is(Items.CAKE)
					|| s.is(Items.COOKIE) || s.is(Items.HONEY_BOTTLE) || s.is(Items.PUMPKIN_PIE) || s.is(ModItems.MAPLE_SYRUP);
			case BLACKSMITH -> s.is(Items.IRON_INGOT) || s.is(Items.COAL) || s.is(Items.COOKED_BEEF) || s.is(Items.GOLD_INGOT);
			case MINER -> s.is(Items.COOKED_BEEF) || s.is(Items.BREAD) || s.is(Items.COAL) || s.is(Items.GOLDEN_CARROT);
			case NOBLE -> s.is(Items.GOLDEN_APPLE) || s.is(Items.GOLD_INGOT) || s.is(Items.CAKE) || s.is(Items.HONEY_BOTTLE) || s.is(Items.PUMPKIN_PIE);
			case FISHERMAN -> s.is(Items.COOKED_SALMON) || s.is(Items.COOKED_COD) || s.is(Items.NAUTILUS_SHELL) || s.is(Items.BREAD);
			case LODGEKEEPER -> s.is(ModItems.MAPLE_SYRUP) || s.is(Items.HONEY_BOTTLE) || s.is(Items.PUMPKIN_PIE) || s.is(Items.COOKIE);
			case TRAVELER -> s.is(Items.BREAD) || s.is(Items.COOKED_BEEF) || s.is(Items.MAP) || s.is(Items.COMPASS);
			case HEALER -> s.is(ItemTags.FLOWERS) || s.is(Items.SWEET_BERRIES) || s.is(ModItems.MAPLE_SYRUP) || s.is(Items.HONEY_BOTTLE);
			case PRIEST -> s.is(Items.GOLD_INGOT) || s.is(Items.BREAD) || s.is(Items.CANDLE) || s.is(Items.PUMPKIN_PIE);
			case SORTER -> s.is(Items.COPPER_INGOT) || s.is(Items.RAW_COPPER) || s.is(Items.HONEY_BOTTLE) || s.is(Items.COOKIE);
			case TEACHER -> s.is(Items.BOOK) || s.is(Items.APPLE) || s.is(ItemTags.FLOWERS) || s.is(Items.COOKIE);
			case UNEMPLOYED -> s.is(ItemTags.FLOWERS) || s.is(Items.COOKIE) || s.is(Items.BREAD) || s.is(Items.PUMPKIN_PIE);
		};
	}

	private String likes() {
		return switch (getJob()) {
			case WOODCUTTER -> "apples, bread and maple syrup";
			case FARMER -> "flowers, sweet berries and pumpkin pie";
			case HUNTER -> "cooked porkchops and steak";
			case COOK -> "cake, cookies and hearth stew";
			case KID -> "cookies, syrup and berries";
			case KNIGHT -> "golden apples, steak and bread";
			case ELDER -> "pumpkin pie, cake, bread and syrup";
			case STALKER -> "flowers, sweet berries, cake, cookies, honey and syrup";
			case BLACKSMITH -> "iron ingots, coal, gold and steak";
			case MINER -> "steak, bread, coal and golden carrots";
			case NOBLE -> "golden apples, gold, cake and honey";
			case FISHERMAN -> "cooked salmon, cooked cod, shells and bread";
			case LODGEKEEPER -> "maple syrup, honey, pumpkin pie and cookies";
			case TRAVELER -> "bread, steak, maps and compasses";
			case HEALER -> "flowers, sweet berries, syrup and honey";
			case PRIEST -> "gold, bread, candles and pumpkin pie";
			case SORTER -> "copper, honey and cookies";
			case TEACHER -> "books, apples, flowers and cookies";
			case UNEMPLOYED -> "flowers, cookies, bread and pie";
		};
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		if (captive) return freeCaptive(player);
		if (isStalker()) return stalkerInteract(player, hand, held);
		if (isKid() && spouse != null && spouse.equals(player.getUUID()) && (held.is(Items.MILK_BUCKET) || held.is(ModItems.MAPLE_SYRUP))) {
			return feedKid(player, held);
		}
		if (getJob() == Job.BLACKSMITH && held.isDamageableItem() && held.isDamaged()) return smithRepair(player, held);
		boolean ring = held.is(ModItems.WEDDING_RING);
		if (ring && getJob() == Job.TRAVELER) {
			if (!level().isClientSide) speak("Just passing through, friend.");
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		boolean gift = isGift(held);
		boolean book = held.is(Items.BOOK);
		if (!ring && !gift && !book && !held.isEmpty()) return super.mobInteract(player, hand);
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);

		setup();
		if (coldShoulder(player) && !isKid() && !(gift && isFavorite(held))) {
			snub(player);
			return InteractionResult.sidedSuccess(false);
		}
		if (coldShoulder(player) && gift) {
			// a favourite treat thaws things a little
			scandalUntil = Math.max(today(), scandalUntil - 1);
			speak("...Thank you. I suppose.");
		}
		if (ring) {
			propose(player, held);
		} else if (gift) {
			receiveGift(player, held);
		} else {
			emptyHandInteract(player);
		}
		return InteractionResult.sidedSuccess(false);
	}

	// ------------------------------------------------------------------ blacksmith and captives

	/** One iron ingot mends a quarter of a tool's durability. */
	private InteractionResult smithRepair(Player player, ItemStack held) {
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);
		setup();
		boolean free = player.getAbilities().instabuild;
		ItemStack ingot = ItemStack.EMPTY;
		if (!free) {
			for (ItemStack st : player.getInventory().items) {
				if (st.is(Items.IRON_INGOT)) {
					ingot = st;
					break;
				}
			}
			if (ingot.isEmpty()) {
				for (int i = 0; i < inventory.getContainerSize(); i++) {
					if (inventory.getItem(i).is(Items.IRON_INGOT)) {
						ingot = inventory.getItem(i);
						break;
					}
				}
			}
			if (ingot.isEmpty()) {
				say(player, Component.literal(displayName() + " the Blacksmith: \"Bring me an iron ingot and I'll mend that.\"")
						.withStyle(ChatFormatting.GRAY));
				return InteractionResult.sidedSuccess(false);
			}
			ingot.shrink(1);
		}
		held.setDamageValue(Math.max(0, held.getDamageValue() - Math.max(1, held.getMaxDamage() / 4)));
		level().playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.7f, 1.2f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 12, 0.4, 0.3, 0.4, 0.2);
		}
		addFeeling(player.getUUID(), 1);
		say(player, Component.literal(displayName() + " hammers your " + held.getHoverName().getString() + " back into shape.")
				.withStyle(ChatFormatting.GOLD));
		return InteractionResult.sidedSuccess(false);
	}

	/** The player who freed her, while she is still being led back towards home. */
	public Player getRescuer() {
		if (rescuer == null || level().getGameTime() > rescueUntil) return null;
		Player p = level().getPlayerByUUID(rescuer);
		if (p == null) return null;
		if (home != null && distanceToSqr(home.getX(), home.getY(), home.getZ()) < 24.0 * 24.0) {
			rescuer = null;
			return null;
		}
		return p;
	}

	/** After eight days without rescue she is lost to the marauders, and little Marauders take her place. */
	private void captiveTick() {
		if (!(level() instanceof ServerLevel sl)) return;
		if (sl.getGameTime() - capturedAt < 8L * 24000L) return;
		String name = getName().getString();
		int kids = 1 + random.nextInt(2);
		for (int i = 0; i < kids; i++) {
			com.hearthfolk.entity.MarauderEntity kid = ModEntities.MARAUDER.create(sl);
			if (kid == null) continue;
			kid.moveTo(getX() + (random.nextDouble() - 0.5), getY(), getZ() + (random.nextDouble() - 0.5), random.nextFloat() * 360f, 0f);
			kid.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.EVENT, null);
			kid.makeKid(blockPosition());
			sl.addFreshEntity(kid);
		}
		sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.0, getZ(), 20, 0.4, 0.6, 0.4, 0.02);
		sl.getServer().getPlayerList().broadcastSystemMessage(
				Component.literal("No one came for " + name + ". She is lost to the Marauders now, and little Marauders were born at the outpost.")
						.withStyle(ChatFormatting.DARK_RED), false);
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		if (captive && !level().isClientSide && tickCount % 100 == 0) captiveTick();
		if (!level().isClientSide) {
			needsTick();
			cribTick();
			queueTick();
			carryTick();
			emoteTick();
			if (tickCount > sayUntil && !getSay().isEmpty()) entityData.set(DATA_SAY, "");
			if (restoreGearAt >= 0 && tickCount >= restoreGearAt) {
				restoreGearAt = -1;
				if (!hasPendingGift()) applyJobGear();
			}
		}
	}

	public int getEmote() {
		return entityData.get(DATA_EMOTE);
	}

	public void emote(int kind, int ticks) {
		entityData.set(DATA_EMOTE, kind);
		emoteTicks = ticks;
	}

	private String greeting() {
		if (isNoble()) return "Good day.";
		Trait t = getTrait();
		if (t == null) return "Hello there!";
		return switch (t) {
			case CHEERFUL -> "Hello, hello!";
			case SHY -> "...hi.";
			case ADVENTUROUS -> "Fancy an adventure?";
			case HOMEBODY -> "Cosy day, isn't it?";
			case GRUMPY -> "Hmph. Morning.";
			case ROMANTIC -> "Lovely to see you!";
		};
	}

	private void emoteTick() {
		if (captive) {
			if (getEmote() != EMOTE_CAPTIVE) entityData.set(DATA_EMOTE, EMOTE_CAPTIVE);
			return;
		}
		if (emoteTicks > 0) {
			emoteTicks--;
			int e = getEmote();
			if (e == EMOTE_HUG || e == EMOTE_KISS || e == EMOTE_EAT) getNavigation().stop();
			if (emoteTicks == 0) entityData.set(DATA_EMOTE, EMOTE_NONE);
			return;
		}
		if (getEmote() != EMOTE_NONE) entityData.set(DATA_EMOTE, EMOTE_NONE);
		if (tickCount % 20 != 0 || isSleeping() || isStalker()) return;
		if (getSay().isEmpty() && !isKid() && random.nextInt(60) == 0) {
			if (getHunger() < 25) speak("I'm starving...");
			else if (getHygiene() < 25) speak("I could do with a wash.");
			else if (isGlum()) speak("*sigh*");
			else if (moodScore() >= 2) {
				speak("\u266a La la la \u266a");
				sparks(ParticleTypes.NOTE, 2);
			}
		}
		// frightened by marauders close by (knights and fighters stand their ground)
		if (getJob() != Job.KNIGHT && getTarget() == null
				&& !level().getEntitiesOfClass(MarauderEntity.class, getBoundingBox().inflate(12.0, 4.0, 12.0),
						m -> !m.isKidMarauder()).isEmpty()) {
			emote(EMOTE_SCARED, 40);
			return;
		}
		// a friendly wave for a player who walks by
		long now = level().getGameTime();
		if (now >= nextWave && getTarget() == null && !following) {
			Player near = level().getNearestPlayer(this, 6.0);
			if (near != null && !near.isSpectator() && getFeeling(near.getUUID()) >= 0 && hasLineOfSight(near)) {
				emote(EMOTE_WAVE, 50);
				getLookControl().setLookAt(near, 30.0f, 30.0f);
				speak(greeting());
				nextWave = now + 600 + random.nextInt(600);
			}
		}
	}

	private int sneakHold;
	private long pickedUpAt;

	/** Babies can be carried: they ride on the player until set down (hold sneak for a moment). */
	private void pickUp(Player player) {
		if (player.isVehicle() || (isPassenger() && !(getVehicle() instanceof HearthmanEntity))) {
			player.displayClientMessage(Component.literal("Your arms are full!").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		if (getVehicle() instanceof HearthmanEntity) stopRiding();
		if (startRiding(player, true)) {
			crib = null;
			clearRestriction();
			pickedUpAt = level().getGameTime();
			sneakHold = 0;
			getNavigation().stop();
			hearts(5);
			level().playSound(null, blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.8f, 1.4f);
			player.displayClientMessage(Component.literal("You pick up " + displayName() + ". Hold sneak for a moment to put "
					+ him() + " down.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
	}

	private void carryTick() {
		if (!isPassenger()) return;
		net.minecraft.world.entity.Entity ride = getVehicle();
		if (ride instanceof HearthmanEntity parent) {
			if (!parent.isAlive() || !isInfant()) stopRiding();
			return;
		}
		if (!(ride instanceof Player carrier) || !carrier.isAlive() || !isInfant()) {
			stopRiding();
			return;
		}
		if (carrier.isShiftKeyDown() && level().getGameTime() - pickedUpAt > 40) sneakHold++;
		else sneakHold = 0;
		if (sneakHold >= 15) {
			sneakHold = 0;
			stopRiding();
			net.minecraft.world.phys.Vec3 look = carrier.getLookAngle().multiply(1.0, 0.0, 1.0);
			if (look.lengthSqr() > 1.0E-4) look = look.normalize().scale(0.9);
			moveTo(carrier.getX() + look.x, carrier.getY(), carrier.getZ() + look.z, getYRot(), 0.0f);
			hearts(3);
		}
	}

	/** A hug (or, for your spouse, a kiss). Once a day it also warms their feelings for you. */
	private void cuddle(Player player, boolean kiss) {
		emote(kiss ? EMOTE_KISS : EMOTE_HUG, 50);
		getNavigation().stop();
		getLookControl().setLookAt(player, 30.0f, 30.0f);
		hearts(kiss ? 7 : 4);
		level().playSound(null, blockPosition(), kiss ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.WOOL_PLACE,
				SoundSource.NEUTRAL, 0.8f, kiss ? 1.6f : 1.0f);
		say(player, Component.literal(hugReaction(kiss)).withStyle(ChatFormatting.LIGHT_PURPLE));
		touch(player);
		if (lastHugDay != today()) {
			lastHugDay = today();
			addFeeling(player.getUUID(), 1);
			if (!isInfant()) addMemory((kiss ? "Shared a kiss with " : "Shared a hug with ") + player.getName().getString());
		}
	}

	public BlockPos[] getMine() {
		return mine;
	}

	public void setMine(BlockPos... points) {
		mine = points;
	}

	public boolean isCaptive() {
		return captive;
	}

	/** Women are taken alive by marauders; elders and men are not. */
	public boolean canBeKidnapped() {
		return isFemale() && !isKid() && getJob() != Job.ELDER && getJob() != Job.STALKER && getJob() != Job.NOBLE && !captive;
	}

	public void capture(BlockPos cell) {
		captive = true;
		capturedAt = level().getGameTime();
		following = false;
		getNavigation().stop();
		setTarget(null);
		teleportTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5);
		setNoAi(true);
		setPersistenceRequired();
	}

	private InteractionResult freeCaptive(Player player) {
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);
		captive = false;
		setNoAi(false);
		rescuer = player.getUUID();
		rescueUntil = level().getGameTime() + 24000L;
		addFeeling(player.getUUID(), 5);
		hearts(10);
		level().playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0f, 1.2f);
		say(player, Component.literal("You freed " + displayName() + "! \"Thank you... I thought no one would come.\"")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.2, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
		}
		return InteractionResult.sidedSuccess(false);
	}

	private void receiveGift(Player player, ItemStack held) {
		if (isSulking(player)) {
			forgiveByGift(player, held);
			return;
		}
		touch(player);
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
		int gain = fav ? 2 : 1;
		Trait trait = getTrait();
		if (trait == Trait.ROMANTIC && held.is(net.minecraft.tags.ItemTags.FLOWERS)) gain++;
		if (trait == Trait.GRUMPY) gain = 1;
		affection = Math.min(AFFECTION_NEEDED, affection + gain);
		if (fav) addMemory("Was given a favourite gift: " + held.getHoverName().getString());
		giftCooldown = 400;
		if (!player.getAbilities().instabuild) held.shrink(1);
		hearts(fav ? 8 : 4);
		jealousy(player, 2);
		playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, fav ? 1.5f : 1.2f);
		String msg = fav ? "\"My favourite!\" " : "\"Thank you!\" ";
		say(player, Component.literal(msg + displayName() + "  " + heartBar()).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (affection >= AFFECTION_NEEDED && !isKid()) {
			player.sendSystemMessage(Component.literal(displayName() + " adores you now... maybe it's time for a Wedding Ring?")
					.withStyle(ChatFormatting.GOLD));
		}
	}

	private void propose(Player player, ItemStack ring) {
		if (isElder()) {
			say(player, Component.literal(displayName() + " chuckles. \"I'm much too old for that, dear.\"").withStyle(ChatFormatting.GOLD));
			return;
		}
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
		if (mate != null) {
			say(player, Component.literal(displayName() + " is already married to " + mateName + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
			return;
		}
		if (affection < AFFECTION_NEEDED) {
			say(player, Component.literal("\"I hardly know you...\"  " + heartBar() + "  (give " + him() + " food or flowers first)")
					.withStyle(ChatFormatting.RED));
			playSound(SoundEvents.PLAYER_BREATH, 0.8f, 0.9f);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.0, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			}
			return;
		}
		spouse = player.getUUID();
		following = false;
		marriedDay = today();
		marriedTick = level().getGameTime();
		lastInteract = marriedTick;
		addMemory("Married " + player.getName().getString() + " \u2665");
		betrayal(player);
		shareNews(player.getName().getString() + " married " + displayName(), 40.0);
		lastGiftDay = today();
		if (!player.getAbilities().instabuild) ring.shrink(1);
		setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.WEDDING_RING));
		setDropChance(EquipmentSlot.OFFHAND, 0.0f);
		hearts(25);
		jealousy(player, 5);
		celebrate(player);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 1.5, getZ(), 30, 0.6, 0.6, 0.6, 0.1);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.0, getZ(), 20, 0.6, 0.6, 0.6, 0.1);
			level().playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0f, 1.0f);
			sl.getServer().getPlayerList().broadcastSystemMessage(
					Component.literal("♥ " + player.getName().getString() + " and " + displayName()
							+ " the " + getJob().title + " are now married! ♥").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
		player.sendSystemMessage(Component.literal("Tip: right-click " + displayName()
				+ " with an empty hand to make " + him() + " follow you or stay and work; sneak + right-click to take what " + he() + "'s carried.")
				.withStyle(ChatFormatting.GRAY));
	}

	/** The info card: who this is, how they're doing and how they get on with their neighbours. */
	private void showCard(Player player) {
		String kind = isKid() ? (isFemale() ? "girl" : "boy") : isElder() ? (isFemale() ? "grandmother" : "grandfather") : (isFemale() ? "woman" : "man");
		int hpNow = Math.round(getHealth());
		int hpMax = Math.round(getMaxHealth());
		int hearts = Math.max(0, Math.min(10, Math.round(10f * getHealth() / getMaxHealth())));
		player.sendSystemMessage(Component.literal("\u2501\u2501 " + displayName() + " \u2014 " + getJob().title + " (" + kind + ") \u2501\u2501")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		player.sendSystemMessage(Component.literal("Health: " + "\u2665".repeat(hearts) + "\u2661".repeat(10 - hearts) + "  " + hpNow + "/" + hpMax
				+ (isHurt() ? "  (hungry? food helps)" : "")).withStyle(ChatFormatting.RED));
		String status;
		if (isKid()) status = (isInfant() ? "Baby" : "Toddler") + (spouse != null ? " of yours" : "");
		else if (isElder()) status = "Retired and wise";
		else if (isMarried()) status = spouse.equals(player.getUUID()) ? "Married to you \u2665" : "Married";
		else if (mate != null) status = "Married to " + mateName + " \u2665";
		else status = "Single  " + heartBar() + " toward you";
		player.sendSystemMessage(Component.literal("Status: " + status).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (getTrait() != null) {
			player.sendSystemMessage(Component.literal("Personality: " + getTrait().title + " \u2014 " + getTrait().blurb)
					.withStyle(ChatFormatting.YELLOW));
		}
		player.sendSystemMessage(Component.literal("Mood: " + moodText(player)).withStyle(ChatFormatting.YELLOW));
		lifeCard(player);
		if (!isStalker() && !isInfant()) {
			player.sendSystemMessage(Component.literal("Favourite dish: " + favouriteDish().name()
					+ "   Can't stand: " + dislikedDish().name()).withStyle(ChatFormatting.GREEN));
		}
		player.sendSystemMessage(Component.literal("Hunger: " + getHunger() + "%   Cleanliness: " + getHygiene() + "%")
				.withStyle(ChatFormatting.GOLD));
		if (!isStalker() && !isKid()) {
			player.sendSystemMessage(Component.literal("Fun: " + getFun() + "%" + (crush != null && getLove() > 0 ? "   Love: " + getLove() + "%" : ""))
					.withStyle(ChatFormatting.LIGHT_PURPLE));
			player.sendSystemMessage(Component.literal("Hobby: " + getHobby().title + (hobbyDoneToday() ? "  (enjoyed today)" : "")).withStyle(ChatFormatting.AQUA));
		}
		player.sendSystemMessage(Component.literal("Likes: " + likes()).withStyle(ChatFormatting.GREEN));
		String bad = dislikes();
		if (!bad.isEmpty()) player.sendSystemMessage(Component.literal("Dislikes: " + bad).withStyle(ChatFormatting.DARK_RED));
		java.util.Map<UUID, String> names = new java.util.HashMap<>();
		for (HearthmanEntity e : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(64.0))) {
			names.put(e.getUUID(), e.getName().getString());
		}
		StringBuilder friends = new StringBuilder();
		StringBuilder rivals = new StringBuilder();
		for (java.util.Map.Entry<UUID, Integer> e : feelings.entrySet()) {
			String n = names.get(e.getKey());
			if (n == null) continue;
			if (e.getValue() >= 2) friends.append(friends.length() > 0 ? ", " : "").append(n).append(' ').append("\u2665".repeat(Math.min(5, e.getValue())));
			else if (e.getValue() <= -2) rivals.append(rivals.length() > 0 ? ", " : "").append(n).append(' ').append("\u2717".repeat(Math.min(5, -e.getValue())));
		}
		player.sendSystemMessage(Component.literal("Friends: " + (friends.length() > 0 ? friends : "none yet")).withStyle(ChatFormatting.AQUA));
		if (rivals.length() > 0) player.sendSystemMessage(Component.literal("Not getting along with: " + rivals).withStyle(ChatFormatting.RED));
		if (isSulking(player)) {
			player.sendSystemMessage(Component.literal("Mood: hurt and sulking. A thoughtful gift might help.").withStyle(ChatFormatting.DARK_RED));
		}
		if (!memories.isEmpty()) {
			player.sendSystemMessage(Component.literal("Memories:").withStyle(ChatFormatting.AQUA));
			for (int i = Math.max(0, memories.size() - 5); i < memories.size(); i++) {
				player.sendSystemMessage(Component.literal("  \u2022 " + memories.get(i)).withStyle(ChatFormatting.GRAY));
			}
		}
	}

	private String dislikes() {
		return switch (getJob()) {
			case WOODCUTTER, HUNTER, KNIGHT -> "flowers, rotten food";
			case FARMER -> "meat, rotten food";
			case STALKER -> "rotten food, and being hit";
			case COOK -> "raw food, rotten food";
			default -> "rotten food";
		};
	}

	private void emptyHandInteract(Player player) {
		if (player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BOOK)) {
			showCard(player);
			return;
		}
		if (spouse != null && spouse.equals(player.getUUID()) && !isKid()) {
			if (isSulking(player)) {
				sparks(ParticleTypes.ANGRY_VILLAGER, 3);
				say(player, Component.literal(displayName() + " turns away from you. (still hurt: try a gift)").withStyle(ChatFormatting.DARK_RED));
				return;
			}
			if (player.isShiftKeyDown()) {
				int moved = giveInventoryTo(player);
				say(player, Component.literal(moved > 0
						? displayName() + " hands over everything " + he() + "'s gathered."
						: displayName() + " has nothing to give right now.").withStyle(ChatFormatting.LIGHT_PURPLE));
			} else if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				openMenu(sp);
			}
			return;
		}
		if (isKid()) {
			// little ones: click for a hug; sneak-click picks a baby up (toddlers show the info card)
			if (player.isShiftKeyDown()) {
				if (isInfant()) pickUp(player);
				else showCard(player);
			} else if (isInfant() || !(player instanceof net.minecraft.server.level.ServerPlayer)) {
				cuddle(player, false);
			} else {
				openMenu((net.minecraft.server.level.ServerPlayer) player);
			}
			return;
		}
		if (player.isShiftKeyDown()) {
			cuddle(player, false); // sneak + click: a friendly hug
			return;
		}
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) openMenu(sp);
		else showCard(player);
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
		socialTick();
		// feelings slowly fade back towards neutral (every ~2 minutes)
		if (tickCount % 2400 == 0 && !feelings.isEmpty()) {
			feelings.replaceAll((k, v) -> v > 0 ? v - 1 : v < 0 ? v + 1 : 0);
			feelings.values().removeIf(v -> v == 0);
		}
		setup();
		if (getJob() == Job.TRAVELER) {
			travelerTick();
			return;
		}
		if (!isKid()) parentTick();
		if (isStalker()) {
			stalkerTick();
			if (!isMarried()) return;
		}
		if (isKid()) {
			kidTick();
			return;
		}
		if (getJob() == Job.HUNTER) tendHerd();
		if (mate != null && isFemale()) villageCoupleTick();
		if (!isMarried()) return;
		Player p = getSpousePlayer();
		if (p == null) return;
		checkInTick(p);
		long day = today();
		long timeOfDay = level().getDayTime() % DAY;

		// Being near your spouse is lucky.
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
		long now = level().getGameTime();
		if (marriedTick < 0) marriedTick = now;
		boolean due = lastChildTick < 0 ? now - marriedTick >= FIRST_CHILD_TICKS : now - lastChildTick >= NEXT_CHILD_TICKS;
		if (due && level().isDay() && hasBedNearby() && countKids() < 3) {
			lastChildTick = now;
			haveChild(p);
		}
	}

	/** Hunters look after the herd: every couple of days a new piglet is born if a few adults are nearby. */
	private void tendHerd() {
		long day = today();
		if (day == lastHerdDay || level().getDayTime() % DAY < 3000 || !(level() instanceof ServerLevel sl)) return;
		List<Pig> pigs = level().getEntitiesOfClass(Pig.class, getBoundingBox().inflate(24.0));
		long adults = pigs.stream().filter(p -> !p.isBaby()).count();
		lastHerdDay = day;
		if (adults < 2 || pigs.size() >= 8) return;
		Pig baby = EntityType.PIG.create(sl);
		if (baby == null) return;
		baby.setBaby(true);
		baby.moveTo(getX(), getY(), getZ(), random.nextFloat() * 360f, 0f);
		sl.addFreshEntity(baby);
		hearts(3);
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
		offerGift(p, gift);
		hearts(6);
		say(p, Component.literal(displayName() + " has a little gift for you. ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	private boolean hasBedNearby() {
		return bedNear(getHome()) || bedNear(blockPosition());
	}

	private boolean bedNear(BlockPos c) {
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
		kid.setInfant(true);
		kid.setFemale(random.nextBoolean());
		kid.spouse = spouse;
		kid.parentId = getUUID();
		kid.birthDay = today();
		kid.home = getHome();
		kid.setRegion(getRegion());
		kid.moveTo(getX(), getY(), getZ(), getYRot(), 0.0f);
		kid.setup();
		level().addFreshEntity(kid);
		startCarry(kid);
		speak("Welcome, little one!");
		hearts(15);
		shareNews("A baby was born to " + parent.getName().getString() + " and " + displayName(), 40.0);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.0, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
		}
		parent.sendSystemMessage(Component.literal("A baby has joined the family! Say hello to "
				+ kid.displayName() + ". ♥").withStyle(ChatFormatting.GOLD));
	}

	private void kidTick() {
		if (birthDay < 0) return;
		long age = today() - birthDay;
		if (isInfant() && age >= 2) {
			// baby -> toddler
			setInfant(false);
			hearts(10);
			Player parent = getSpousePlayer();
			if (parent != null) {
				parent.sendSystemMessage(Component.literal(displayName() + " is a toddler now, toddling about on little legs!")
						.withStyle(ChatFormatting.GOLD));
			}
		}
		if (age >= 5) growUp();
	}

	private void growUp() {
		Player parent = getSpousePlayer();
		Job grown = Job.byIndex(random.nextInt(4));
		if (getRegion() == 1 && grown == Job.WOODCUTTER) grown = Job.FISHERMAN;
		if (getRegion() == 2 && grown == Job.HUNTER && random.nextBoolean()) grown = Job.LODGEKEEPER;
		setJob(getSkin() >= 0 ? Job.NOBLE : grown);
		spouse = null;
		birthDay = -1;
		applyScale(false);
		applyJobGear();
		hearts(20);
		shareNews(displayName() + " has grown up", 30.0);
		if (parent != null) {
			parent.sendSystemMessage(Component.literal(displayName() + " has grown up and become a "
					+ getJob().title + "!").withStyle(ChatFormatting.GOLD));
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (isSleeping()) stopSleeping();
		boolean ok = super.hurt(source, amount);
		if (ok && isStalker() && source.getEntity() instanceof Player p && p.getUUID().equals(stalkerOwner)) {
			stalkerFeel(-4, p);
		}
		return ok;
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

	// ------------------------------------------------------------------ the stalker

	public UUID getStalkerOwner() {
		return stalkerOwner;
	}

	public void queueMorningGift() {
		morningGift = true;
	}

	public boolean takeMorningGift() {
		boolean was = morningGift;
		morningGift = false;
		return was;
	}

	public boolean isStalkerAngry() {
		return stalkerAngry;
	}

	public Player stalkerPlayer() {
		return stalkerOwner == null ? null : level().getPlayerByUUID(stalkerOwner);
	}

	private boolean isGrudgeTarget(LivingEntity target) {
		return isStalker() && stalkerAngry && target.getUUID().equals(stalkerOwner);
	}

	/** Changes how he feels about his player. Below -2 he turns hostile, back at 0 or more he calms down. */
	public void stalkerFeel(int delta, Player who) {
		int before = stalkerMood;
		stalkerMood = net.minecraft.util.Mth.clamp(stalkerMood + delta, -10, 10);
		if (stalkerMood == before) return;
		if (!stalkerAngry && stalkerMood <= -3) {
			stalkerAngry = true;
			stalkerGrudge = Math.min(4, stalkerGrudge + 1);
			stalkerAttackAt = tickCount + 200;
			furyStats(true);
			sparks(ParticleTypes.ANGRY_VILLAGER, 8);
			speak("You've pushed me too far...");
			playSound(SoundEvents.CAT_HISS, 0.8f, 0.6f);
			if (who instanceof net.minecraft.server.level.ServerPlayer sp) {
				sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, 70, 15));
				sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
						Component.literal("Calm him with a gift... or run!").withStyle(ChatFormatting.GRAY)));
				sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
						Component.literal(displayName() + " is furious!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
			} else if (who != null) {
				who.displayClientMessage(Component.literal(displayName() + "'s eyes darken... he is furious with you!")
						.withStyle(ChatFormatting.DARK_RED), true);
			}
		} else if (stalkerAngry && stalkerMood >= 0) {
			stalkerAngry = false;
			furyStats(false);
			setTarget(null);
			hearts(3);
			if (who != null) {
				who.displayClientMessage(Component.literal(displayName() + " calms down and goes back to watching you.")
						.withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		} else if (delta < 0 && stalkerMood < 0 && who != null) {
			who.displayClientMessage(Component.literal(displayName() + " is losing interest in you... bring him something nice.")
					.withStyle(ChatFormatting.GRAY), true);
		}
	}

	/** A furious stalker is faster and hits much harder (more so with every grudge). */
	private void furyStats(boolean on) {
		AttributeInstance spd = getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeInstance dmg = getAttribute(Attributes.ATTACK_DAMAGE);
		if (spd != null) spd.setBaseValue(on ? 0.36 : 0.31);
		if (dmg != null) dmg.setBaseValue(on ? 6.0 + 1.5 * stalkerGrudge : 4.0);
	}

	/** Marrying the one who has watched over you all along. */
	private void marryStalker(Player player, ItemStack ring) {
		spouse = player.getUUID();
		following = false;
		marriedDay = today();
		marriedTick = level().getGameTime();
		lastInteract = marriedTick;
		lastGiftDay = today();
		lastCareTick = marriedTick;
		addMemory("Married " + player.getName().getString() + " \u2665");
		betrayal(player);
		shareNews(player.getName().getString() + " married the one who watches", 40.0);
		if (!player.getAbilities().instabuild) ring.shrink(1);
		setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.WEDDING_RING));
		setDropChance(EquipmentSlot.OFFHAND, 0.0f);
		hearts(25);
		speak("...Forever.");
		celebrate(player);
		say(player, Component.literal(displayName() + " takes the ring with shaking hands. \"I'll never leave your side.\" \u2665")
				.withStyle(ChatFormatting.GOLD));
	}

	/** The one who is watching sees his spouse marry someone else. */
	private void stalkerBetrayed(Player player, HearthmanEntity rival) {
		addMemory("Saw " + player.getName().getString() + " marry " + rival.displayName());
		speak("How could you...");
		stalkerFeel(-10, player);
	}

	private String moodBar() {
		int hearts = net.minecraft.util.Mth.clamp((stalkerMood + 10) / 2, 0, 10);
		return "\u2665".repeat(hearts) + "\u2661".repeat(10 - hearts);
	}

	private InteractionResult stalkerInteract(Player player, InteractionHand hand, ItemStack held) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		boolean ring = held.is(ModItems.WEDDING_RING);
		boolean book = held.is(Items.BOOK);
		boolean gift = isGift(held) || isFavorite(held);
		if (!ring && !book && !gift && !held.isEmpty()) return super.mobInteract(player, hand);
		if (level().isClientSide) return InteractionResult.sidedSuccess(true);
		setup();
		if (stalkerOwner == null) bindTo(player);
		boolean mine = player.getUUID().equals(stalkerOwner);
		if (mine && isMarried()) touch(player);
		if (!mine) {
			say(player, Component.literal(displayName() + " only has eyes for someone else.").withStyle(ChatFormatting.GRAY));
			return InteractionResult.sidedSuccess(false);
		}
		if (ring) {
			if (isMarried()) {
				say(player, Component.literal(displayName() + " holds up his hand, ring and all. \"Already yours.\" \u2665").withStyle(ChatFormatting.LIGHT_PURPLE));
			} else if (stalkerAngry) {
				say(player, Component.literal(displayName() + " glares at the ring. Not while he's furious.").withStyle(ChatFormatting.DARK_RED));
			} else if (stalkerMood < 9) {
				say(player, Component.literal(displayName() + " stares at the ring. Then at you. \"...Not yet.\"  " + moodBar()
						+ "  (his feelings must be nearly full)").withStyle(ChatFormatting.GOLD));
			} else {
				marryStalker(player, held);
			}
		} else if (book) {
			player.sendSystemMessage(Component.literal("\u2501\u2501 " + displayName() + " \u2014 Stalker \u2501\u2501").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			player.sendSystemMessage(Component.literal("Health: " + Math.round(getHealth()) + "/" + Math.round(getMaxHealth())).withStyle(ChatFormatting.RED));
			player.sendSystemMessage(Component.literal("Feelings for you: " + moodBar() + (stalkerAngry ? "  (FURIOUS)" : "")).withStyle(ChatFormatting.LIGHT_PURPLE));
			if (isMarried()) player.sendSystemMessage(Component.literal("Status: Married to you \u2665").withStyle(ChatFormatting.LIGHT_PURPLE));
			player.sendSystemMessage(Component.literal("Grudge: " + (stalkerGrudge == 0 ? "none" : "\u2717".repeat(stalkerGrudge) + " (he loses patience faster)")).withStyle(ChatFormatting.GRAY));
			player.sendSystemMessage(Component.literal("Likes: " + likes()).withStyle(ChatFormatting.GREEN));
			player.sendSystemMessage(Component.literal("Dislikes: " + dislikes()).withStyle(ChatFormatting.DARK_RED));
			player.sendSystemMessage(Component.literal("Tip: his feelings fade if you ignore him. Gifts keep him happy.").withStyle(ChatFormatting.GRAY));
		} else if (gift) {
			if (dislikesItem(held)) {
				stalkerFeel(-2, player);
				say(player, Component.literal(displayName() + " wrinkles his nose at that.").withStyle(ChatFormatting.RED));
			} else {
				boolean fav = isFavorite(held);
				if (!player.getAbilities().instabuild) held.shrink(1);
				lastCareTick = level().getGameTime();
				if (fav && stalkerMood >= 5 && stalkerGrudge > 0) stalkerGrudge--; // trust slowly rebuilds
				stalkerFeel(fav ? 3 : 1, player);
				hearts(fav ? 8 : 3);
				playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, fav ? 1.5f : 1.2f);
				say(player, Component.literal((fav ? "\"...You remembered.\" " : "\"Thank you.\" ") + displayName() + "  " + moodBar())
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		} else if (player.isShiftKeyDown()) {
			int moved = giveInventoryTo(player);
			say(player, Component.literal(moved > 0 ? displayName() + " hands over everything he's collected."
					: displayName() + " has nothing for you right now.").withStyle(ChatFormatting.LIGHT_PURPLE));
		} else {
			lastCareTick = level().getGameTime();
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				openMenu(sp);
			} else {
				say(player, Component.literal(displayName() + " just looks at you.  " + moodBar()).withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			if (stalkerMood > 3) hearts(2);
		}
		return InteractionResult.sidedSuccess(false);
	}

	private void bindTo(Player player) {
		stalkerOwner = player.getUUID();
		stalkerMood = 4;
		stalkerAngry = false;
		lastCareTick = level().getGameTime();
		player.displayClientMessage(Component.literal("...you get the feeling someone is watching you.")
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), true);
		player.sendSystemMessage(Component.literal(displayName() + " has taken an interest in you. He'll follow you everywhere now. Keep him happy with flowers!")
				.withStyle(ChatFormatting.DARK_PURPLE));
	}

	/** Once a second: notice his player, follow them anywhere, lose interest if ignored, cook, calm down. */
	private void stalkerTick() {
		if (!(level() instanceof ServerLevel sl)) return;
		long now = level().getGameTime();
		if (stalkerOwner == null) {
			Player near = level().getNearestPlayer(this, 18.0);
			if (near != null && !near.isSpectator() && hasLineOfSight(near)) bindTo(near);
			return;
		}
		long patience = Math.max(1800L, 4800L - 800L * stalkerGrudge); // a grudge makes him touchier
		if (now - lastCareTick > patience) { // 4 minutes (less with a grudge) without a gift or a word
			lastCareTick = now;
			stalkerFeel(-1, stalkerPlayer());
		}
		if (!stalkerAngry && getTarget() instanceof Player) setTarget(null);
		if (stalkerAngry && tickCount % 60 == 0) sparks(ParticleTypes.ANGRY_VILLAGER, 2);

		net.minecraft.server.level.ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(stalkerOwner);
		if (owner != null && !owner.isSpectator()) {
			if (owner.level() != level()) {
				stalkerJoin(owner);
				return;
			}
			if (distanceToSqr(owner) > 900.0 && !isSleeping() && !isGivenSpace()) stalkerJoin(owner);
		}
		if (tickCount % 200 == 0 && !hasRoom() && now - lastStashTick > 6000L) stashTreasures(sl, owner);
		// he carries a tiny pocket fire: raw food in his pockets gets cooked now and then
		if (tickCount % 100 == 0) {
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack s = inventory.getItem(i);
				ItemStack cooked = cookResult(s);
				if (s.isEmpty() || cooked.isEmpty()) continue;
				inventory.removeItem(i, 1);
				ItemStack rest = inventory.addItem(cooked);
				if (!rest.isEmpty()) spawnAtLocation(rest);
				sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.0, getZ(), 6, 0.2, 0.2, 0.2, 0.01);
				playSound(SoundEvents.CAMPFIRE_CRACKLE, 0.6f, 1.0f);
				break;
			}
		}
	}

	/** When his pockets are full he leaves a chest of treasures (loot, not food or flowers) for his player. */
	private void stashTreasures(ServerLevel sl, Player owner) {
		java.util.List<Integer> loot = new java.util.ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty() && !s.has(DataComponents.FOOD) && !s.is(ItemTags.FLOWERS)) loot.add(i);
		}
		if (loot.size() < 3) return;
		BlockPos base = blockPosition();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos p = base.offset(dx, 0, dz);
				BlockPos below = p.below();
				if (!sl.isEmptyBlock(p) || !sl.isEmptyBlock(p.above())) continue;
				if (!sl.getBlockState(below).isFaceSturdy(sl, below, net.minecraft.core.Direction.UP)) continue;
				sl.setBlock(p, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
				if (!(sl.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) return;
				int slot = 0;
				for (int idx : loot) {
					if (slot >= chest.getContainerSize()) break;
					chest.setItem(slot++, inventory.getItem(idx).copy());
					inventory.setItem(idx, ItemStack.EMPTY);
				}
				lastStashTick = sl.getGameTime();
				if (owner != null) {
					owner.displayClientMessage(Component.literal(displayName() + " left a chest of treasures for you at "
							+ p.getX() + ", " + p.getY() + ", " + p.getZ() + " \u2665").withStyle(ChatFormatting.LIGHT_PURPLE), true);
				}
				return;
			}
		}
	}

	/** Brings him to his player's side - even in another dimension, like a loyal dog. */
	public void stalkerJoin(net.minecraft.server.level.ServerPlayer p) {
		ServerLevel dest = p.serverLevel();
		double x = p.getX() + (random.nextDouble() - 0.5) * 3.0;
		double z = p.getZ() + (random.nextDouble() - 0.5) * 3.0;
		if (level() == dest) {
			getNavigation().stop();
			teleportTo(x, p.getY(), z);
			return;
		}
		CompoundTag tag = new CompoundTag();
		saveWithoutId(tag);
		HearthmanEntity copy = ModEntities.HEARTHMAN.create(dest);
		if (copy == null) return;
		copy.load(tag);
		copy.moveTo(x, p.getY(), z, p.getYRot(), 0.0f);
		discard();
		dest.addFreshEntity(copy);
	}

	/** Called when a player changes dimension or respawns: every stalker bound to them follows. */
	public static void followAcross(net.minecraft.server.level.ServerPlayer player, ServerLevel origin) {
		java.util.List<? extends HearthmanEntity> list = origin.getEntities(
				net.minecraft.world.level.entity.EntityTypeTest.forClass(HearthmanEntity.class),
				e -> e.isStalker() && e.isAlive() && player.getUUID().equals(e.stalkerOwner));
		for (HearthmanEntity e : list) e.stalkerJoin(player);
	}

	/** Seeing you be sweet to somebody else makes him jealous. */
	private void jealousy(Player player, int amount) {
		for (HearthmanEntity h : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(48.0),
				e -> e != this && e.isStalker() && player.getUUID().equals(e.stalkerOwner))) {
			h.stalkerFeel(-amount, player);
			h.sparks(ParticleTypes.ANGRY_VILLAGER, 3);
			player.displayClientMessage(Component.literal(h.displayName() + " saw that... he doesn't look happy.")
					.withStyle(ChatFormatting.DARK_RED), true);
		}
	}

	private long jealousWarnAt = -100000L;

	/**
	 * A compliment or flirt he can see makes the Stalker jealous: a glare and a mutter the first time,
	 * and his feelings drop if it happens again within five minutes.
	 */
	public void chatJealousy(Player player, int amount) {
		if (isStalker()) return;
		long now = level().getGameTime();
		for (HearthmanEntity h : level().getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(24.0),
				e -> e != this && e.isStalker() && player.getUUID().equals(e.stalkerOwner) && e.isAlive() && e.hasLineOfSight(this))) {
			if (now - h.jealousWarnAt > 6000L) {
				h.jealousWarnAt = now;
				h.speak("...Who's that?");
				h.sparks(ParticleTypes.SMOKE, 4);
				player.displayClientMessage(Component.literal(h.displayName() + " is watching you, eyes narrowed.")
						.withStyle(ChatFormatting.DARK_PURPLE), true);
			} else {
				h.jealousWarnAt = now;
				h.stalkerFeel(-amount, player);
				h.sparks(ParticleTypes.ANGRY_VILLAGER, 4);
				h.speak("Again?!");
				player.displayClientMessage(Component.literal(h.displayName() + " can't stand watching you be sweet to someone else.")
						.withStyle(ChatFormatting.DARK_RED), true);
			}
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return null; // quiet folk: no villager-style mumbling
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	// ------------------------------------------------------------------ save / load

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Job", getJob().ordinal());
		tag.putBoolean("Following", following);
		tag.putInt("Affection", affection);
		tag.putBoolean("Captive", captive);
		tag.putLong("LastMineDay", lastMineDay);
		if (mine != null) {
			int[] arr = new int[mine.length * 3];
			for (int i = 0; i < mine.length; i++) {
				arr[i * 3] = mine[i].getX();
				arr[i * 3 + 1] = mine[i].getY();
				arr[i * 3 + 2] = mine[i].getZ();
			}
			tag.putIntArray("Mine", arr);
		}
		tag.putLong("CapturedAt", capturedAt);
		if (spouse != null) tag.putUUID("Spouse", spouse);
		if (home != null) {
			tag.putInt("HomeX", home.getX());
			tag.putInt("HomeY", home.getY());
			tag.putInt("HomeZ", home.getZ());
		}
		tag.putLong("MarriedDay", marriedDay);
		tag.putLong("LastGiftDay", lastGiftDay);
		tag.putLong("LastChildDay", lastChildDay);
		tag.putLong("MarriedTick", marriedTick);
		tag.putLong("LastChildTick", lastChildTick);
		tag.putBoolean("Female", isFemale());
		tag.putLong("BirthDay", birthDay);
		tag.putInt("Trait", entityData.get(DATA_TRAIT));
		tag.putLong("LastInteract", lastInteract);
		tag.putLong("LastCheckIn", lastCheckInTick);
		tag.putLong("SulkUntil", sulkUntilDay);
		tag.putLong("ScandalUntil", scandalUntil);
		tag.putInt("SkinVariant", getSkin());
		if (hall != null) tag.putIntArray("Hall", new int[]{hall.getX(), hall.getY(), hall.getZ()});
		if (mate != null) {
			tag.putUUID("Mate", mate);
			tag.putString("MateName", mateName);
		}
		if (family != null) tag.putUUID("Family", family);
		if (parentId != null) tag.putUUID("ParentId", parentId);
		tag.putInt("KidsBorn", kidsBorn);
		tag.putLong("LastAnniv", lastAnniversary);
		tag.putLong("LastDinner", lastDinnerDay);
		tag.putLong("LastHobby", lastHobbyDay);
		tag.putInt("Region", getRegion());
		tag.putLong("TalkDay", talkDay);
		tag.putInt("TalkCount", talkCount);
		if (route != null) {
			tag.putIntArray("Route", route);
			tag.putInt("RouteIdx", routeIdx);
			tag.putInt("RouteDir", routeDir);
		}
		net.minecraft.nbt.ListTag gl = new net.minecraft.nbt.ListTag();
		for (String g : gossip) gl.add(net.minecraft.nbt.StringTag.valueOf(g));
		tag.put("Gossip", gl);
		net.minecraft.nbt.ListTag ml = new net.minecraft.nbt.ListTag();
		for (String m : memories) ml.add(net.minecraft.nbt.StringTag.valueOf(m));
		tag.put("Memories", ml);
		tag.putInt("Hunger", getHunger());
		tag.putInt("Hygiene", getHygiene());
		tag.putInt("Fun", getFun());
		if (crush != null) tag.putUUID("Crush", crush);
		tag.putBoolean("Infant", isInfant());
		if (crib != null) tag.putIntArray("Crib", new int[]{crib.getX(), crib.getY(), crib.getZ()});
		tag.putIntArray("SkillXp", skillXp);
		tag.putInt("AmbIdx", ambIdx);
		tag.putInt("AmbDone", ambDone);
		tag.putInt("ChatN", chatCount);
		tag.putInt("HobbyN", hobbyCount);
		tag.putInt("SecretIdx", secretIdx);
		tag.putBoolean("SecretKnown", secretKnown);
		tag.putInt("Unrest", unrest);
		tag.putLong("UnrestDay", lastUnrestDay);
		tag.putInt("JoblessDays", joblessDays);
		tag.putInt("FormerJob", formerJob);
		tag.put("HearthInv", inventory.createTag(registryAccess()));
		net.minecraft.nbt.ListTag fl = new net.minecraft.nbt.ListTag();
		for (java.util.Map.Entry<UUID, Integer> e : feelings.entrySet()) {
			CompoundTag t = new CompoundTag();
			t.putUUID("Id", e.getKey());
			t.putInt("V", e.getValue());
			fl.add(t);
		}
		tag.put("Feelings", fl);
		if (stalkerOwner != null) tag.putUUID("StalkerOwner", stalkerOwner);
		tag.putInt("StalkerMood", stalkerMood);
		tag.putLong("LastCare", lastCareTick);
		tag.putBoolean("StalkerAngry", stalkerAngry);
		tag.putInt("StalkerGrudge", stalkerGrudge);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Job")) setJob(Job.byIndex(tag.getInt("Job")));
		following = tag.getBoolean("Following");
		affection = tag.getInt("Affection");
		captive = tag.getBoolean("Captive");
		lastMineDay = tag.contains("LastMineDay") ? tag.getLong("LastMineDay") : -1;
		int[] arr = tag.getIntArray("Mine");
		if (arr.length >= 12 && arr.length % 3 == 0) {
			mine = new BlockPos[arr.length / 3];
			for (int i = 0; i < mine.length; i++) mine[i] = new BlockPos(arr[i * 3], arr[i * 3 + 1], arr[i * 3 + 2]);
		}
		capturedAt = tag.getLong("CapturedAt");
		spouse = tag.hasUUID("Spouse") ? tag.getUUID("Spouse") : null;
		if (tag.contains("HomeX")) home = new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
		if (tag.contains("MarriedDay")) marriedDay = tag.getLong("MarriedDay");
		if (tag.contains("LastGiftDay")) lastGiftDay = tag.getLong("LastGiftDay");
		if (tag.contains("LastChildDay")) lastChildDay = tag.getLong("LastChildDay");
		if (tag.contains("MarriedTick")) marriedTick = tag.getLong("MarriedTick");
		if (tag.contains("LastChildTick")) lastChildTick = tag.getLong("LastChildTick");
		if (tag.contains("Female")) setFemale(tag.getBoolean("Female"));
		if (tag.contains("BirthDay")) birthDay = tag.getLong("BirthDay");
		if (tag.contains("Trait")) entityData.set(DATA_TRAIT, tag.getInt("Trait"));
		if (tag.contains("LastInteract")) lastInteract = tag.getLong("LastInteract");
		if (tag.contains("LastCheckIn")) lastCheckInTick = tag.getLong("LastCheckIn");
		if (tag.contains("SulkUntil")) sulkUntilDay = tag.getLong("SulkUntil");
		if (tag.contains("ScandalUntil")) scandalUntil = tag.getLong("ScandalUntil");
		if (tag.contains("SkinVariant")) setSkin(tag.getInt("SkinVariant"));
		if (tag.contains("Hall")) {
			int[] h = tag.getIntArray("Hall");
			if (h.length == 3) hall = new BlockPos(h[0], h[1], h[2]);
		}
		mate = tag.hasUUID("Mate") ? tag.getUUID("Mate") : null;
		mateName = tag.getString("MateName");
		family = tag.hasUUID("Family") ? tag.getUUID("Family") : null;
		parentId = tag.hasUUID("ParentId") ? tag.getUUID("ParentId") : null;
		kidsBorn = tag.getInt("KidsBorn");
		lastAnniversary = tag.contains("LastAnniv") ? tag.getLong("LastAnniv") : -1;
		lastDinnerDay = tag.contains("LastDinner") ? tag.getLong("LastDinner") : -1;
		setRegion(tag.getInt("Region"));
		talkDay = tag.contains("TalkDay") ? tag.getLong("TalkDay") : -1;
		talkCount = tag.getInt("TalkCount");
		if (tag.contains("Route")) {
			route = tag.getIntArray("Route");
			routeIdx = tag.getInt("RouteIdx");
			routeDir = tag.getInt("RouteDir") == 0 ? 1 : tag.getInt("RouteDir");
		}
		lastHobbyDay = tag.contains("LastHobby") ? tag.getLong("LastHobby") : -1;
		gossip.clear();
		net.minecraft.nbt.ListTag gl = tag.getList("Gossip", 8);
		for (int i = 0; i < gl.size(); i++) gossip.add(gl.getString(i));
		memories.clear();
		net.minecraft.nbt.ListTag mem = tag.getList("Memories", 8);
		for (int i = 0; i < mem.size(); i++) memories.add(mem.getString(i));
		if (tag.contains("Hunger")) {
			needsInit = false;
			entityData.set(DATA_HUNGER, tag.getInt("Hunger"));
			entityData.set(DATA_HYGIENE, tag.getInt("Hygiene"));
		}
		entityData.set(DATA_INFANT, tag.getBoolean("Infant"));
		if (tag.contains("Crib")) {
			int[] cr = tag.getIntArray("Crib");
			if (cr.length == 3) crib = new BlockPos(cr[0], cr[1], cr[2]);
		}
		if (tag.contains("SkillXp")) {
			int[] sx = tag.getIntArray("SkillXp");
			System.arraycopy(sx, 0, skillXp, 0, Math.min(sx.length, skillXp.length));
		}
		if (tag.contains("AmbIdx")) ambIdx = tag.getInt("AmbIdx");
		ambDone = tag.getInt("AmbDone");
		chatCount = tag.getInt("ChatN");
		hobbyCount = tag.getInt("HobbyN");
		if (tag.contains("SecretIdx")) secretIdx = tag.getInt("SecretIdx");
		secretKnown = tag.getBoolean("SecretKnown");
		unrest = tag.getInt("Unrest");
		lastUnrestDay = tag.contains("UnrestDay") ? tag.getLong("UnrestDay") : -1;
		joblessDays = tag.getInt("JoblessDays");
		formerJob = tag.contains("FormerJob") ? tag.getInt("FormerJob") : -1;
		if (tag.contains("Fun")) entityData.set(DATA_FUN, tag.getInt("Fun"));
		crush = tag.hasUUID("Crush") ? tag.getUUID("Crush") : null;
		stalkerGrudge = tag.getInt("StalkerGrudge");
		stalkerOwner = tag.hasUUID("StalkerOwner") ? tag.getUUID("StalkerOwner") : null;
		if (tag.contains("StalkerMood")) stalkerMood = tag.getInt("StalkerMood");
		lastCareTick = tag.getLong("LastCare");
		stalkerAngry = tag.getBoolean("StalkerAngry");
		feelings.clear();
		net.minecraft.nbt.ListTag fl = tag.getList("Feelings", 10);
		for (int i = 0; i < fl.size(); i++) {
			CompoundTag t = fl.getCompound(i);
			if (t.hasUUID("Id")) feelings.put(t.getUUID("Id"), t.getInt("V"));
		}
		if (tag.contains("HearthInv")) inventory.fromTag(tag.getList("HearthInv", 10), registryAccess());
	}

	/** The whole village rings the bells and gathers round a newly married couple. */
	private void celebrate(Player player) {
		if (!(level() instanceof ServerLevel sl)) return;
		BlockPos at = blockPosition();
		emote(EMOTE_CHEER, 140);
		sl.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 2.0f, 1.0f);
		sl.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 2.0f, 1.5f);
		sl.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 2.5, getZ(), 60, 2.5, 1.0, 2.5, 0.02);
		sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 2.0, getZ(), 12, 1.5, 0.6, 1.5, 0.0);
		for (HearthmanEntity guest : sl.getEntitiesOfClass(HearthmanEntity.class, getBoundingBox().inflate(24.0))) {
			if (guest == this || guest.getJob() == Job.STALKER || guest.isSleeping()) continue;
			guest.emote(EMOTE_CHEER, 140);
			guest.getNavigation().moveTo(getX() + (guest.getRandom().nextDouble() - 0.5) * 5.0, getY(),
					getZ() + (guest.getRandom().nextDouble() - 0.5) * 5.0, 1.0);
			sl.sendParticles(ParticleTypes.HEART, guest.getX(), guest.getY() + 2.0, guest.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
		}
		for (Player near : sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(32.0))) {
			near.sendSystemMessage(Component.literal("The whole village cheers for the happy couple!")
					.withStyle(ChatFormatting.GOLD));
		}
	}
}
