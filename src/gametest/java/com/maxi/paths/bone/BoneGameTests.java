package com.maxi.paths.bone;

import com.maxi.net.Net;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Fabric GameTests of the Bone path (gradlew runGameTest). Same package as Ossuary on purpose: erupt/shatter are package-private.
 * Every test runs in Fabric's empty 8x8x8 structure (FabricGameTest.EMPTY_STRUCTURE): nothing but air, no players.
 * <ul>
 *   <li>every BoneEntity kind without an owner is created, lives, and is gone after its life (server ticks the level);</li>
 *   <li>Ossuary.erupt / shatter run without throwing, over air and over a block, with and without the screen shockwave;</li>
 *   <li>the shockwave payload survives its network codec.</li>
 * </ul>
 */
public class BoneGameTests implements FabricGameTest {
	/** Short life: the entity discards itself on the tick after tickCount passes it. */
	private static final int LIFE = 10;

	/** Spawns one piece without an owner; it must be alive early on and removed well after its life ended. */
	private static void lifecycle(GameTestHelper h, int kind, float size) {
		ServerLevel l = h.getLevel();
		BoneEntity e = BoneEntity.spawn(l, kind, null, h.absoluteVec(new Vec3(4, 1, 4)), size, LIFE);
		h.assertTrue(e.kind() == kind, "kind " + kind + " stored, got " + e.kind());
		h.assertTrue(e.life() == LIFE, "life stored, got " + e.life());
		h.assertTrue(e.ownerId() == -1, "no owner");
		h.runAtTickTime(3, () -> {
			h.assertTrue(e.isAlive() && !e.isRemoved(), "kind " + kind + " still alive after 3 ticks");
			h.assertTrue(e.tickCount >= 1, "kind " + kind + " is being ticked, tickCount " + e.tickCount);
		});
		h.runAtTickTime(LIFE + 8, () -> {
			h.assertTrue(e.isRemoved(), "kind " + kind + " removed after its life (tickCount " + e.tickCount + ")");
			h.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pillarLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.PILLAR, 1f); }

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void prisonLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.PRISON, 1.2f); }

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void wallLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.WALL, 1f); }

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void javelinLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.JAVELIN, 1f); }

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void sentinelLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.SENTINEL, 1f); }

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void circleLivesAndIsRemoved(GameTestHelper h) { lifecycle(h, BoneEntity.CIRCLE, 1f); }

	/** erupt/shatter over air, over a block, quiet and loud, small and heavy: none may throw (no players to hear them). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 40)
	public void eruptAndShatterRunOnEmptyStructure(GameTestHelper h) {
		ServerLevel l = h.getLevel();
		Vec3 at = h.absoluteVec(new Vec3(4, 1, 4));
		float[] sizes = {0.3f, 0.55f, 0.8f, 1f, 1.5f};
		for (float size : sizes) {
			Ossuary.erupt(l, at, size);
			Ossuary.erupt(l, at, size, false);
			Ossuary.erupt(l, at, size, true);
			Ossuary.shatter(l, at, size);
		}
		// over a block the ground crumbs branch runs too
		h.setBlock(new BlockPos(4, 0, 4), Blocks.STONE);
		for (float size : sizes) {
			Ossuary.erupt(l, at, size);
			Ossuary.shatter(l, at, size);
		}
		// the heavy-impact helper itself with nobody around
		Net.shockwave(l, at, 40, 1f);
		h.runAtTickTime(2, h::succeed);
	}

	/** The shockwave payload (world point, strength, reach) encodes and decodes unchanged. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 20)
	public void shockwavePayloadRoundTrips(GameTestHelper h) {
		Net.ShockwaveS2C in = new Net.ShockwaveS2C(12.5, 64.25, -3.75, 0.8f, 40f);
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		Net.ShockwaveS2C.CODEC.encode(buf, in);
		Net.ShockwaveS2C out = Net.ShockwaveS2C.CODEC.decode(buf);
		h.assertTrue(in.equals(out), "payload changed on the wire: " + in + " -> " + out);
		h.assertTrue(buf.readableBytes() == 0, "bytes left over: " + buf.readableBytes());
		h.succeed();
	}
}
