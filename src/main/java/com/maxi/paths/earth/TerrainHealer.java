package com.maxi.paths.earth;

import com.maxi.fx.Fx;
import com.maxi.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Earth magic only borrows terrain. Every ripped-up block comes back after a while, and every
 * temporary block (walls) disappears again. Saved with the world so a crash never leaves holes.
 */
public class TerrainHealer extends SavedData {
	private static final class Entry {
		final BlockPos pos; final BlockState original; final BlockState placed; final long at;
		Entry(BlockPos pos, BlockState original, BlockState placed, long at) { this.pos = pos; this.original = original; this.placed = placed; this.at = at; }
	}

	private final List<Entry> entries = new ArrayList<>();
	private final Set<BlockPos> temp = new HashSet<>();
	private final Set<BlockPos> busy = new HashSet<>();

	public static TerrainHealer get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TerrainHealer::new, (t, r) -> load(level, t), null), "maxi_terrain");
	}

	public static boolean bendable(BlockState s) {
		return s.is(ModTags.EARTH_BENDABLE) && !s.hasBlockEntity();
	}

	/** Takes a natural surface block out of the world; returns its state or null if not allowed. */
	public BlockState rip(ServerLevel level, BlockPos pos, int healTicks) {
		if (busy.contains(pos)) return null;
		BlockState s = level.getBlockState(pos);
		if (!bendable(s)) return null;
		// never break a portal frame
		for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values())
			if (level.getBlockState(pos.relative(d)).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) return null;
		BlockPos up = pos.above();
		BlockState above = level.getBlockState(up);
		if (!above.isAir()) {
			if (!above.canBeReplaced() || above.hasBlockEntity() || busy.contains(up)) return null;
			entries.add(new Entry(up.immutable(), above, null, level.getGameTime() + healTicks + 2));
			busy.add(up.immutable());
			level.setBlock(up, Blocks.AIR.defaultBlockState(), 2 | 16);
		}
		entries.add(new Entry(pos.immutable(), s, null, level.getGameTime() + healTicks));
		busy.add(pos.immutable());
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		setDirty();
		return s;
	}

	/** Places a temporary block that vanishes later and never drops anything. */
	public boolean placeTemp(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
		BlockState cur = level.getBlockState(pos);
		if (!(cur.isAir() || cur.canBeReplaced()) || busy.contains(pos) || cur.hasBlockEntity()) return false;
		entries.add(new Entry(pos.immutable(), cur, state, level.getGameTime() + ticks));
		temp.add(pos.immutable());
		busy.add(pos.immutable());
		level.setBlock(pos, state, 3);
		setDirty();
		return true;
	}

	/** Lifts a fluid source (water/lava) out of the world; it flows back in later. */
	public BlockState takeFluid(ServerLevel level, BlockPos pos, int healTicks) {
		if (busy.contains(pos)) return null;
		BlockState s = level.getBlockState(pos);
		if (!s.getFluidState().isSource() || s.hasBlockEntity() || !(s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) return null;
		entries.add(new Entry(pos.immutable(), s, null, level.getGameTime() + healTicks));
		busy.add(pos.immutable());
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		setDirty();
		return s;
	}

	/** Swaps a natural ground block for something else (a lava pool) for a while. */
	public boolean replaceTemp(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
		BlockState cur = level.getBlockState(pos);
		if (busy.contains(pos) || !bendable(cur)) return false;
		entries.add(new Entry(pos.immutable(), cur, state, level.getGameTime() + ticks));
		temp.add(pos.immutable());
		busy.add(pos.immutable());
		level.setBlock(pos, state, 3);
		setDirty();
		return true;
	}

	public boolean isTemp(BlockPos pos) { return temp.contains(pos); }

	public void tick(ServerLevel level) {
		if (entries.isEmpty()) return;
		long now = level.getGameTime();
		List<Entry> due = new ArrayList<>();
		for (Iterator<Entry> it = entries.iterator(); it.hasNext(); ) { Entry e = it.next(); if (e.at <= now) { due.add(e); it.remove(); } }
		if (due.isEmpty()) return;
		due.sort(Comparator.comparingInt(e -> e.pos.getY()));
		for (Entry e : due) heal(level, e, true);
		setDirty();
	}

	private void heal(ServerLevel level, Entry e, boolean fx) {
		busy.remove(e.pos);
		if (!level.isLoaded(e.pos)) return;
		BlockState cur = level.getBlockState(e.pos);
		if (e.placed != null) {
			temp.remove(e.pos);
			if (cur == e.placed || (!e.placed.getFluidState().isEmpty() && !cur.hasBlockEntity())) {
				level.setBlock(e.pos, e.original, 3);
			}
		} else if (cur.isAir() || cur.canBeReplaced()) {
			level.setBlock(e.pos, e.original, 3);
		}
	}

	public void healAll(ServerLevel level) {
		entries.sort(Comparator.comparingInt(e -> e.pos.getY()));
		for (Entry e : entries) heal(level, e, false);
		entries.clear();
		temp.clear();
		busy.clear();
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
		ListTag list = new ListTag();
		for (Entry e : entries) {
			CompoundTag c = new CompoundTag();
			c.put("pos", NbtUtils.writeBlockPos(e.pos));
			c.put("orig", NbtUtils.writeBlockState(e.original));
			if (e.placed != null) c.put("placed", NbtUtils.writeBlockState(e.placed));
			c.putLong("at", e.at);
			list.add(c);
		}
		tag.put("entries", list);
		return tag;
	}

	private static TerrainHealer load(ServerLevel level, CompoundTag tag) {
		TerrainHealer h = new TerrainHealer();
		var blocks = level.holderLookup(Registries.BLOCK);
		for (Tag t : tag.getList("entries", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			BlockPos pos = NbtUtils.readBlockPos(c, "pos").orElse(null);
			if (pos == null) continue;
			BlockState placed = c.contains("placed") ? NbtUtils.readBlockState(blocks, c.getCompound("placed")) : null;
			h.entries.add(new Entry(pos, NbtUtils.readBlockState(blocks, c.getCompound("orig")), placed, c.getLong("at")));
			h.busy.add(pos);
			if (placed != null) h.temp.add(pos);
		}
		return h;
	}
}
