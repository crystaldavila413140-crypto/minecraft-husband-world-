package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;
import java.util.List;

/**
 * Miners go down the village mine together in the morning, dig ore from the chamber walls through a night and
 * a second day, and come home at the second sundown (or sooner if their pockets are full). At home the chest-depositing goal puts the haul in the
 * great hall; anything the blacksmith can use goes to him first.
 */
public class MineGoal extends Goal {
	private static final int IDLE = 0, OUT = 1, MINING = 2, BACK = 3, SMITH = 4;

	private final HearthmanEntity mob;
	private int state = IDLE;
	private int idx = -1;          // position in the route: -1 = home, otherwise the last point reached
	private int[] route = SHALLOW;
	private static final int[] SHALLOW = {0, 1, 2, 3};          // door, stair top, stair foot, upper chamber
	private static final int[] DEEP = {0, 1, 2, 4, 5, 6};       // ...then down the ramp to the deep chamber
	private static final int[] ALL = {0, 1, 2, 3, 4, 5, 6};
	private int timer;
	private int legTimer;
	private BlockPos ore;
	private HearthmanEntity smith;
	private int spiderTimer;
	private long endTime;         // game time when the shift is over: dusk of the second day

	public MineGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private long today() {
		return mob.level().getGameTime() / 24000L;
	}

	@Override
	public boolean canUse() {
		BlockPos[] w = mob.getMine();
		if (mob.getJob() != Job.MINER || w == null || mob.isCaptive() || mob.isSleeping()) return false;
		if (state != IDLE) return true; // resume after being interrupted (eating, fighting...)
		BlockPos home = mob.getHome();
		// lost far from home with no trip going (e.g. after a reload): head back the way he came
		if (mob.distanceToSqr(home.getX(), home.getY(), home.getZ()) > 30.0 * 30.0 && mob.getRandom().nextInt(40) == 0) {
			route = ALL;
			idx = nearestPoint(w);
			state = BACK;
			return true;
		}
		if (!mob.canWork() || mob.getTarget() != null || mob.lastMineDay == today()) return false;
		if (mob.getRandom().nextInt(40) != 0) return false;
		if (mob.getHealth() < mob.getMaxHealth() * 0.7f || !mob.hasRoom()) return false;
		if (mob.level().getDayTime() % 24000L > 7000L) return false; // set off in the morning
		long day = today();
		List<HearthmanEntity> crew = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(24.0, 10.0, 24.0),
				h -> h.getJob() == Job.MINER && h.getMine() != null && h.lastMineDay != day && !h.isCaptive());
		return crew.size() >= 2; // goes in a group (normally three)
	}

	private int nearestPoint(BlockPos[] w) {
		int best = 0;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < w.length; i++) {
			double d = mob.distanceToSqr(w[i].getX() + 0.5, w[i].getY(), w[i].getZ() + 0.5);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	@Override
	public boolean canContinueToUse() {
		return state != IDLE && mob.getTarget() == null && !mob.isCaptive();
	}

	@Override
	public void start() {
		mob.onTrip = true;
		if (state == IDLE) {
			state = OUT;
			idx = -1;
			// shallow on even days, down to the deep chamber on odd days
			BlockPos[] w = mob.getMine();
			route = (w != null && w.length >= 7 && today() % 2 == 1) ? DEEP : SHALLOW;
			spiderTimer = 0;
			endTime = today() * 24000L + 24000L + 12500L; // two days below ground, home by the second sundown
		}
		legTimer = 0;
		timer = 0;
	}

	@Override
	public void stop() {
		// interrupted: keep progress so he picks the trip up again; if he is done, tidy up
		if (state == IDLE) mob.onTrip = false;
		mob.getNavigation().stop();
	}

	private void finish() {
		state = IDLE;
		ore = null;
		mob.onTrip = false;
		mob.lastMineDay = today();
	}

	private boolean moveToward(BlockPos p, double speed) {
		if (timer % 20 == 0) mob.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, speed);
		return mob.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) < 9.0;
	}

	@Override
	public void tick() {
		BlockPos[] w = mob.getMine();
		if (w == null) {
			finish();
			return;
		}
		timer++;
		legTimer++;
		// the shift lasts two days and ends at the second sundown, or when the pockets are full
		if ((state == OUT || state == MINING) && (mob.level().getGameTime() >= endTime || !mob.hasRoom())) {
			state = BACK;
			legTimer = 0;
		}
		switch (state) {
			case OUT -> {
				BlockPos next = w[route[idx + 1]];
				if (moveToward(next, 1.0)) {
					idx++;
					legTimer = 0;
					if (idx == route.length - 1) state = MINING;
				} else if (legTimer > 800) {
					state = BACK;
					legTimer = 0;
				}
			}
			case MINING -> mine(w);
			case BACK -> {
				BlockPos next = idx >= 1 ? w[route[idx - 1]] : mob.getHome();
				if (idx == 0) next = mob.getHome();
				if (moveToward(next, 1.05)) {
					legTimer = 0;
					idx--;
					if (idx < 0) {
						idx = -1;
						smith = findSmith();
						if (smith != null && hasSmithStuff()) {
							state = SMITH;
							timer = 0;
						} else {
							finish();
						}
					}
				} else if (legTimer > 900) {
					// stuck: give up the trip rather than hang about underground forever
					idx = -1;
					finish();
				}
			}
			case SMITH -> {
				if (smith == null || !smith.isAlive() || timer > 900) {
					finish();
					return;
				}
				mob.getLookControl().setLookAt(smith, 30.0f, 30.0f);
				if (mob.distanceToSqr(smith) > 6.0) {
					if (timer % 20 == 0) mob.getNavigation().moveTo(smith, 1.0);
				} else {
					handOver();
					finish();
				}
			}
			default -> finish();
		}
	}

	// ------------------------------------------------------------------ digging

	private static boolean isOre(BlockState s) {
		return s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES)
				|| s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES)
				|| s.is(BlockTags.DIAMOND_ORES);
	}

	private boolean exposed(BlockPos p) {
		for (Direction d : Direction.values()) {
			if (mob.level().getBlockState(p.relative(d)).isAir()) return true;
		}
		return false;
	}

	private BlockPos findOre(BlockPos site) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(site.offset(-22, -1, -9), site.offset(22, 4, 9))) {
			if (!isOre(mob.level().getBlockState(p)) || !exposed(p)) continue;
			double d = p.distSqr(mob.blockPosition());
			if (d < bd) {
				bd = d;
				best = p.immutable();
			}
		}
		return best;
	}

	private void mine(BlockPos[] w) {
		if (!(mob.level() instanceof ServerLevel sl)) return;
		if (ore != null && !isOre(sl.getBlockState(ore))) ore = null;
		if (ore == null) {
			if (timer % 20 != 0) return;
			ore = findOre(w[route[route.length - 1]]);
			if (ore == null) {
				state = BACK;
				legTimer = 0;
				return;
			}
		}
		mob.getLookControl().setLookAt(ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5);
		if (mob.distanceToSqr(ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5) > 6.0) {
			if (timer % 20 == 0) mob.getNavigation().moveTo(ore.getX() + 0.5, ore.getY(), ore.getZ() + 0.5, 1.0);
			if (legTimer > 600) {
				ore = null;
				legTimer = 0;
			}
			return;
		}
		mob.getNavigation().stop();
		if (timer % 30 != 0) return;
		mob.swing(InteractionHand.MAIN_HAND);
		BlockState st = sl.getBlockState(ore);
		boolean deep = isDeep(st);
		List<ItemStack> drops = Block.getDrops(st, sl, ore, null, mob, new ItemStack(Items.IRON_PICKAXE));
		for (ItemStack d : drops) {
			ItemStack left = mob.getInventory().addItem(d);
			if (!left.isEmpty()) Block.popResource(sl, ore, left);
		}
		sl.levelEvent(2001, ore, Block.getId(st));
		sl.setBlock(ore, deep ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3);
		ore = null;
		legTimer = 0;
		regrow(sl, w[route[route.length - 1]], deep);
		// every so often something nasty crawls out of the rock
		spiderTimer++;
		if (spiderTimer >= 14 && sl.random.nextInt(4) == 0) {
			spiderTimer = 0;
			if (sl.getEntitiesOfClass(net.minecraft.world.entity.monster.CaveSpider.class,
					mob.getBoundingBox().inflate(12.0)).isEmpty()) {
				net.minecraft.world.entity.monster.CaveSpider sp = net.minecraft.world.entity.EntityType.CAVE_SPIDER.create(sl);
				if (sp != null) {
					sp.moveTo(mob.getX() + 3.0 - sl.random.nextInt(7), mob.getY(), mob.getZ() + 3.0 - sl.random.nextInt(7), sl.random.nextFloat() * 360f, 0f);
					if (sl.noCollision(sp)) sl.addFreshEntity(sp);
				}
			}
		}
	}

	/** The mine never runs dry: another stone block in the chamber turns into ore. */
	private void regrow(ServerLevel sl, BlockPos site, boolean deep) {
		for (int attempt = 0; attempt < 60; attempt++) {
			BlockPos p = site.offset(sl.random.nextInt(45) - 22, sl.random.nextInt(6) - 1, sl.random.nextInt(19) - 9);
			BlockState st = sl.getBlockState(p);
			if ((st.is(Blocks.STONE) || st.is(Blocks.DEEPSLATE)) && exposed(p)) {
				sl.setBlock(p, randomOre(sl.random.nextInt(100), isDeep(st)), 3);
				return;
			}
		}
	}

	private static boolean isDeep(BlockState s) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("deepslate");
	}

	public static BlockState randomOre(int roll) {
		return randomOre(roll, false);
	}

	/** Ore for the shallow chamber, or the richer deepslate kinds for the deep one. */
	public static BlockState randomOre(int roll, boolean deep) {
		if (!deep) {
			if (roll < 38) return Blocks.COAL_ORE.defaultBlockState();
			if (roll < 62) return Blocks.IRON_ORE.defaultBlockState();
			if (roll < 76) return Blocks.COPPER_ORE.defaultBlockState();
			if (roll < 84) return Blocks.GOLD_ORE.defaultBlockState();
			if (roll < 91) return Blocks.REDSTONE_ORE.defaultBlockState();
			if (roll < 97) return Blocks.LAPIS_ORE.defaultBlockState();
			return Blocks.DIAMOND_ORE.defaultBlockState();
		}
		if (roll < 20) return Blocks.DEEPSLATE_COAL_ORE.defaultBlockState();
		if (roll < 42) return Blocks.DEEPSLATE_IRON_ORE.defaultBlockState();
		if (roll < 54) return Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState();
		if (roll < 69) return Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState();
		if (roll < 82) return Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState();
		if (roll < 91) return Blocks.DEEPSLATE_LAPIS_ORE.defaultBlockState();
		return Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
	}

	// ------------------------------------------------------------------ the blacksmith

	private HearthmanEntity findSmith() {
		List<HearthmanEntity> smiths = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(45.0, 10.0, 45.0), h -> h.getJob() == Job.BLACKSMITH && !h.isCaptive());
		return smiths.stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
	}

	private static boolean smithWants(ItemStack s) {
		return s.is(Items.COAL) || s.is(Items.RAW_IRON) || s.is(Items.IRON_INGOT) || s.is(Items.IRON_ORE);
	}

	private boolean hasSmithStuff() {
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			if (smithWants(mob.getInventory().getItem(i))) return true;
		}
		return false;
	}

	/** Hands over iron and coal, as long as the smith has fewer than 48 of each. */
	private void handOver() {
		boolean gave = false;
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			ItemStack s = mob.getInventory().getItem(i);
			if (!smithWants(s)) continue;
			int have = 0;
			for (int j = 0; j < smith.getInventory().getContainerSize(); j++) {
				ItemStack t = smith.getInventory().getItem(j);
				if (ItemStack.isSameItem(t, s)) have += t.getCount();
			}
			int give = Math.min(s.getCount(), 48 - have);
			if (give <= 0) continue;
			ItemStack part = s.split(give);
			ItemStack left = smith.getInventory().addItem(part);
			if (!left.isEmpty()) s.grow(left.getCount());
			gave = true;
		}
		if (gave && mob.level() instanceof ServerLevel sl) {
			sl.playSound(null, mob.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6f, 1.0f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, smith.getX(), smith.getY() + 1.6, smith.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
		}
	}
}
