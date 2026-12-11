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
		if (target instanceof Player p && p.getUUID().equals(truceWith) && level().getGameTime() < truceUntil) return;
		super.setTarget(target);
	}

	// ------------------------------------------------------------------ talk (v41)

	private java.util.UUID truceWith;
	private long truceUntil;
	private long nextBark;

	private static final String[] NAMES = {"Grak", "Brannoc", "Vosk", "Hurl", "Dretch", "Maren", "Skoll", "Garrick", "Ysolt", "Thorn", "Rook", "Kesh"};

	public String callName() {
		return "Marauder " + NAMES[Math.floorMod(getUUID().hashCode(), NAMES.length)];
	}

	public boolean hasTruceWith(Player p) {
		return p.getUUID().equals(truceWith) && level().getGameTime() < truceUntil;
	}

	public void grantTruce(java.util.UUID who, long until) {
		truceWith = who;
		truceUntil = until;
		if (getTarget() instanceof Player t && t.getUUID().equals(who)) super.setTarget(null);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof Player p && p.getUUID().equals(truceWith)) truceUntil = 0;   // strike a marauder and the deal is off
		return super.hurt(source, amount);
	}

	public void bark(Player p, String line) {
		p.sendSystemMessage(Component.literal("<" + callName() + "> " + line).withStyle(ChatFormatting.DARK_RED));
	}

	private void barkTick() {
		if (kidMarauder || tickCount % 40 != 0 || level().getGameTime() < nextBark) return;
		Player p = level().getNearestPlayer(this, 14.0);
		if (p == null || p.isCreative() || p.isSpectator()) return;
		var r = getRandom();
		if (hasTruceWith(p)) {
			if (r.nextInt(5) == 0) {
				bark(p, pick(r, "Hmph. You've paid. Keep walking.", "Gold's gold. Don't push your luck, outsider.", "Don't linger."));
				nextBark = level().getGameTime() + 400;
			}
			return;
		}
		if (getTarget() == p) {
			if (getHealth() < getMaxHealth() * 0.3f && r.nextInt(3) == 0) {
				bark(p, pick(r, "Fall back! This one's tougher than he looks!", "I'm not dying for a stupid camp!"));
			} else if (r.nextInt(3) == 0) {
				bark(p, pick(r, "You picked the wrong camp, outsider!", "Cage's got room for one more!", "Nobody asked you to come!",
						"Run along home, little villager!", "Hah! Is that all you've got?", "Your friends can't save you here!"));
			} else {
				return;
			}
			nextBark = level().getGameTime() + 160;
		} else if (outpost != null && !raider && distanceToSqr(p) < 100.0 && r.nextInt(4) == 0) {
			bark(p, pick(r, "Turn back, outsider. This camp isn't for you.", "You're trespassing. Last warning.", "Keep walking, or you'll sleep in the cage."));
			nextBark = level().getGameTime() + 300;
		}
	}

	private static String pick(net.minecraft.util.RandomSource r, String... lines) {
		return lines[r.nextInt(lines.length)];
	}

	@Override
	public net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
		if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
		if (level().isClientSide) return net.minecraft.world.InteractionResult.sidedSuccess(true);
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) openMenu(sp, null);
		return net.minecraft.world.InteractionResult.sidedSuccess(false);
	}

	private void openMenu(net.minecraft.server.level.ServerPlayer p, String line) {
		getNavigation().stop();
		getLookControl().setLookAt(p, 30.0f, 30.0f);
		java.util.List<com.hearthfolk.net.HearthNet.Opt> o = new java.util.ArrayList<>();
		if (kidMarauder) {
			if (line == null) line = pick(getRandom(), "\"Hehe! You're BIG!\"", "\"Papa says outsiders are scary. You don't look scary.\"");
			o.add(new com.hearthfolk.net.HearthNet.Opt(60, "Say hello"));
		} else {
			if (line == null) {
				line = hasTruceWith(p) ? "\"Hmph. What now, paid friend?\""
						: pick(getRandom(), "\"What do YOU want, outsider?\"", "\"Talk fast. I'm not feeling patient.\"", "He sizes you up, hand on his weapon.");
			}
			o.add(new com.hearthfolk.net.HearthNet.Opt(60, "Talk"));
			o.add(new com.hearthfolk.net.HearthNet.Opt(61, "Taunt him"));
			o.add(new com.hearthfolk.net.HearthNet.Opt(62, "Pay for safe passage (3 gold ingots)"));
			o.add(new com.hearthfolk.net.HearthNet.Opt(63, "Ask about the cage"));
			o.add(new com.hearthfolk.net.HearthNet.Opt(64, "Demand the captives be freed"));
		}
		com.hearthfolk.net.HearthNet.open(p, this, kidMarauder ? "Little Marauder" : callName(), line, o);
	}

	public void choose(net.minecraft.server.level.ServerPlayer p, int id) {
		var r = getRandom();
		switch (id) {
			case 60 -> openMenu(p, kidMarauder
					? pick(r, "\"Wanna see my stick? It's the BEST stick.\"", "\"I'm going to be a raider when I grow up!\"")
					: pick(r, "\"The village folk are soft. Soft folk make easy pickings.\"", "\"Our camp, our rules. Don't forget it.\"",
					"\"Gold, grain, and the girls from the villages. That's what we take.\"", "\"Say one more word and I'll make it your last.\""));
			case 61 -> {
				if (kidMarauder) {
					openMenu(p, "\"Hey! That's mean!\"");
					return;
				}
				truceUntil = 0;
				bark(p, pick(r, "Oh, you've done it now!", "I'll teach you manners!", "Big talk! Let's see you back it up!"));
				super.setTarget(p);
				p.closeContainer();
				com.hearthfolk.net.HearthNet.open(p, this, callName(), "He draws his weapon. \"Say your prayers.\"", java.util.List.of());
			}
			case 62 -> {
				int have = 0;
				for (ItemStack s : p.getInventory().items) if (s.is(Items.GOLD_INGOT)) have += s.getCount();
				if (have < 3) {
					openMenu(p, "\"Three gold ingots. I can count, outsider, and you can't afford me.\"");
					return;
				}
				int left = 3;
				for (ItemStack s : p.getInventory().items) {
					if (left <= 0) break;
					if (!s.is(Items.GOLD_INGOT)) continue;
					int take = Math.min(left, s.getCount());
					s.shrink(take);
					left -= take;
				}
				long until = level().getGameTime() + 6000L;
				for (MarauderEntity m : level().getEntitiesOfClass(MarauderEntity.class, getBoundingBox().inflate(32.0))) {
					if (!m.isKidMarauder()) m.grantTruce(p.getUUID(), until);
				}
				openMenu(p, "He weighs the gold and grins. \"Pleasure. The camp leaves you alone for a while. Don't touch our things, and don't draw steel.\"\n\n(Marauders near here won't attack you for five minutes. Hit one and the deal is off.)");
			}
			case 63 -> openMenu(p, pick(r, "\"Fine piece of work, that cage. Never been empty for long.\"", "\"Women from the villages. They wait there until we decide.\"",
					"\"Eight days, then they're ours for good. That's the rule.\""));
			case 64 -> openMenu(p, pick(r, "\"Ha! Free them yourself, if you can get past us.\"", "\"You? Against the whole camp? Brave. And stupid.\""));
			default -> {
			}
		}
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
		if (!level().isClientSide) {
			updateHealthBar();
			barkTick();
		}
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
