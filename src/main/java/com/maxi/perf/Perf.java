package com.maxi.perf;

import com.maxi.Maxi;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dev profiler for lag hunting: /maxi perf start [label] ... /maxi perf stop writes run/perf/&lt;stamp&gt;[-label].txt (server side) and
 * tells every client to write &lt;stamp&gt;[-label]-client.txt next to it (client side: com.maxi.client.perf.ClientPerf).
 * <p>
 * While it runs it records per server tick: tick time, time spent in entity ticks (per entity type, via a mixin on
 * ServerLevel#tickNonPassenger), time in the end-of-tick callbacks (Maxi's ServerEvents among them), particle packets
 * delivered (via a mixin on the packet send: ALL particle packets of the server, vanilla types included), custom payloads
 * (namespace maxi, which includes the oωo particle systems "maxi:holy_fx" etc.) and every other packet. When it is off,
 * the mixins only read one static boolean.
 */
public final class Perf {
	private Perf() {}

	/** Read by the mixins on every call: the only cost while the profiler is off. */
	public static volatile boolean active;

	/** Server to client: the profiler was switched on (stamp = file name stem) or off. */
	public record PerfS2C(boolean on, String stamp) implements CustomPacketPayload {
		public static final Type<PerfS2C> TYPE = new Type<>(Maxi.id("perf"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PerfS2C> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, PerfS2C::on, ByteBufCodecs.STRING_UTF8, PerfS2C::stamp, PerfS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** Directory both reports go to: run/perf in the dev environment. */
	public static Path dir() { return FabricLoader.getInstance().getGameDir().resolve("perf"); }

	public static void init() {
		PayloadTypeRegistry.playS2C().register(PerfS2C.TYPE, PerfS2C.CODEC);
		ResourceLocation pre = Maxi.id("perf_pre"), post = Maxi.id("perf_post");
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(pre, Event.DEFAULT_PHASE);
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, post);
		ServerTickEvents.START_SERVER_TICK.register(s -> { if (active) tickStart = System.nanoTime(); });
		ServerTickEvents.END_SERVER_TICK.register(pre, s -> { if (active) cbStart = System.nanoTime(); });
		ServerTickEvents.END_SERVER_TICK.register(post, s -> { if (active) endTick(s); });
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> { if (active) stop(s); });
	}

	// ------------------------------------------------------------------ state

	private static final Object LOCK = new Object();
	private static String stamp, label;
	private static long startMillis, startNanos, tickStart, cbStart;
	private static int ticks;
	private static long gcCount0, gcTime0;

	// per-tick accumulators (reset after every recorded tick)
	private static long entNanos, maxiEntNanos, entT0;
	private static int entTicked, maxiEntTicked;
	private static int partPackets, partCount, payMaxi, payOther, packets;

	private static final Series S_TICK = new Series(), S_ENT = new Series(), S_MAXI_ENT = new Series(), S_CB = new Series(),
			S_PART_PK = new Series(), S_PART = new Series(), S_PAY = new Series(), S_PAY_OTHER = new Series(), S_PK = new Series(),
			S_ENT_N = new Series(), S_MAXI_ENT_N = new Series();

	private static final class EntAcc {
		final String id;
		final boolean maxi;
		long nanos, calls, tickNanos, maxTickNanos, countSum;
		int tickCount, peak, ticksPresent;
		EntAcc(String id) { this.id = id; this.maxi = id.startsWith("maxi:"); }
	}
	private static final Map<EntityType<?>, EntAcc> ENT = new HashMap<>();
	private static final Map<String, long[]> PART_BY_TYPE = new HashMap<>(), PAY_BY_ID = new HashMap<>();
	private static final Map<Class<?>, long[]> PK_BY_CLASS = new HashMap<>();
	private static final Map<ParticleType<?>, String> PARTICLE_IDS = new HashMap<>();

	private record Worst(int tick, float ms, float entMs, float maxiEntMs, float cbMs, int partPk, int part, int pay, int pk, int entN, String maxiEnts) {}
	private static final List<Worst> WORST = new ArrayList<>();

	private static void reset() {
		ticks = 0;
		tickStart = 0;
		cbStart = 0;
		entNanos = maxiEntNanos = entT0 = 0;
		entTicked = maxiEntTicked = 0;
		partPackets = partCount = payMaxi = payOther = packets = 0;
		for (Series s : new Series[]{S_TICK, S_ENT, S_MAXI_ENT, S_CB, S_PART_PK, S_PART, S_PAY, S_PAY_OTHER, S_PK, S_ENT_N, S_MAXI_ENT_N}) s.clear();
		ENT.clear();
		PART_BY_TYPE.clear();
		PAY_BY_ID.clear();
		PK_BY_CLASS.clear();
		WORST.clear();
	}

	// ------------------------------------------------------------------ hooks (called from the mixins)

	/** A packet is about to be sent to a client (mixin on ServerCommonPacketListenerImpl#send). */
	public static void onPacket(Packet<?> p) {
		synchronized (LOCK) { record(p); }
	}

	private static void record(Packet<?> p) {
		packets++;
		PK_BY_CLASS.computeIfAbsent(p.getClass(), c -> new long[1])[0]++;
		if (p instanceof ClientboundLevelParticlesPacket lp) {
			int n = Math.max(1, lp.getCount());
			partPackets++;
			partCount += n;
			long[] a = PART_BY_TYPE.computeIfAbsent(particleId(lp.getParticle().getType()), k -> new long[2]);
			a[0]++;
			a[1] += n;
		} else if (p instanceof ClientboundCustomPayloadPacket cp) {
			ResourceLocation id = cp.payload().type().id();
			if (Maxi.ID.equals(id.getNamespace())) payMaxi++; else payOther++;
			PAY_BY_ID.computeIfAbsent(id.toString(), k -> new long[1])[0]++;
		} else if (p instanceof BundlePacket<?> b) {
			for (Object o : b.subPackets()) record((Packet<?>) o);
		}
	}

	private static String particleId(ParticleType<?> t) {
		String s = PARTICLE_IDS.get(t);
		if (s == null) {
			ResourceLocation k = BuiltInRegistries.PARTICLE_TYPE.getKey(t);
			s = k == null ? "?" : k.toString();
			PARTICLE_IDS.put(t, s);
		}
		return s;
	}

	/** An entity is about to tick (mixin on ServerLevel#tickNonPassenger). */
	public static void entityStart() { entT0 = System.nanoTime(); }

	public static void entityEnd(Entity e) {
		long t0 = entT0;
		if (t0 == 0) return;
		entT0 = 0;
		long d = System.nanoTime() - t0;
		EntAcc a = ENT.computeIfAbsent(e.getType(), t -> new EntAcc(EntityType.getKey(t).toString()));
		a.nanos += d;
		a.calls++;
		a.tickNanos += d;
		a.tickCount++;
		entNanos += d;
		entTicked++;
		if (a.maxi) { maxiEntNanos += d; maxiEntTicked++; }
	}

	// ------------------------------------------------------------------ tick bookkeeping

	private static void endTick(MinecraftServer server) {
		long now = System.nanoTime();
		if (tickStart == 0) { clearTickAccumulators(); return; } // started in the middle of a tick: skip that one
		float ms = (now - tickStart) / 1e6f;
		float cbMs = cbStart == 0 ? 0 : (now - cbStart) / 1e6f;
		ticks++;
		int pPk, pCount, pMaxi, pOther, pk;
		synchronized (LOCK) { pPk = partPackets; pCount = partCount; pMaxi = payMaxi; pOther = payOther; pk = packets; }
		float entMs = entNanos / 1e6f, maxiEntMs = maxiEntNanos / 1e6f;
		S_TICK.add(ms);
		S_ENT.add(entMs);
		S_MAXI_ENT.add(maxiEntMs);
		S_CB.add(cbMs);
		S_PART_PK.add(pPk);
		S_PART.add(pCount);
		S_PAY.add(pMaxi);
		S_PAY_OTHER.add(pOther);
		S_PK.add(pk);
		S_ENT_N.add(entTicked);
		S_MAXI_ENT_N.add(maxiEntTicked);
		boolean worst = WORST.size() < 10 || ms > WORST.get(WORST.size() - 1).ms();
		StringBuilder who = worst ? new StringBuilder() : null;
		for (EntAcc a : ENT.values()) {
			if (a.tickCount == 0) continue;
			a.ticksPresent++;
			a.countSum += a.tickCount;
			if (a.tickCount > a.peak) a.peak = a.tickCount;
			if (a.tickNanos > a.maxTickNanos) a.maxTickNanos = a.tickNanos;
			if (who != null && a.maxi) who.append(who.length() > 0 ? ", " : "").append(a.id.substring(5)).append(" x").append(a.tickCount).append(String.format(Locale.ROOT, " (%.2f ms)", a.tickNanos / 1e6));
			a.tickCount = 0;
			a.tickNanos = 0;
		}
		if (worst) {
			WORST.add(new Worst(ticks, ms, entMs, maxiEntMs, cbMs, pPk, pCount, pMaxi, pk, entTicked, who.length() == 0 ? "-" : who.toString()));
			WORST.sort(Comparator.comparingDouble(Worst::ms).reversed());
			while (WORST.size() > 10) WORST.remove(WORST.size() - 1);
		}
		clearTickAccumulators();
	}

	private static void clearTickAccumulators() {
		entNanos = maxiEntNanos = 0;
		entTicked = maxiEntTicked = 0;
		cbStart = 0;
		tickStart = 0;
		synchronized (LOCK) { partPackets = partCount = payMaxi = payOther = packets = 0; }
		for (EntAcc a : ENT.values()) { a.tickCount = 0; a.tickNanos = 0; }
	}

	// ------------------------------------------------------------------ start / stop

	public static boolean running() { return active; }

	/** Starts recording; returns a message for the operator. */
	public static String start(MinecraftServer server, String lbl) {
		if (active) return "Perf-Messung läuft schon (/maxi perf stop beendet sie).";
		reset();
		label = lbl == null || lbl.isBlank() ? null : lbl.replaceAll("[^A-Za-z0-9_.-]", "_");
		stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + (label == null ? "" : "-" + label);
		startMillis = System.currentTimeMillis();
		startNanos = System.nanoTime();
		long[] gc = gc();
		gcCount0 = gc[0];
		gcTime0 = gc[1];
		active = true;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new PerfS2C(true, stamp));
		return "Perf-Messung gestartet (" + stamp + "). /maxi perf stop schreibt run/perf/" + stamp + ".txt und " + stamp + "-client.txt";
	}

	/** Stops recording and writes the report; returns a message for the operator. */
	public static String stop(MinecraftServer server) {
		if (!active) return "Keine Perf-Messung aktiv (/maxi perf start).";
		active = false;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p, new PerfS2C(false, stamp));
		String text = report(server);
		Path f = dir().resolve(stamp + ".txt");
		try {
			Files.createDirectories(dir());
			Files.writeString(f, text, StandardCharsets.UTF_8);
		} catch (IOException e) {
			Maxi.LOG.error("perf report not written", e);
			return "Perf-Bericht konnte nicht geschrieben werden: " + e.getMessage();
		}
		Maxi.LOG.info("perf report: {}", f.toAbsolutePath());
		return "Perf: " + ticks + " Ticks, avg " + String.format(Locale.ROOT, "%.2f", S_TICK.avg()) + " ms, max " + String.format(Locale.ROOT, "%.2f", S_TICK.max()) + " ms -> " + f.toAbsolutePath();
	}

	private static long[] gc() {
		long c = 0, t = 0;
		for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
			if (b.getCollectionCount() > 0) c += b.getCollectionCount();
			if (b.getCollectionTime() > 0) t += b.getCollectionTime();
		}
		return new long[]{c, t};
	}

	// ------------------------------------------------------------------ report

	private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

	private static String report(MinecraftServer server) {
		StringBuilder sb = new StringBuilder(4096);
		double secs = (System.nanoTime() - startNanos) / 1e9;
		long[] gc = gc();
		Runtime rt = Runtime.getRuntime();
		sb.append("Maxi perf report (server)\n");
		sb.append("stamp: ").append(stamp).append("\n");
		sb.append("label: ").append(label == null ? "-" : label).append("\n");
		sb.append("mod version: ").append(FabricLoader.getInstance().getModContainer(Maxi.ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?")).append("\n");
		sb.append("started: ").append(java.time.Instant.ofEpochMilli(startMillis)).append("\n");
		sb.append("duration: ").append(f(secs)).append(" s, ").append(ticks).append(" ticks recorded, players online: ").append(server.getPlayerCount()).append("\n");
		sb.append("JVM: GC runs ").append(gc[0] - gcCount0).append(", GC time ").append(gc[1] - gcTime0).append(" ms, heap used ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append(" MB of ").append(rt.maxMemory() >> 20).append(" MB\n\n");

		sb.append("== server tick (ms, START_SERVER_TICK to end of the last END_SERVER_TICK callback) ==\n");
		sb.append("tick:            ").append(S_TICK.line("ms")).append("\n");
		sb.append("ticks > 50 ms:   ").append(S_TICK.countAbove(50)).append(" of ").append(ticks).append("  (> 25 ms: ").append(S_TICK.countAbove(25)).append(")\n");
		sb.append("entity ticks:    ").append(S_ENT.line("ms")).append("   (all entity types, ServerLevel#tickNonPassenger)\n");
		sb.append("  of which maxi: ").append(S_MAXI_ENT.line("ms")).append("\n");
		sb.append("end callbacks:   ").append(S_CB.line("ms")).append("   (default phase of END_SERVER_TICK: Maxi ServerEvents with Scheduler, MagicServer.tickPlayer, Minions, Decay, Alchemy + other mods)\n");
		sb.append("entities ticked per tick: avg ").append(f(S_ENT_N.avg())).append("  max ").append(f(S_ENT_N.max())).append("   (maxi: avg ").append(f(S_MAXI_ENT_N.avg())).append("  max ").append(f(S_MAXI_ENT_N.max())).append(")\n\n");

		sb.append("== particles sent (ALL particle packets of the server, vanilla types too: Maxi code mostly uses sendParticles, so this is the Maxi load plus little else) ==\n");
		sb.append("packets delivered per tick: avg ").append(f(S_PART_PK.avg())).append("  p95 ").append(f(S_PART_PK.pct(0.95))).append("  max ").append(f(S_PART_PK.max())).append("   (one per player in range per sendParticles call)\n");
		sb.append("particles per tick:         avg ").append(f(S_PART.avg())).append("  p95 ").append(f(S_PART.pct(0.95))).append("  max ").append(f(S_PART.max())).append("   (sum of the count of each packet delivered; count 0 = 1)\n");
		long maxiP = 0, otherP = 0;
		for (var e : PART_BY_TYPE.entrySet()) if (e.getKey().startsWith("maxi:")) maxiP += e.getValue()[1]; else otherP += e.getValue()[1];
		sb.append("by namespace (whole run): maxi types ").append(maxiP).append(" particles, other (vanilla) types ").append(otherP).append(" particles\n");
		sb.append("top types (packets / particles):\n");
		PART_BY_TYPE.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[1], a.getValue()[1])).limit(10)
				.forEach(e -> sb.append("  ").append(String.format(Locale.ROOT, "%-34s %8d / %8d", e.getKey(), e.getValue()[0], e.getValue()[1])).append("\n"));
		sb.append("\n== network ==\n");
		sb.append("maxi custom payloads per tick (namespace maxi, incl. maxi:holy_fx etc. oωo particle systems): avg ").append(f(S_PAY.avg())).append("  p95 ").append(f(S_PAY.pct(0.95))).append("  max ").append(f(S_PAY.max())).append("\n");
		sb.append("other custom payloads per tick: avg ").append(f(S_PAY_OTHER.avg())).append("  max ").append(f(S_PAY_OTHER.max())).append("\n");
		sb.append("all packets per tick (every type, per player): avg ").append(f(S_PK.avg())).append("  p95 ").append(f(S_PK.pct(0.95))).append("  max ").append(f(S_PK.max())).append("\n");
		sb.append("custom payloads by id (whole run):\n");
		PAY_BY_ID.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(12)
				.forEach(e -> sb.append("  ").append(String.format(Locale.ROOT, "%-34s %8d", e.getKey(), e.getValue()[0])).append("\n"));
		sb.append("packets by class (whole run, top 10):\n");
		PK_BY_CLASS.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(10)
				.forEach(e -> sb.append("  ").append(String.format(Locale.ROOT, "%-44s %8d", e.getKey().getSimpleName(), e.getValue()[0])).append("\n"));

		sb.append("\n== maxi entities (ticked ones; peak = most of that type ticking in one tick) ==\n");
		sb.append(String.format(Locale.ROOT, "%-30s %6s %9s %10s %12s %12s%n", "type", "peak", "avg*", "total ms", "avg us/tick*", "max ms/tick"));
		ENT.values().stream().filter(a -> a.maxi).sorted((a, b) -> Long.compare(b.nanos, a.nanos)).forEach(a -> sb.append(entLine(a)));
		sb.append("(* over the ticks in which the type was present; us/tick = microseconds of tick time per tick of that type)\n");
		sb.append("\ntop entity types by tick time (all, vanilla too):\n");
		sb.append(String.format(Locale.ROOT, "%-30s %6s %9s %10s %12s %12s%n", "type", "peak", "avg*", "total ms", "avg us/tick*", "max ms/tick"));
		ENT.values().stream().sorted((a, b) -> Long.compare(b.nanos, a.nanos)).limit(8).forEach(a -> sb.append(entLine(a)));

		sb.append("\n== worst 10 ticks ==\n");
		int i = 1;
		for (Worst w : WORST) {
			sb.append(String.format(Locale.ROOT, "%2d. tick #%d  %.2f ms  (entities %.2f ms, of which maxi %.2f ms; end callbacks %.2f ms)  particle packets %d, particles %d, maxi payloads %d, packets %d, entities ticked %d%n",
					i++, w.tick(), w.ms(), w.entMs(), w.maxiEntMs(), w.cbMs(), w.partPk(), w.part(), w.pay(), w.pk(), w.entN()));
			sb.append("      maxi entities: ").append(w.maxiEnts()).append("\n");
		}
		int total = 0, maxiTotal = 0;
		for (ServerLevel l : server.getAllLevels()) for (Entity e : l.getAllEntities()) { total++; if (EntityType.getKey(e.getType()).getNamespace().equals(Maxi.ID)) maxiTotal++; }
		sb.append("\nentities loaded at the end: ").append(total).append(" (maxi: ").append(maxiTotal).append(")\n");
		return sb.toString();
	}

	private static String entLine(EntAcc a) {
		double avgCount = a.ticksPresent == 0 ? 0 : a.countSum / (double) a.ticksPresent;
		double usPerTick = a.ticksPresent == 0 ? 0 : a.nanos / 1e3 / a.ticksPresent;
		return String.format(Locale.ROOT, "%-30s %6d %9.1f %10.1f %12.1f %12.3f%n", a.id, a.peak, avgCount, a.nanos / 1e6, usPerTick, a.maxTickNanos / 1e6);
	}
}
