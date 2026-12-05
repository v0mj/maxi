package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The marks of the Zuendung path (plan 2026-12-04-bomb-path, "Marks"): a primed bomb on an entity or on a block position.
 * <ul>
 *   <li>Server state per owner. Erste Bombe's <b>main</b> marks: one (two with Zweite Ladung); a new one when full drops the oldest.
 *   A mark on the owner themselves (Lebende Lunte's carry) is never a main mark and never hurts them.</li>
 *   <li>Entity marks follow their entity. Touching is marking: every bare-hand blow of the owner marks what it hits ({@link #punch}).
 *   <li>Item bombs: an item dropped while sneaking (Q) is a main mark ({@link #dropped}). Whoever picks it up (player or mob, not
 *   the owner) carries the bomb: the mark moves onto them (the stack is tagged maxi_bomb = owner) and goes off only when the owner
 *   detonates it. Dropping the tagged stack again puts the mark back on the item ({@link #carriedDrop}), so it passes from hand to
 *   hand. The owner picking it up just takes the mark off ({@link #pickup}, the item pickup and drop mixins). Going off uses the
 *   item up.
 *   Block marks stay until detonated, fate_mark_block_ticks at most.</li>
 *   <li>Contact marks: nothing until a living thing other than the owner touches them (melee damage on the marked body, a box
 *   touching it, or standing on / bumping the marked block), then they go off.</li>
 *   <li>Synced to the owner only (Net.BombMarksS2C); the owner's client draws a small ember sigil and fuse sparks on each.</li>
 *   <li>Gone on the owner's death, logout, path reset and dimension change.</li>
 * </ul>
 * Also a tiny delayed-task queue ({@link #later}) for the path's staggered blasts.
 */
public final class BombMarks {
	private BombMarks() {}

	/** One primed bomb. entity or block is set (never both). lastPos: where the entity was last seen (for a picked-up item). */
	public static final class Mark {
		public final UUID entity;
		public final BlockPos block;
		public final ResourceKey<Level> level;
		public final boolean contact;
		public final long placed;
		/** An Erste Bombe main mark (counts against the one / two limit). */
		public final boolean main;
		Vec3 lastPos;
		int lastId = -1;
		/** The marked entity is an item on the ground (picked up: the mark moves onto the picker, see carried). */
		boolean item;
		/** The mark sits on whoever carries a tagged item bomb (dropping the stack puts it back on the item). */
		boolean carried;

		Mark(UUID entity, BlockPos block, ResourceKey<Level> level, boolean contact, long placed, boolean main, Vec3 at) {
			this.entity = entity;
			this.block = block == null ? null : block.immutable();
			this.level = level;
			this.contact = contact;
			this.placed = placed;
			this.main = main;
			this.lastPos = at;
		}

		public boolean onEntity() { return entity != null; }

		/** The marked entity in l, or null (gone, other world, block mark). */
		public Entity entity(ServerLevel l) {
			if (entity == null || l.dimension() != level) return null;
			Entity e = l.getEntity(entity);
			return e != null && !e.isRemoved() ? e : null;
		}

		/** Where the bomb sits: the middle of the marked body, the top middle of the marked block, else the last known spot. */
		public Vec3 pos(ServerLevel l) {
			if (block != null) return Vec3.atCenterOf(block).add(0, 0.5, 0);
			Entity e = entity(l);
			return e != null ? e.position().add(0, e.getBbHeight() * 0.5, 0) : lastPos;
		}
	}

	private static final Map<UUID, List<Mark>> MARKS = new HashMap<>();
	/** Melee-touched contact marks waiting for the tick (the damage event must not explode inside the blow). */
	private static final List<Runnable> SOON = new ArrayList<>();
	private record Later(long due, Runnable r) {}
	private static final List<Later> LATER = new ArrayList<>();
	private static long tick;

	// ---------------------------------------------------------------- API

	/** The owner's marks (a copy; never null). */
	public static List<Mark> all(ServerPlayer owner) {
		List<Mark> l = MARKS.get(owner.getUUID());
		return l == null ? new ArrayList<>() : new ArrayList<>(l);
	}

	/** The owner's main marks (Erste Bombe), oldest first. */
	public static List<Mark> mains(ServerPlayer owner) {
		List<Mark> out = new ArrayList<>();
		for (Mark m : all(owner)) if (m.main) out.add(m);
		return out;
	}

	/** How many main marks the owner may hold: always 3 (the user's rule: every hit marks, at most three bombs at once). */
	public static int mainLimit(ServerPlayer owner) {
		return 3;
	}

	/** Hook for Zwillingslunte (Task 3): extra main marks while it lasts. */
	public static java.util.function.ToIntFunction<ServerPlayer> extraLimit = p -> 0;

	/**
	 * Marks an entity as a main mark (the owner themselves: a self mark, not main, contact only matters). A body that already carries
	 * one of the owner's marks gets it refreshed. Plays the click and the ember puff. Returns the mark.
	 */
	public static Mark mark(ServerPlayer owner, Entity target, boolean contact) { return mark(owner, target, contact, true); }

	/** As {@link #mark(ServerPlayer, Entity, boolean)}; fx false: silent (a plain punch shows only the pixel bomb). */
	public static Mark mark(ServerPlayer owner, Entity target, boolean contact, boolean fx) {
		ServerLevel l = owner.serverLevel();
		boolean self = target == owner;
		List<Mark> list = MARKS.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>());
		list.removeIf(m -> target.getUUID().equals(m.entity));
		Mark m = new Mark(target.getUUID(), null, l.dimension(), contact, l.getGameTime(), !self,
				target.position().add(0, target.getBbHeight() * 0.5, 0));
		m.lastId = target.getId();
		m.item = target instanceof ItemEntity;
		add(owner, list, m);
		if (fx) markFx(l, m.pos(l), contact);
		return m;
	}

	/** Marks a block position as a main mark. Returns the mark. */
	public static Mark markBlock(ServerPlayer owner, ServerLevel l, BlockPos pos, boolean contact) {
		List<Mark> list = MARKS.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>());
		list.removeIf(m -> pos.equals(m.block) && m.level == l.dimension());
		Mark m = new Mark(null, pos, l.dimension(), contact, l.getGameTime(), true, Vec3.atCenterOf(pos).add(0, 0.5, 0));
		add(owner, list, m);
		markFx(l, m.pos(l), contact);
		return m;
	}

	private static void add(ServerPlayer owner, List<Mark> list, Mark m) {
		list.add(m);
		if (m.main) {
			int limit = mainLimit(owner);
			List<Mark> mains = new ArrayList<>();
			for (Mark x : list) if (x.main) mains.add(x);
			for (int i = 0; i < mains.size() - limit; i++) {
				list.remove(mains.get(i));
				fizzle(owner.serverLevel(), mains.get(i));
			}
		}
		sync(owner);
	}

	/** One mark goes off now: a NORMAL blast at it (the marked body takes the full falloff minimum). */
	public static void detonate(ServerPlayer owner, Mark m) {
		List<Mark> list = MARKS.get(owner.getUUID());
		if (list != null && list.remove(m)) sync(owner);
		ServerLevel l = owner.server.getLevel(m.level);
		if (l == null) return;
		Entity e = m.entity(l);
		Vec3 at = m.pos(l);
		if (at == null) return;
		LivingEntity body = e instanceof LivingEntity le && le != owner ? le : null;
		BombBlast.explode(owner, l, at, (float) Fate.v("fate_mark_radius"), (float) Fate.v("fate_mark_damage"), BombBlast.Kind.NORMAL, body, false);
		usedUp(owner, m, e);
		DETONATED.forEach(h -> h.accept(owner, m));
	}

	/** An item bomb that went off is used up: on the ground the item goes, carried the tagged stack leaves the carrier's inventory. */
	private static void usedUp(ServerPlayer owner, Mark m, Entity e) {
		if (e instanceof ItemEntity) { e.discard(); return; }
		if (!m.carried || e == null) return;
		String id = owner.getUUID().toString();
		if (e instanceof net.minecraft.world.entity.player.Player pl) {
			var inv = pl.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) if (id.equals(bombOwner(inv.getItem(i)))) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
		} else if (e instanceof LivingEntity le) {
			for (var slot : net.minecraft.world.entity.EquipmentSlot.values())
				if (id.equals(bombOwner(le.getItemBySlot(slot)))) le.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
		}
	}

	private static final String BOMB_TAG = "maxi_bomb";

	/** The owner UUID an item bomb stack is tagged with, or null. */
	private static String bombOwner(net.minecraft.world.item.ItemStack st) {
		if (st.isEmpty()) return null;
		var cd = st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (cd == null || !cd.contains(BOMB_TAG)) return null;
		return cd.copyTag().getString(BOMB_TAG);
	}

	/** Puts a new mark in old's place (same slot in the list, same kind and age), on target. */
	private static Mark moveTo(ServerPlayer owner, Mark old, Entity target, boolean item, boolean carried) {
		List<Mark> list = MARKS.get(owner.getUUID());
		Mark m = new Mark(target.getUUID(), null, target.level().dimension(), old.contact, old.placed, old.main,
				target.position().add(0, target.getBbHeight() * 0.5, 0));
		m.lastId = target.getId();
		m.item = item;
		m.carried = carried;
		if (list != null) {
			int i = list.indexOf(old);
			if (i >= 0) list.set(i, m); else list.add(m);
		}
		sync(owner);
		return m;
	}

	/**
	 * Any player dropped a stack (Player.drop, the drop mixin): a tagged item bomb whose mark sits on the dropper moves back onto the
	 * item on the ground. A stale tag (the bomb went off or was taken back) is wiped.
	 */
	public static void carriedDrop(net.minecraft.world.entity.player.Player dropper, ItemEntity item) {
		if (item == null || !(dropper.level() instanceof ServerLevel l)) return;
		String id = bombOwner(item.getItem());
		if (id == null) return;
		ServerPlayer o = null;
		try { o = l.getServer().getPlayerList().getPlayer(UUID.fromString(id)); } catch (IllegalArgumentException ignored) {}
		List<Mark> list = o == null ? null : MARKS.get(o.getUUID());
		if (list != null) for (Mark m : new ArrayList<>(list)) {
			if (m.carried && dropper.getUUID().equals(m.entity)) { moveTo(o, m, item, true, false); return; }
		}
		net.minecraft.world.item.ItemStack st = item.getItem().copy();
		net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, st, t -> t.remove(BOMB_TAG));
		if (st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA) != null && st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).isEmpty())
			st.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		item.setItem(st);
	}

	/** Hooks after a mark went off (Task 3: Creeper-Fluesterer deed and the like). */
	public static final List<java.util.function.BiConsumer<ServerPlayer, Mark>> DETONATED = new ArrayList<>();

	/** Every mark of the owner within range blocks goes off, nearest first, the chain gap apart (Kurze Lunte: shorter). */
	public static void detonateAll(ServerPlayer owner, double range) {
		chain(owner, range, null);
	}

	/**
	 * The staggered chain. each (may be null) runs after each blast with its result (Kettenzuendung's followers). Returns how many
	 * marks were lit.
	 */
	static int chain(ServerPlayer owner, double range, java.util.function.BiConsumer<Mark, BombBlast.Result> each) {
		ServerLevel l = owner.serverLevel();
		Vec3 me = owner.position();
		List<Mark> list = new ArrayList<>();
		for (Mark m : all(owner)) {
			if (m.level != l.dimension()) continue;
			Vec3 at = m.pos(l);
			if (at != null && at.distanceTo(me) <= range) list.add(m);
		}
		list.sort(Comparator.comparingDouble(m -> m.pos(l).distanceToSqr(me)));
		int gap = Fate.ti(MagicState.get(owner).unlocked.contains("fate_p_short") ? "fate_chain_gap_ticks_short" : "fate_chain_gap_ticks");
		UUID oid = owner.getUUID();
		for (int i = 0; i < list.size(); i++) {
			Mark m = list.get(i);
			later(owner.server, (long) i * gap, () -> {
				ServerPlayer o = owner.server.getPlayerList().getPlayer(oid);
				if (o == null || !has(o, m)) return;
				detonateWith(o, m, each);
			});
		}
		return list.size();
	}

	private static void detonateWith(ServerPlayer owner, Mark m, java.util.function.BiConsumer<Mark, BombBlast.Result> each) {
		List<Mark> list = MARKS.get(owner.getUUID());
		if (list != null && list.remove(m)) sync(owner);
		ServerLevel l = owner.server.getLevel(m.level);
		if (l == null) return;
		Entity e = m.entity(l);
		Vec3 at = m.pos(l);
		LivingEntity body = e instanceof LivingEntity le && le != owner ? le : null;
		BombBlast.Result r = BombBlast.explode(owner, l, at, (float) Fate.v("fate_mark_radius"), (float) Fate.v("fate_mark_damage"), BombBlast.Kind.NORMAL, body, false);
		usedUp(owner, m, e);
		DETONATED.forEach(h -> h.accept(owner, m));
		if (each != null) each.accept(m, r);
	}

	/**
	 * Touching is marking: a bare-hand blow of the owner (a punch of Zuendschlaege, any empty-hand hit) makes what it hits a main mark
	 * (a full set drops the oldest). Not again within 4 ticks of the last (the blow and the punch land together), and a contact mark
	 * stays a contact mark (the owner's own blow never lights it).
	 */
	public static Mark punch(ServerPlayer owner, Entity target) {
		if (target == owner || target.isRemoved() || target instanceof SeekerBomb || target instanceof BubbleBomb || target instanceof BombCoin) return null;
		if (target instanceof LivingEntity le && (!le.isAlive() || !com.maxi.magic.SpellDamage.canHit(owner, le))) return null;
		List<Mark> list = MARKS.get(owner.getUUID());
		long now = owner.serverLevel().getGameTime();
		if (list != null) for (Mark m : list) {
			if (!target.getUUID().equals(m.entity)) continue;
			if (m.contact || now - m.placed <= 4) return m;
		}
		return mark(owner, target, false, false);
	}

	/** An item the owner dropped (Q): sneaking on the bomb path it becomes an item bomb, a main mark with a small spark ring. */
	public static void dropped(ServerPlayer owner, ItemEntity item) {
		if (item == null || !owner.isShiftKeyDown() || !MagicState.get(owner).has(PathType.FATE) || owner.isSpectator()) return;
		mark(owner, item, false);
		ServerLevel l = owner.serverLevel();
		Vec3 at = item.position().add(0, 0.2, 0);
		Fx.ring(l, at, 0.45, 0xFFB45A, 12, 0.12f, 0.03);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.05);
	}

	/**
	 * Someone is about to pick up item (ItemEntity.playerTouch, Mob.aiStep: the item pickup mixins). An item bomb: the owner only takes
	 * the mark off; anyone else takes the bomb along: the stack is tagged with the owner and the mark moves onto the picker (it goes
	 * off when the owner detonates it). Always false: the pickup goes on.
	 */
	public static boolean pickup(ItemEntity item, LivingEntity picker) {
		if (MARKS.isEmpty() || !(item.level() instanceof ServerLevel l) || l.getServer() == null) return false;
		for (Map.Entry<UUID, List<Mark>> en : MARKS.entrySet()) {
			for (Mark m : en.getValue()) {
				if (!m.item || !item.getUUID().equals(m.entity)) continue;
				ServerPlayer o = l.getServer().getPlayerList().getPlayer(en.getKey());
				if (o == null) return false;
				if (picker == o) { en.getValue().remove(m); sync(o); return false; } // your own bomb: the mark just goes away
				// a full inventory takes nothing: the bomb stays on the ground
				if (picker instanceof net.minecraft.world.entity.player.Player pl
						&& pl.getInventory().getFreeSlot() < 0 && pl.getInventory().getSlotWithRemainingSpace(item.getItem()) < 0) return false;
				String id = o.getUUID().toString();
				net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, item.getItem(), t -> t.putString(BOMB_TAG, id));
				moveTo(o, m, picker, false, true);
				return false;
			}
		}
		return false;
	}

	static boolean has(ServerPlayer owner, Mark m) {
		List<Mark> list = MARKS.get(owner.getUUID());
		return list != null && list.contains(m);
	}

	/** Removes every mark of the owner without a blast. */
	public static void clear(ServerPlayer owner) {
		if (MARKS.remove(owner.getUUID()) != null) sync(owner);
	}

	/** Removes one mark without a blast (a soft fizzle at it). */
	public static void remove(ServerPlayer owner, Mark m) {
		List<Mark> list = MARKS.get(owner.getUUID());
		if (list != null && list.remove(m)) {
			fizzle(owner.serverLevel(), m);
			sync(owner);
		}
	}

	/** Runs r after delay ticks (0: this tick's end). */
	public static void later(MinecraftServer server, long delay, Runnable r) {
		LATER.add(new Later(tick + Math.max(0, delay), r));
	}

	// ---------------------------------------------------------------- life cycle

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(BombMarks::tickAll);
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> MARKS.remove(h.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> { MARKS.clear(); LATER.clear(); SOON.clear(); });
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> clear(p));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> { if (e instanceof ServerPlayer p) clear(p); });
		// touching is marking: every normal melee hit (M1) puts a bomb on what it hits, no extra effects
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((pl, lv, hand, e, hit) -> {
			if (!lv.isClientSide && pl instanceof ServerPlayer sp && MagicState.get(sp).has(PathType.FATE) && !sp.isSpectator())
				punch(sp, e);
			return net.minecraft.world.InteractionResult.PASS;
		});
		// contact: a melee blow on a body carrying a contact mark lights it (the next tick)
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			Entity a = src.getEntity();
			if (a == null || a != src.getDirectEntity() || !(a instanceof LivingEntity)) return;
			if (MARKS.isEmpty()) return;
			for (Map.Entry<UUID, List<Mark>> en : MARKS.entrySet()) {
				if (a.getUUID().equals(en.getKey())) continue; // the owner's own blow never lights it
				for (Mark m : en.getValue()) {
					if (m.contact && e.getUUID().equals(m.entity)) {
						UUID oid = en.getKey();
						SOON.add(() -> {
							ServerPlayer o = e.getServer() == null ? null : e.getServer().getPlayerList().getPlayer(oid);
							if (o != null && has(o, m)) touched(o, m, a);
						});
					}
				}
			}
		});
	}

	private static void tickAll(MinecraftServer server) {
		tick++;
		if (!SOON.isEmpty()) {
			List<Runnable> now = new ArrayList<>(SOON);
			SOON.clear();
			now.forEach(BombMarks::safe);
		}
		if (!LATER.isEmpty()) {
			List<Later> due = new ArrayList<>();
			for (Iterator<Later> it = LATER.iterator(); it.hasNext(); ) {
				Later x = it.next();
				if (x.due <= tick) { due.add(x); it.remove(); }
			}
			due.forEach(x -> safe(x.r));
		}
		if (MARKS.isEmpty()) return;
		for (UUID id : new ArrayList<>(MARKS.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null || !p.isAlive() || !MagicState.get(p).has(PathType.FATE)) {
				if (p != null) clear(p); else MARKS.remove(id);
				continue;
			}
			tickOwner(p);
		}
	}

	private static void safe(Runnable r) {
		try { r.run(); } catch (RuntimeException e) { com.maxi.Maxi.LOG.error("bomb task failed", e); }
	}

	private static void tickOwner(ServerPlayer p) {
		List<Mark> list = MARKS.get(p.getUUID());
		if (list == null) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		boolean changed = false;
		for (Mark m : new ArrayList<>(list)) {
			if (!list.contains(m)) continue;
			if (m.level != l.dimension()) { list.remove(m); changed = true; continue; }
			if (m.block != null) {
				if (now - m.placed > Fate.ti("fate_mark_block_ticks")) { list.remove(m); fizzle(l, m); changed = true; continue; }
				if (m.contact) {
					AABB box = new AABB(m.block).inflate(0.05).expandTowards(0, 0.1, 0);
					LivingEntity t = toucher(l, p, box, null);
					if (t != null) { touched(p, m, t); continue; }
				}
				continue;
			}
			Entity e = l.getEntity(m.entity);
			if (e == null || e.isRemoved()) {
				// gone (an item bomb merged, burnt or taken by a hopper just goes; a carrier who logged out takes it along)
				list.remove(m);
				changed = true;
				continue;
			}
			if (e instanceof LivingEntity le && !le.isAlive()) { list.remove(m); changed = true; continue; }
			if (m.lastId != e.getId()) { m.lastId = e.getId(); changed = true; }
			m.lastPos = e.position().add(0, e.getBbHeight() * 0.5, 0);
			// a contact mark (an item bomb is picked up, not set off by touch)
			if (m.contact && !m.item) {
				LivingEntity t = toucher(l, p, e.getBoundingBox().inflate(0.08), e);
				if (t != null) touched(p, m, t);
			}
		}
		if (list.isEmpty()) MARKS.remove(p.getUUID(), list);
		if (changed) sync(p);
	}

	/** A living thing other than the owner (and the marked body) touching box, or null. Spectators and the owner's allies count too (they bump it). */
	private static LivingEntity toucher(ServerLevel l, ServerPlayer owner, AABB box, Entity self) {
		for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, box, x -> x != owner && x != self && x.isAlive() && !x.isSpectator()))
			return x;
		return null;
	}

	/** A contact mark was touched by t: it goes off (a self mark explodes at the owner without hurting them). */
	private static void touched(ServerPlayer owner, Mark m, Entity t) {
		ServerLevel l = owner.serverLevel();
		Sfx.play(l, m.pos(l), ModSounds.BOMB_FUSE, 0.6f, 1.6f);
		detonate(owner, m);
	}

	// ---------------------------------------------------------------- look and sync

	private static void markFx(ServerLevel l, Vec3 at, boolean contact) {
		Sfx.play(l, at, ModSounds.BOMB_MARK, 0.8f, contact ? 0.8f : 1.1f);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.08);
		l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 3, 0.12, 0.12, 0.12, 0.01);
		Fx.send(l, Fate.EMBER, at, 6, 0.2, 0.02);
	}

	private static void fizzle(ServerLevel l, Mark m) {
		Vec3 at = m.pos(l);
		if (at == null) return;
		l.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 5, 0.12, 0.12, 0.12, 0.01);
		Sfx.play(l, at, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, 0.3f, 1.6f);
	}

	/** Sends the owner their marks: entity ids (or -1), block positions (as longs), contact flags. */
	static void sync(ServerPlayer owner) {
		List<Mark> list = MARKS.getOrDefault(owner.getUUID(), List.of());
		ServerLevel l = owner.serverLevel();
		int n = list.size();
		int[] ents = new int[n];
		long[] blocks = new long[n];
		boolean[] contact = new boolean[n];
		for (int i = 0; i < n; i++) {
			Mark m = list.get(i);
			Entity e = m.entity(l);
			ents[i] = m.block != null ? -1 : e != null ? e.getId() : m.lastId;
			blocks[i] = m.block != null ? m.block.asLong() : 0L;
			contact[i] = m.contact;
		}
		ServerPlayNetworking.send(owner, new Net.BombMarksS2C(ents, blocks, contact));
	}
}
