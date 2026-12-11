package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The copper sorters: they find a crowded, mixed-up chest, carry a full stack of 64 out of it, and put it in a chest
 * that already holds that item (or an empty chest, or a brand new chest if the village has run out).
 * Chests holding only one kind of item count as "sorted" and are never emptied, so stacks only flow one way.
 */
public class SortChestsGoal extends Goal {
	private static final int RADIUS = 40;
	private static final int MAX_CHESTS = 18;
	private static final int CROWDED = 8;

	private final HearthmanEntity mob;
	private BlockPos src;
	private BlockPos dst;
	private boolean dstIsNew;
	private boolean carrying;
	private int cooldown;
	private int timer;

	public SortChestsGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 100 + mob.getRandom().nextInt(200);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	// ------------------------------------------------------------ scanning

	private List<BlockPos> chests() {
		List<BlockPos> out = new ArrayList<>();
		if (!(mob.level() instanceof ServerLevel sl)) return out;
		BlockPos c = mob.getHall() != null ? mob.getHall() : mob.getHome();
		for (int cx = (c.getX() - RADIUS) >> 4; cx <= (c.getX() + RADIUS) >> 4; cx++) {
			for (int cz = (c.getZ() - RADIUS) >> 4; cz <= (c.getZ() + RADIUS) >> 4; cz++) {
				LevelChunk ch = sl.getChunkSource().getChunkNow(cx, cz);
				if (ch == null) continue;
				for (BlockEntity be : new ArrayList<>(ch.getBlockEntities().values())) {
					if (!(be instanceof ChestBlockEntity)) continue;
					BlockState s = be.getBlockState();
					if (!(s.getBlock() instanceof ChestBlock)) continue;
					if (s.getValue(ChestBlock.TYPE) == ChestType.RIGHT) continue; // count a double chest once
					BlockPos p = be.getBlockPos();
					if (Math.abs(p.getX() - c.getX()) <= RADIUS && Math.abs(p.getZ() - c.getZ()) <= RADIUS && Math.abs(p.getY() - c.getY()) <= 12) {
						out.add(p.immutable());
					}
				}
			}
		}
		return out;
	}

	private int used(Container c) {
		int n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) n++;
		return n;
	}

	private Set<Item> kinds(Container c) {
		Set<Item> s = new HashSet<>();
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack st = c.getItem(i);
			if (!st.isEmpty()) s.add(st.getItem());
		}
		return s;
	}

	private boolean hasRoomFor(Container c, ItemStack stack) {
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			if (s.isEmpty()) return true;
			if (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() < s.getMaxStackSize()) return true;
		}
		return false;
	}

	private int fullStackSlot(Container c) {
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			if (!s.isEmpty() && s.getMaxStackSize() > 1 && s.getCount() >= s.getMaxStackSize()) return i;
		}
		return -1;
	}

	private int carriedSlot() {
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			ItemStack s = mob.getInventory().getItem(i);
			if (!s.isEmpty() && s.getMaxStackSize() > 1 && s.getCount() >= s.getMaxStackSize()) return i;
		}
		return -1;
	}

	/** Finds where this stack should go: a pure chest of the same item, else an empty one, else a spot for a new chest. */
	private boolean chooseDestination(ItemStack stack, BlockPos avoid, List<BlockPos> chests) {
		dst = null;
		dstIsNew = false;
		BlockPos empty = null;
		double bestPure = Double.MAX_VALUE;
		double bestEmpty = Double.MAX_VALUE;
		BlockPos pure = null;
		for (BlockPos p : chests) {
			if (p.equals(avoid)) continue;
			Container c = GoalUtil.containerAt(mob.level(), p);
			if (c == null) continue;
			Set<Item> k = kinds(c);
			double d = p.distSqr(mob.blockPosition());
			if (k.isEmpty()) {
				if (d < bestEmpty) {
					bestEmpty = d;
					empty = p;
				}
			} else if (k.size() == 1 && k.contains(stack.getItem()) && hasRoomFor(c, stack)) {
				if (d < bestPure) {
					bestPure = d;
					pure = p;
				}
			}
		}
		if (pure != null) {
			dst = pure;
			return true;
		}
		if (empty != null) {
			dst = empty;
			return true;
		}
		if (chests.size() < MAX_CHESTS) {
			BlockPos around = avoid != null ? avoid : (mob.getHall() != null ? mob.getHall() : mob.getHome());
			BlockPos spot = findChestSpot(around);
			if (spot != null) {
				dst = spot;
				dstIsNew = true;
				return true;
			}
		}
		return false;
	}

	private BlockPos findChestSpot(BlockPos around) {
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				for (int dy = -2; dy <= 2; dy++) {
					BlockPos p = around.offset(dx, dy, dz);
					double d = dx * dx + dz * dz + dy * dy * 4;
					if (d < 5 || d >= bestD) continue;
					if (!mob.level().isLoaded(p)) continue;
					if (!mob.level().getBlockState(p).isAir() || !mob.level().getBlockState(p.above()).isAir()) continue;
					if (!mob.level().getBlockState(p.below()).isFaceSturdy(mob.level(), p.below(), Direction.UP)) continue;
					boolean nearChest = false;
					for (Direction dir : Direction.Plane.HORIZONTAL) {
						if (mob.level().getBlockState(p.relative(dir)).getBlock() instanceof ChestBlock) nearChest = true;
					}
					if (nearChest) continue;
					bestD = d;
					best = p;
				}
			}
		}
		return best;
	}

	// ------------------------------------------------------------ goal

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.SORTER || !mob.canWork() || mob.getTarget() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 100 + mob.getRandom().nextInt(100);
		List<BlockPos> chests = chests();
		if (chests.size() < 1) return false;
		int slot = carriedSlot();
		if (slot >= 0) {
			// still holding a stack from earlier: finish delivering it
			carrying = true;
			src = null;
			return chooseDestination(mob.getInventory().getItem(slot), null, chests);
		}
		// otherwise look for the most crowded mixed chest holding a full stack
		BlockPos bestSrc = null;
		int bestUsed = -1;
		for (BlockPos p : chests) {
			Container c = GoalUtil.containerAt(mob.level(), p);
			if (c == null) continue;
			int u = used(c);
			if (u < CROWDED || kinds(c).size() <= 1 || fullStackSlot(c) < 0) continue;
			if (u > bestUsed) {
				bestUsed = u;
				bestSrc = p;
			}
		}
		if (bestSrc == null) return false;
		Container c = GoalUtil.containerAt(mob.level(), bestSrc);
		ItemStack sample = c.getItem(fullStackSlot(c));
		if (!chooseDestination(sample, bestSrc, chests)) {
			cooldown = 600;
			return false;
		}
		src = bestSrc;
		carrying = false;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return (src != null || carrying) && dst != null && timer < 900 && mob.canWork();
	}

	@Override
	public void start() {
		timer = 0;
		GoalUtil.moveTo(mob, carrying ? dst : src, 1.0);
	}

	@Override
	public void stop() {
		src = null;
		dst = null;
		dstIsNew = false;
		carrying = false;
		mob.getNavigation().stop();
		cooldown = 60;
	}

	@Override
	public void tick() {
		timer++;
		BlockPos goal = carrying ? dst : src;
		if (goal == null) return;
		mob.getLookControl().setLookAt(goal.getX() + 0.5, goal.getY() + 0.5, goal.getZ() + 0.5);
		if (GoalUtil.distSq(mob, goal) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, goal, 1.0);
			return;
		}
		mob.swing(InteractionHand.MAIN_HAND);
		if (!carrying) {
			Container c = GoalUtil.containerAt(mob.level(), src);
			int slot = c == null ? -1 : fullStackSlot(c);
			if (slot < 0) {
				dst = null;
				return;
			}
			ItemStack taken = c.getItem(slot).copy();
			c.setItem(slot, ItemStack.EMPTY);
			c.setChanged();
			ItemStack left = mob.getInventory().addItem(taken);
			if (!left.isEmpty()) {
				c.setItem(slot, left);
				dst = null;
				return;
			}
			mob.level().playSound(null, src, SoundEvents.CHEST_OPEN, SoundSource.NEUTRAL, 0.5f, 1.2f);
			if (mob.getRandom().nextInt(3) == 0) mob.speak("Let's tidy this up!");
			carrying = true;
			timer = 0;
			GoalUtil.moveTo(mob, dst, 1.0);
			return;
		}
		// deliver
		int slot = carriedSlot();
		if (slot < 0) {
			dst = null;
			return;
		}
		if (dstIsNew && !(mob.level().getBlockState(dst).getBlock() instanceof ChestBlock)) {
			Direction face = Direction.NORTH;
			BlockPos from = src != null ? src : mob.blockPosition();
			int ddx = from.getX() - dst.getX();
			int ddz = from.getZ() - dst.getZ();
			face = Math.abs(ddx) > Math.abs(ddz) ? (ddx > 0 ? Direction.EAST : Direction.WEST) : (ddz > 0 ? Direction.SOUTH : Direction.NORTH);
			mob.level().setBlock(dst, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face), 3);
		}
		Container target = GoalUtil.containerAt(mob.level(), dst);
		if (target == null) {
			dst = null;
			return;
		}
		ItemStack s = mob.getInventory().getItem(slot);
		ItemStack rest = HopperBlockEntity.addItem(null, target, s.copy(), null);
		mob.getInventory().setItem(slot, rest);
		mob.level().playSound(null, dst, SoundEvents.CHEST_CLOSE, SoundSource.NEUTRAL, 0.5f, 1.2f);
		mob.hearts(1);
		cooldown = 40;
		dst = null;
	}
}
