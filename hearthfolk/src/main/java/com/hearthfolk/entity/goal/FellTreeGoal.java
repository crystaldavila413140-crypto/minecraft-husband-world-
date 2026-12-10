package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Woodcutters walk to a real tree (logs on dirt with leaves above), chop it down log by log, and replant. */
public class FellTreeGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos base;
	private final List<BlockPos> logs = new ArrayList<>();
	private int cooldown;
	private int swingTimer;
	private int giveUp;
	private boolean chopping;

	public FellTreeGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean isTreeBase(BlockPos p) {
		Level level = mob.level();
		if (!level.getBlockState(p).is(BlockTags.LOGS)) return false;
		if (!level.getBlockState(p.below()).is(BlockTags.DIRT)) return false;
		// A real tree has leaves near its top; a house's log frame doesn't.
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int y = 0;
		while (y < 14 && level.getBlockState(m.set(p.getX(), p.getY() + y, p.getZ())).is(BlockTags.LOGS)) y++;
		for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, y - 3, -2), p.offset(2, y + 1, 2))) {
			if (level.getBlockState(q).is(BlockTags.LEAVES)) return true;
		}
		return false;
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.WOODCUTTER || !mob.canWork()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 80 + mob.getRandom().nextInt(60);
		if (!mob.hasRoom()) return false;
		base = GoalUtil.findNearest(mob, GoalUtil.RADIUS, this::isTreeBase);
		return base != null;
	}

	@Override
	public boolean canContinueToUse() {
		return base != null && mob.canWork() && giveUp < 900;
	}

	@Override
	public void start() {
		giveUp = 0;
		chopping = false;
		logs.clear();
		GoalUtil.moveTo(mob, base, 1.0);
	}

	@Override
	public void stop() {
		base = null;
		chopping = false;
		logs.clear();
		mob.getNavigation().stop();
	}

	private void collectLogs() {
		Level level = mob.level();
		Set<BlockPos> seen = new HashSet<>();
		List<BlockPos> frontier = new ArrayList<>();
		frontier.add(base);
		seen.add(base);
		while (!frontier.isEmpty() && seen.size() < 48) {
			BlockPos cur = frontier.remove(frontier.size() - 1);
			for (BlockPos n : BlockPos.betweenClosed(cur.offset(-1, -1, -1), cur.offset(1, 1, 1))) {
				if (seen.contains(n) || !level.getBlockState(n).is(BlockTags.LOGS)) continue;
				BlockPos im = n.immutable();
				seen.add(im);
				frontier.add(im);
			}
		}
		logs.addAll(seen);
		// Top first, so the tree comes down naturally and the base is last.
		logs.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).reversed());
	}

	@Override
	public void tick() {
		giveUp++;
		Level level = mob.level();
		mob.getLookControl().setLookAt(base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5);
		if (!chopping) {
			if (!level.getBlockState(base).is(BlockTags.LOGS)) {
				base = null; // someone else got it
				return;
			}
			if (GoalUtil.distSq(mob, base) > 12.0) {
				if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, base, 1.0);
				return;
			}
			mob.getNavigation().stop();
			collectLogs();
			chopping = true;
			swingTimer = 0;
			return;
		}
		if (logs.isEmpty()) {
			replant();
			cooldown = 40;
			base = null;
			return;
		}
		if (++swingTimer % 8 != 0) return;
		mob.swing(InteractionHand.MAIN_HAND);
		BlockPos p = logs.remove(0);
		if (level.getBlockState(p).is(BlockTags.LOGS)) {
			level.destroyBlock(p, true, mob);
			level.playSound(null, p, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
		}
	}

	private void replant() {
		var inv = mob.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !s.is(ItemTags.SAPLINGS) || !(s.getItem() instanceof BlockItem bi)) continue;
			var state = bi.getBlock().defaultBlockState();
			if (mob.level().getBlockState(base).canBeReplaced() && state.canSurvive(mob.level(), base)) {
				mob.level().setBlock(base, state, 3);
				mob.level().playSound(null, base, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
				s.shrink(1);
				if (s.isEmpty()) inv.setItem(i, ItemStack.EMPTY);
			}
			return;
		}
	}
}
