package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL20C;

/**
 * What one draw of the chrome shader ({@code maxi:mirror/chrome}) needs beyond its geometry: how liquid the metal is, how far it
 * has formed (the front that rises out of / sinks into its base) and the holes of the mastery body. The sky it reflects is read
 * from the level at upload time (biome, time of day, weather).
 * <p>
 * Use it through {@link ChromeBuffers#open(ChromeState)}: the draw happens when the scope closes, and the state is current
 * exactly then. A draw without a state (a deferred chrome type, {@link MirrorMaterials#chrome}) uses {@link #DEFAULT}.
 * <p>
 * How the shader reads it (uniforms, all per draw):
 * <pre>
 *   vec4 ChromeState   x liquid 0..1, y form 0..1, z form base y (camera relative), w form height in blocks (&lt;= 0: no front)
 *   vec4 ChromeSky     rgb sky colour overhead, w day factor
 *   vec3 ChromeCam     camera position mod 64
 *   vec4 ChromeHoleA[16]  xyz hole centre (camera relative world space, the space vertices arrive in), w radius
 *   vec4 ChromeHoleB[16]  x closing 0..1 (rim brightens as it closes)
 *   int  ChromeHoleCount
 * </pre>
 */
public final class ChromeState {
	public static final int MAX_HOLES = 16;
	/** Calm chrome with a little ripple, whole, no holes. */
	public static final ChromeState DEFAULT = new ChromeState().liquid(0.3f);

	/** The state of the scope that is open (null: DEFAULT). Read by the render type's setup while it draws. */
	static ChromeState current;

	private float liquid = 0.3f, form = 1f, height;
	private double baseY;
	private final float[] holeA = new float[MAX_HOLES * 4], holeB = new float[MAX_HOLES * 4];
	private int holes;

	/** 0 = a hard blade (no ripple), 1 = flowing metal. */
	public ChromeState liquid(float v) { liquid = Mth.clamp(v, 0f, 1.5f); return this; }

	/**
	 * The form front: amount 0 = nothing, 1 = whole. The metal is cut away above a rippling front that climbs from baseY (world y of
	 * the feet / the puddle) over height blocks, with a bright cyan edge. Pass amount 1 (or height 0) for no front.
	 */
	public ChromeState form(float amount, double worldBaseY, float heightBlocks) {
		form = Mth.clamp(amount, 0f, 1f);
		height = heightBlocks;
		baseY = worldBaseY - Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y;
		return this;
	}

	/**
	 * Adds a hole (mastery): a sphere in the space of the pose stack as it is now (push to the bone, then call this). radius is in that
	 * space's units; closing 0..1 brightens the rim as the hole flows shut. Ignored past 16 holes.
	 */
	public ChromeState hole(PoseStack ps, double lx, double ly, double lz, float radius, float closing) {
		if (holes >= MAX_HOLES) return this;
		var pose = ps.last().pose();
		Vector3f c = pose.transformPosition(new Vector3f((float) lx, (float) ly, (float) lz));
		float scale = pose.transformDirection(new Vector3f(1, 0, 0)).length();
		put(c.x, c.y, c.z, radius * scale, closing);
		return this;
	}

	/** Adds a hole at a world position. */
	public ChromeState holeWorld(Vec3 world, float radius, float closing) {
		if (holes >= MAX_HOLES) return this;
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		put((float) (world.x - cam.x), (float) (world.y - cam.y), (float) (world.z - cam.z), radius, closing);
		return this;
	}

	private void put(float x, float y, float z, float radius, float closing) {
		int i = holes++ * 4;
		holeA[i] = x; holeA[i + 1] = y; holeA[i + 2] = z; holeA[i + 3] = radius;
		holeB[i] = Mth.clamp(closing, 0f, 1f);
	}

	public ChromeState clearHoles() { holes = 0; return this; }
	public int holes() { return holes; }

	// ---------------------------------------------------------------- upload

	private static int lastProgram = -1;
	private static int locState, locSky, locCam, locA, locB, locCount;

	/** Called by the chrome render type while it sets up a draw. */
	static void upload(ShaderProgram sp) {
		ChromeState s = current != null ? current : DEFAULT;
		int prog = sp.getProgram();
		sp.bind();
		if (prog != lastProgram) {
			lastProgram = prog;
			locState = GL20C.glGetUniformLocation(prog, "ChromeState");
			locSky = GL20C.glGetUniformLocation(prog, "ChromeSky");
			locCam = GL20C.glGetUniformLocation(prog, "ChromeCam");
			locA = GL20C.glGetUniformLocation(prog, "ChromeHoleA");
			locB = GL20C.glGetUniformLocation(prog, "ChromeHoleB");
			locCount = GL20C.glGetUniformLocation(prog, "ChromeHoleCount");
		}
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		if (locState >= 0) GL20C.glUniform4f(locState, s.liquid, s.form, (float) s.baseY, s.height);
		if (locSky >= 0) { float[] sky = sky(mc.level, cam); GL20C.glUniform4f(locSky, sky[0], sky[1], sky[2], sky[3]); }
		if (locCam >= 0) GL20C.glUniform3f(locCam, (float) (cam.x - Math.floor(cam.x / 64.0) * 64.0), (float) (cam.y - Math.floor(cam.y / 64.0) * 64.0), (float) (cam.z - Math.floor(cam.z / 64.0) * 64.0));
		if (locCount >= 0) GL20C.glUniform1i(locCount, s.holes);
		if (s.holes > 0) {
			if (locA >= 0) GL20C.glUniform4fv(locA, s.holeA);
			if (locB >= 0) GL20C.glUniform4fv(locB, s.holeB);
		}
	}

	// ---------------------------------------------------------------- the sky it reflects

	private static long skyTime = Long.MIN_VALUE;
	private static final float[] SKY = {0.47f, 0.65f, 1f, 1f};

	/** rgb: the sky colour overhead (biome, weather), a: how much daylight there is (1 day .. 0 night). Recomputed once per tick. */
	private static float[] sky(ClientLevel level, Vec3 cam) {
		if (level == null) return SKY;
		long now = level.getGameTime();
		if (now == skyTime) return SKY;
		skyTime = now;
		if (level.dimensionType().hasSkyLight()) {
			float tod = level.getTimeOfDay(1f);
			float dark = Mth.clamp(1f - (Mth.cos(tod * Mth.TWO_PI) * 2f + 0.2f), 0f, 1f);
			float day = (1f - dark) * (1f - level.getRainLevel(1f) * 5f / 16f) * (1f - level.getThunderLevel(1f) * 5f / 16f);
			Vec3 c = level.getSkyColor(cam, 1f);
			SKY[0] = (float) c.x; SKY[1] = (float) c.y; SKY[2] = (float) c.z; SKY[3] = Mth.clamp(day, 0f, 1f);
		} else {
			// nether, end: no sky to reflect, a dim cold haze instead
			SKY[0] = 0.25f; SKY[1] = 0.28f; SKY[2] = 0.34f; SKY[3] = 0.45f;
		}
		return SKY;
	}
}
