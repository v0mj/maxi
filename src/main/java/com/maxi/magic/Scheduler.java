package com.maxi.magic;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntPredicate;

/** Tiny server task scheduler for staged spell effects. */
public final class Scheduler {
	private record Task(long at, Runnable run) {}
	private static final class Repeat { long next; final int every; int left; int i; final IntPredicate body; Repeat(long n, int e, int l, IntPredicate b) { next = n; every = e; left = l; body = b; } }

	private static final List<Task> TASKS = new ArrayList<>();
	private static final List<Repeat> REPEATS = new ArrayList<>();
	private static long now;

	private Scheduler() {}

	public static void after(int ticks, Runnable r) {
		TASKS.add(new Task(now + Math.max(1, ticks), r));
	}

	/** Runs body(i) times times, every ticks; stops early when body returns false. */
	public static void repeat(int delay, int every, int times, IntPredicate body) {
		REPEATS.add(new Repeat(now + Math.max(0, delay), Math.max(1, every), times, body));
	}

	public static void tick(MinecraftServer server) {
		now++;
		List<Task> due = new ArrayList<>();
		for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) { Task t = it.next(); if (t.at <= now) { due.add(t); it.remove(); } }
		for (Task t : due) {
			try { t.run.run(); } catch (Exception e) { com.maxi.Maxi.LOG.error("Spell task failed", e); }
		}
		List<Repeat> rs = new ArrayList<>(REPEATS);
		for (Repeat r : rs) {
			if (r.next > now) continue;
			boolean go;
			try { go = r.body.test(r.i++); } catch (Exception e) { com.maxi.Maxi.LOG.error("Spell task failed", e); go = false; }
			r.left--;
			r.next = now + r.every;
			if (!go || r.left <= 0) REPEATS.remove(r);
		}
	}

	public static void clear() { TASKS.clear(); REPEATS.clear(); }
}
