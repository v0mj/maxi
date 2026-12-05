package com.maxi.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Dev only: lets tools drive the running game for filming. Every second it reads maxi_dev.txt in
 * the game folder, runs each line and deletes the file. Lines: "/command" (run as the player with
 * full rights on the integrated server), "walk <ticks>" / "swing" (real input), "camera first|back|front", "cine orbit|side|front|off"
 * (a film camera that circles the scene or watches it from the side, looking at the action).
 */
public final class DevHook {
	private static int clock;
	/** Film camera: 0 off, 1 orbit, 2 side, 3 front. */
	public static int cine;
	public static long cineStart;
	/** When set, the film camera works round this fixed spot instead of following the player. */
	public static net.minecraft.world.phys.Vec3 anchor;
	public static net.minecraft.world.phys.Vec3 cineFwd = new net.minecraft.world.phys.Vec3(0, 0, 1);
	/** Check camera (cine 10): angle round the player's body (0 front, 90 right side) and distance in blocks. */
	public static float shotAngle, shotDist = 8f, shotLook, shotLift;
	private static int savedFov = -1;

	private DevHook() {}

	/** In-game recorder ("rec <name> <seconds>"): every 1/30 s slot gets the finished frame as rec/<name>/<slot>.png (slots the game
	 * missed are left out: tools/film.ps1 fills them with the frame before), then rec/<name>/done. Reads the game's own framebuffer,
	 * so it films while other windows cover the game. */
	private static Path recDir;
	private static long recStart, recEnd;
	private static int recLast = -1;
	private static final java.util.concurrent.atomic.AtomicInteger REC_PENDING = new java.util.concurrent.atomic.AtomicInteger();

	/** Called with each finished frame (DevRecordMixin, just before the window shows it). */
	public static void frame(Minecraft mc) {
		if (recDir == null) return;
		long now = System.currentTimeMillis();
		if (now >= recEnd) {
			Path dir = recDir;
			recDir = null;
			net.minecraft.Util.ioPool().execute(() -> {
				try {
					for (int i = 0; i < 200 && REC_PENDING.get() > 0; i++) Thread.sleep(50);
					Files.writeString(dir.resolve("done"), "ok");
				} catch (Exception ignored) {}
			});
			return;
		}
		int slot = (int) ((now - recStart) * 30 / 1000);
		if (slot <= recLast) return;
		recLast = slot;
		com.mojang.blaze3d.platform.NativeImage img = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget());
		Path out = recDir.resolve(String.format("%05d.png", slot));
		REC_PENDING.incrementAndGet();
		net.minecraft.Util.ioPool().execute(() -> {
			try { img.writeToFile(out); } catch (Exception ignored) {} finally { img.close(); REC_PENDING.decrementAndGet(); }
		});
	}

	/** Pending in-game screenshots ("snap <name> <ticks>"). */
	private static final List<Snap> SNAPS = new java.util.ArrayList<>();
	private static final class Snap { final String name; int ticks; Snap(String n, int t) { name = n; ticks = t; } }

	/** Ticks the forward key is still held for ("walk <ticks>"). */
	private static int walkTicks;

	static void tick(Minecraft mc) {
		if (!FabricLoader.getInstance().isDevelopmentEnvironment()) return;
		if (walkTicks > 0 && --walkTicks == 0) mc.options.keyUp.setDown(false);
		// a fixed film spot does not outlive the player's life: the next one starts elsewhere, and the camera would look at an empty place
		if (anchor != null && (mc.player == null || mc.player.isDeadOrDying())) anchor = null;
		// "snap <name> <ticks>": an in-game screenshot (screenshots/<name>.png) that many ticks later, read from the game's own
		// framebuffer, so it works while other windows cover the game and never captures them
		for (var it = SNAPS.iterator(); it.hasNext(); ) {
			var s = it.next();
			if (--s.ticks > 0) continue;
			it.remove();
			net.minecraft.client.Screenshot.grab(mc.gameDirectory, s.name + ".png", mc.getMainRenderTarget(), msg -> {});
		}
		if (++clock % 20 != 0) return;
		mc.options.pauseOnLostFocus = false;
		Path f = mc.gameDirectory.toPath().resolve("maxi_dev.txt");
		if (!Files.exists(f)) return;
		List<String> lines;
		try { lines = Files.readAllLines(f); Files.delete(f); } catch (Exception e) { return; }
		var server = mc.getSingleplayerServer();
		for (String line : lines) {
			line = line.trim();
			if (line.startsWith("/") && server == null && mc.player != null) {
				// on a dedicated server (two-client tests): send it as a chat command (the dev players are operators there)
				mc.player.connection.sendCommand(line.substring(1));
			} else if (line.startsWith("rec ")) {
				String[] a = line.substring(4).trim().split("\\s+");
				try {
					Path dir = mc.gameDirectory.toPath().resolve("rec").resolve(a[0]);
					if (Files.exists(dir)) try (var s = Files.list(dir)) { for (Path x : s.toList()) Files.deleteIfExists(x); }
					Files.createDirectories(dir);
					recStart = System.currentTimeMillis();
					recEnd = recStart + (long) (Double.parseDouble(a.length > 1 ? a[1] : "5") * 1000);
					recLast = -1;
					recDir = dir;
				} catch (Exception ignored) {}
			} else if (line.startsWith("snap ")) {
				String[] a = line.substring(5).trim().split("\\s+");
				int t = 1;
				try { if (a.length > 1) t = Math.max(1, Integer.parseInt(a[1])); } catch (NumberFormatException ignored) {}
				SNAPS.add(new Snap(a[0], t));
			} else if (line.equals("respawn") && mc.player != null) {
				if (!mc.player.isAlive()) { mc.player.respawn(); mc.setScreen(null); }
			} else if (line.startsWith("walk ")) {
				// real input for tests: holds the forward key for that many ticks
				try { walkTicks = Integer.parseInt(line.substring(5).trim()); } catch (NumberFormatException e) { continue; }
				mc.options.keyUp.setDown(true);
			} else if (line.equals("swing")) {
				// real input for tests: one press of the attack key
				net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
			} else if (line.startsWith("title ")) {
				// names the window, so the test tools can film each client apart
				mc.getWindow().setTitle(line.substring(6));
			} else if (line.startsWith("/") && server != null && mc.player != null) {
				String cmd = line.substring(1);
				var uuid = mc.player.getUUID();
				server.execute(() -> {
					var sp = server.getPlayerList().getPlayer(uuid);
					if (sp != null) server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), cmd);
				});
			} else if (line.equals("cine anchor") && mc.player != null) {
				anchor = mc.player.position();
				float yaw = mc.player.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
				cineFwd = new net.minecraft.world.phys.Vec3(-net.minecraft.util.Mth.sin(yaw), 0, net.minecraft.util.Mth.cos(yaw));
			} else if (line.equals("cine unanchor")) {
				anchor = null;
			} else if (line.startsWith("cine ") && mc.player != null) {
				String m = line.substring(5);
				cine = switch (m) { case "orbit" -> 1; case "side" -> 2; case "front" -> 3; case "close" -> 4; case "high" -> 5; case "low" -> 6; case "mid" -> 7; case "top" -> 8; case "profile" -> 9; default -> 0; };
				cineStart = mc.level.getGameTime();
				if (anchor == null) {
					float yaw = mc.player.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
					cineFwd = new net.minecraft.world.phys.Vec3(-net.minecraft.util.Mth.sin(yaw), 0, net.minecraft.util.Mth.cos(yaw));
				}
				if (cine != 0) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			} else if (line.startsWith("shot ") && mc.player != null) {
				// check camera (tools/check.ps1): "shot <angle> <distance> [look up] [camera up]", angle round the body (0 front, 90 right side,
				// 180 back); the optional heights (blocks) raise the point looked at and the camera, for effects high above
				String[] a = line.substring(5).trim().split("\\s+");
				try {
					shotAngle = Float.parseFloat(a[0]); shotDist = a.length > 1 ? Float.parseFloat(a[1]) : 8f;
					shotLook = a.length > 2 ? Float.parseFloat(a[2]) : 0; shotLift = a.length > 3 ? Float.parseFloat(a[3]) : 0;
				} catch (NumberFormatException e) { continue; }
				cine = 10;
				cineStart = mc.level.getGameTime();
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			} else if (line.startsWith("fov ")) {
				// narrow field of view for check stills; "fov reset" gives the player's own back
				String v = line.substring(4).trim();
				if (v.equals("reset")) { if (savedFov >= 0) { mc.options.fov().set(savedFov); savedFov = -1; } }
				else try {
					if (savedFov < 0) savedFov = mc.options.fov().get();
					mc.options.fov().set(Math.max(30, Math.min(110, Integer.parseInt(v))));
				} catch (NumberFormatException ignored) {}
			} else if (line.equals("resume")) {
				// closes the pause menu, so dev commands that need the world running can follow
				if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
			} else if (line.startsWith("wave") && mc.player != null) {
				// "wave [strength]": a bone shockwave at the player's feet, for checking the post pass on a still scene
				float st = 1f;
				try { if (line.length() > 5) st = Float.parseFloat(line.substring(5).trim()); } catch (NumberFormatException ignored) {}
				com.maxi.client.fx.ShockwaveClient.onWave(new com.maxi.net.Net.ShockwaveS2C(mc.player.getX(), mc.player.getY(), mc.player.getZ(), st, 24f));
			} else if (line.equals("reload")) {
				mc.reloadResourcePacks();
			} else if (line.startsWith("screen ") && mc.player != null) {
				// "screen handbook|tree|advancements|close": opens a screen for a still
				switch (line.substring(7).trim()) {
					case "handbook" -> com.maxi.client.gui.HandbookScreen.open();
					case "tree" -> mc.setScreen(new com.maxi.client.gui.SkillTreeScreen());
					case "advancements" -> mc.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(mc.player.connection.getAdvancements()));
					default -> mc.setScreen(null);
				}
			} else if (line.equals("hud off") || line.equals("hud on")) {
				mc.options.hideGui = line.equals("hud off");
			} else if (line.startsWith("camera ")) {
				mc.options.setCameraType(switch (line.substring(7)) {
					case "back" -> CameraType.THIRD_PERSON_BACK;
					case "front" -> CameraType.THIRD_PERSON_FRONT;
					default -> CameraType.FIRST_PERSON;
				});
			}
		}
	}
}
