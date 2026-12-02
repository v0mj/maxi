package com.maxi.client.perf;

import com.maxi.Maxi;
import com.maxi.perf.Perf;
import com.maxi.perf.Series;
import foundry.veil.api.client.render.VeilRenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client half of the dev profiler (docs/perf.md). Switched on and off by the server's PerfS2C (/maxi perf start|stop).
 * While on it records, per frame: frame time (gap between two world renders); per client tick: tick time, vanilla particles,
 * Quasar particles and emitters, Veil lights, entities; and the CPU time of the Maxi render/tick sections that call
 * begin()/end() (GPU time is not measured). On stop it writes run/perf/&lt;stamp&gt;-client.txt.
 * Off, begin() returns 0 and end() returns at once: one static boolean read.
 */
public final class ClientPerf {
	private ClientPerf() {}

	public static volatile boolean active;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Perf.PerfS2C.TYPE, (p, ctx) -> { if (p.on()) start(p.stamp()); else stop(); });
		ClientTickEvents.START_CLIENT_TICK.register(mc -> { if (active) tickStart = System.nanoTime(); });
		ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (active) sampleTick(mc); });
		WorldRenderEvents.START.register(ctx -> { if (active) frame(); });
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { if (active) stop(); });
	}

	// ------------------------------------------------------------------ sections

	/** Start of a timed section: 0 (and no cost) while the profiler is off. */
	public static long begin() { return active ? System.nanoTime() : 0L; }

	/** End of a render section (summed per frame). */
	public static void end(String key, long t0) {
		if (t0 == 0 || !active) return;
		Sec s = SECTIONS.computeIfAbsent(key, k -> new Sec(false));
		long d = System.nanoTime() - t0;
		s.total += d;
		s.calls++;
		s.frameNanos += d;
	}

	/** End of a client tick section (each call counts on its own). */
	public static void endTick(String key, long t0) {
		if (t0 == 0 || !active) return;
		Sec s = SECTIONS.computeIfAbsent(key, k -> new Sec(true));
		long d = System.nanoTime() - t0;
		s.total += d;
		s.calls++;
		if (d > s.maxNanos) s.maxNanos = d;
	}

	private static final class Sec {
		final boolean tickKind;
		long total, calls, frameNanos, maxNanos;
		int framesWithCalls;
		Sec(boolean tickKind) { this.tickKind = tickKind; }
	}

	private static final Map<String, Sec> SECTIONS = new LinkedHashMap<>();

	// ------------------------------------------------------------------ state

	private static String stamp;
	private static long startNanos, startMillis, lastFrame, tickStart, gcCount0, gcTime0;
	private static final Series FRAME = new Series(), TICK = new Series(), PART = new Series(), QUASAR = new Series(), EMITTERS = new Series(),
			LIGHTS = new Series(), LIGHTS_VIS = new Series(), ENTS = new Series(), MAXI_ENTS = new Series();
	private static int ticks;
	private static final Map<EntityType<?>, String> NAMES = new HashMap<>();
	private static final Map<String, int[]> PEAK = new HashMap<>(), CUR = new HashMap<>();

	private record Worst(float ms, float at, int part, int quasar, int emitters, int lights, int ents, String maxi) {}
	private static final List<Worst> WORST = new ArrayList<>();
	private static int curPart, curQuasar, curEmitters, curLights, curEnts;

	private static void start(String st) {
		if (active) return;
		stamp = st;
		FRAME.clear(); TICK.clear(); PART.clear(); QUASAR.clear(); EMITTERS.clear(); LIGHTS.clear(); LIGHTS_VIS.clear(); ENTS.clear(); MAXI_ENTS.clear();
		SECTIONS.clear(); PEAK.clear(); CUR.clear(); WORST.clear();
		ticks = 0;
		lastFrame = 0;
		tickStart = 0;
		curPart = curQuasar = curEmitters = curLights = curEnts = 0;
		startNanos = System.nanoTime();
		startMillis = System.currentTimeMillis();
		long[] gc = gc();
		gcCount0 = gc[0];
		gcTime0 = gc[1];
		active = true;
	}

	private static void frame() {
		long now = System.nanoTime();
		if (lastFrame != 0) {
			float ms = (now - lastFrame) / 1e6f;
			FRAME.add(ms);
			for (Sec s : SECTIONS.values()) {
				if (s.tickKind || s.frameNanos == 0) continue;
				s.framesWithCalls++;
				if (s.frameNanos > s.maxNanos) s.maxNanos = s.frameNanos;
				s.frameNanos = 0;
			}
			if (WORST.size() < 10 || ms > WORST.get(WORST.size() - 1).ms()) {
				WORST.add(new Worst(ms, (now - startNanos) / 1e9f, curPart, curQuasar, curEmitters, curLights, curEnts, curMaxiString()));
				WORST.sort(Comparator.comparingDouble(Worst::ms).reversed());
				while (WORST.size() > 10) WORST.remove(WORST.size() - 1);
			}
		}
		lastFrame = now;
	}

	private static void sampleTick(Minecraft mc) {
		if (tickStart != 0) TICK.add((System.nanoTime() - tickStart) / 1e6f);
		tickStart = 0;
		if (mc.level == null) return;
		ticks++;
		try { curPart = Integer.parseInt(mc.particleEngine.countParticles()); } catch (RuntimeException e) { curPart = -1; }
		curQuasar = curEmitters = curLights = 0;
		int visible = 0;
		try {
			var r = VeilRenderSystem.renderer();
			var pm = r.getParticleManager();
			curQuasar = pm.getParticleCount();
			curEmitters = pm.getEmitterCount();
			for (var lr : r.getLightRenderer().getRenderers().values()) { curLights += lr.getLights().size(); visible += lr.getVisibleLights(); }
		} catch (RuntimeException | LinkageError e) { curQuasar = -1; }
		curEnts = mc.level.getEntityCount();
		for (int[] c : CUR.values()) c[0] = 0;
		int maxi = 0;
		for (Entity e : mc.level.entitiesForRendering()) {
			String n = NAMES.computeIfAbsent(e.getType(), t -> EntityType.getKey(t).toString());
			if (!n.startsWith("maxi:")) continue;
			maxi++;
			CUR.computeIfAbsent(n, k -> new int[1])[0]++;
		}
		for (var en : CUR.entrySet()) PEAK.computeIfAbsent(en.getKey(), k -> new int[1])[0] = Math.max(PEAK.get(en.getKey())[0], en.getValue()[0]);
		PART.add(curPart);
		QUASAR.add(curQuasar);
		EMITTERS.add(curEmitters);
		LIGHTS.add(curLights);
		LIGHTS_VIS.add(visible);
		ENTS.add(curEnts);
		MAXI_ENTS.add(maxi);
	}

	private static String curMaxiString() {
		StringBuilder sb = new StringBuilder();
		for (var en : CUR.entrySet()) if (en.getValue()[0] > 0) sb.append(sb.length() > 0 ? ", " : "").append(en.getKey().substring(5)).append(" x").append(en.getValue()[0]);
		return sb.length() == 0 ? "-" : sb.toString();
	}

	private static long[] gc() {
		long c = 0, t = 0;
		for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
			if (b.getCollectionCount() > 0) c += b.getCollectionCount();
			if (b.getCollectionTime() > 0) t += b.getCollectionTime();
		}
		return new long[]{c, t};
	}

	private static void stop() {
		if (!active) return;
		active = false;
		Path f = Perf.dir().resolve(stamp + "-client.txt");
		try {
			Files.createDirectories(Perf.dir());
			Files.writeString(f, report(), StandardCharsets.UTF_8);
			Maxi.LOG.info("perf client report: {}", f.toAbsolutePath());
		} catch (IOException e) {
			Maxi.LOG.error("perf client report not written", e);
		}
	}

	// ------------------------------------------------------------------ report

	private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

	private static String stat(Series s) { return "avg " + f(s.avg()) + "  p95 " + f(s.pct(0.95)) + "  max " + f(s.max()); }

	private static String report() {
		StringBuilder sb = new StringBuilder(4096);
		var mc = Minecraft.getInstance();
		double secs = (System.nanoTime() - startNanos) / 1e9;
		long[] gc = gc();
		Runtime rt = Runtime.getRuntime();
		sb.append("Maxi perf report (client)\n");
		sb.append("stamp: ").append(stamp).append("\n");
		sb.append("mod version: ").append(FabricLoader.getInstance().getModContainer(Maxi.ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?")).append("\n");
		sb.append("started: ").append(java.time.Instant.ofEpochMilli(startMillis)).append("\n");
		sb.append("duration: ").append(f(secs)).append(" s, ").append(FRAME.size()).append(" frames, ").append(ticks).append(" client ticks\n");
		sb.append("settings: render distance ").append(mc.options.renderDistance().get()).append(", particles ").append(mc.options.particles().get())
				.append(", max fps ").append(mc.options.framerateLimit().get()).append(", vsync ").append(mc.options.enableVsync().get())
				.append(", window ").append(mc.getWindow().getWidth()).append("x").append(mc.getWindow().getHeight()).append("\n");
		sb.append("JVM: GC runs ").append(gc[0] - gcCount0).append(", GC time ").append(gc[1] - gcTime0).append(" ms, heap used ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append(" MB of ").append(rt.maxMemory() >> 20).append(" MB\n");
		sb.append("note: in singleplayer the server tick shares the game thread: the client frame includes server tick work (see the server report)\n\n");

		sb.append("== frame time (ms, gap between two world renders; vsync/fps limit waits are in it) ==\n");
		sb.append("frame:         ").append(FRAME.line("ms")).append("\n");
		float avg = FRAME.avg();
		sb.append("avg fps:       ").append(f(avg <= 0 ? 0 : 1000 / avg)).append("   (1% low frame: ").append(f(FRAME.pct(0.99))).append(" ms = ").append(f(FRAME.pct(0.99) <= 0 ? 0 : 1000 / FRAME.pct(0.99))).append(" fps)\n");
		sb.append("frames > 33 ms: ").append(FRAME.countAbove(33.4f)).append("   > 50 ms: ").append(FRAME.countAbove(50)).append("   > 100 ms: ").append(FRAME.countAbove(100)).append("   of ").append(FRAME.size()).append("\n");
		sb.append("client tick:   ").append(TICK.line("ms")).append("   (START_CLIENT_TICK to END_CLIENT_TICK callbacks, all mods)\n\n");

		sb.append("== load (sampled once per client tick) ==\n");
		sb.append("vanilla ParticleEngine particles (incl. maxi MaxiParticle): ").append(stat(PART)).append("\n");
		sb.append("Quasar particles (Veil):  ").append(stat(QUASAR)).append("   (Veil caps it at 10000)\n");
		sb.append("Quasar emitters:          ").append(stat(EMITTERS)).append("\n");
		sb.append("Veil lights (all):        ").append(stat(LIGHTS)).append("\n");
		sb.append("Veil lights (visible):    ").append(stat(LIGHTS_VIS)).append("\n");
		sb.append("entities (client level):  ").append(stat(ENTS)).append("\n");
		sb.append("maxi entities rendered:   ").append(stat(MAXI_ENTS)).append("\n");
		sb.append("peak maxi entities per type: ");
		PEAK.entrySet().stream().sorted((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0])).forEach(e -> sb.append(e.getKey().substring(5)).append(" x").append(e.getValue()[0]).append("  "));
		sb.append("\n\n");

		sb.append("== maxi sections (CPU time only; render sections are summed per frame, tick sections per call) ==\n");
		sb.append(String.format(Locale.ROOT, "%-34s %-6s %10s %10s %14s %12s %10s%n", "section", "kind", "total ms", "calls", "avg ms/frame*", "max ms", "frames"));
		for (var en : SECTIONS.entrySet()) {
			Sec s = en.getValue();
			double totalMs = s.total / 1e6;
			String perFrame = s.tickKind ? f(ticks == 0 ? 0 : totalMs / ticks) + "/tick" : f(FRAME.size() == 0 ? 0 : totalMs / FRAME.size());
			sb.append(String.format(Locale.ROOT, "%-34s %-6s %10.2f %10d %14s %12.3f %10d%n", en.getKey(), s.tickKind ? "tick" : "render", totalMs, s.calls, perFrame, s.maxNanos / 1e6, s.tickKind ? ticks : s.framesWithCalls));
		}
		sb.append("(* over all frames; \"max ms\" = worst single frame (render) or worst single call (tick); GPU time is not in here)\n\n");

		sb.append("== worst 10 frames ==\n");
		int i = 1;
		for (Worst w : WORST) {
			sb.append(String.format(Locale.ROOT, "%2d. %.2f ms at +%.1f s   particles %d, quasar %d (emitters %d), lights %d, entities %d%n", i++, w.ms(), w.at(), w.part(), w.quasar(), w.emitters(), w.lights(), w.ents()));
			sb.append("      maxi entities: ").append(w.maxi()).append("\n");
		}
		return sb.toString();
	}
}
