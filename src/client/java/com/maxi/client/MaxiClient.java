package com.maxi.client;

import com.maxi.client.fx.MaxiParticle;
import com.maxi.client.gui.SkillHud;
import com.maxi.client.gui.SkillTreeScreen;
import com.maxi.client.render.BlockFxRenderers;
import com.maxi.client.render.BossRenderers;
import com.maxi.client.render.CorpseRenderer;
import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class MaxiClient implements ClientModInitializer {
	public static KeyMapping TREE, TOGGLE, MINIONS, CHARGE, PICK;
	private static boolean charging;
	/** A bone throw is being drawn back (attack key held); let go sends the throw. */
	private static boolean boneThrow;
	private static boolean jumpWasDown;
	/** Ticks the player has been off the ground: the press that lifts off is the normal jump, not a Luftsprung. */
	private static int airTicks;
	/** Luftsprünge used since the ground, as the client counts them (to predict the leap; the server's count decides). */
	private static int airJumps;

	@Override
	public void onInitializeClient() {
		com.maxi.client.anim.PlayerCasting.init();
		com.maxi.client.anim.WeaponSwing.init();
		com.maxi.client.fx.HolyFxClient.init();
		com.maxi.client.fx.NatureFxClient.init();
		com.maxi.client.fx.BloodFxClient.init();
		com.maxi.client.fx.TimeFxClient.init();
		com.maxi.client.fx.ShockwaveClient.init();
		com.maxi.client.fx.TimeStopClient.init();
		com.maxi.client.fx.TimeZonesClient.init();
		com.maxi.client.fx.BoneTrailClient.init();
		com.maxi.client.fx.MirrorParryClient.init();
		com.maxi.client.fx.BombFxClient.init(); // Zuendung: bomb flash, fire, smoke, shake
		com.maxi.client.fx.BombMarksClient.init(); // Zuendung Task 2: the owner's mark sigils, the bomb entities' renderers
		com.maxi.client.fate.BombLoopClient.init(); // Zuendung Task 3: Zeitschleife's clock and grey flash
		com.maxi.client.perf.ClientPerf.init();
		TREE = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.maxi.tree", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.maxi"));
		TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.maxi.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.maxi"));
		CHARGE = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.maxi.charge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.maxi"));
		MINIONS = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.maxi.minions", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.maxi"));
		// held with the mouse wheel: picks a skill (and turns skill mode on, so right-click casts it); InventoryMixin
		PICK = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.maxi.pick", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.maxi"));

		ClientPlayNetworking.registerGlobalReceiver(Net.SyncS2C.TYPE, (p, c) -> ClientMagic.onSync(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.ChargeFxS2C.TYPE, (p, c) -> ClientMagic.onChargeFx(p));
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(com.maxi.client.render.ChargeAura::render);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(com.maxi.client.render.ScytheTrail::renderWorld);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(com.maxi.client.render.MirrorBloomRenderer::render);
		// first person: the weapon of your blow, swung by the player rig (the body itself is not drawn)
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			var mc = Minecraft.getInstance();
			var p = mc.player;
			if (p == null || !mc.options.getCameraType().isFirstPerson() || !com.maxi.client.anim.WeaponSwing.owns(p.getId())
					|| !com.maxi.client.anim.PlayerRig.active(p.getId()) || ctx.matrixStack() == null || ctx.consumers() == null) return;
			float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
			var cam = ctx.camera().getPosition();
			var at = p.getPosition(pt);
			var ps = ctx.matrixStack();
			ps.pushPose();
			ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			int light = mc.getEntityRenderDispatcher().getPackedLightCoords(p, pt);
			com.maxi.client.render.PlayerRigRenderer.render(p, pt, ps, ctx.consumers(), light, true);
			ps.popPose();
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.ConfigS2C.TYPE, (p, c) -> com.maxi.Config.apply(p.json()));
		com.maxi.item.PathGrimoireItem.clientData = () -> ClientMagic.DATA;
		ClientPlayNetworking.registerGlobalReceiver(Net.PoseS2C.TYPE, (p, c) -> ClientMagic.onPose(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.ShakeS2C.TYPE, (p, c) -> ClientMagic.onShake(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.ScytheHitS2C.TYPE, (p, c) -> com.maxi.client.anim.WeaponSwing.onHit(p.entity()));
		ClientPlayNetworking.registerGlobalReceiver(Net.CutsceneS2C.TYPE, (p, c) -> Cutscene.start(new net.minecraft.world.phys.Vec3(p.x(), p.y(), p.z()), p.ticks()));
		ClientPlayNetworking.registerGlobalReceiver(Net.BeamS2C.TYPE, (p, c) -> ClientMagic.onBeam(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.ShockwaveS2C.TYPE, (p, c) -> com.maxi.client.fx.ShockwaveClient.onWave(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.RipS2C.TYPE, (p, c) -> com.maxi.client.fx.RipClient.onJoints(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.RippedS2C.TYPE, (p, c) -> com.maxi.client.gui.RipOverlay.start(p.ticks()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			ClientMagic.DATA.resetPaths();
			ClientMagic.DATA.secondHeart = false;
			com.maxi.Config.reset();
		});

		ParticleFactoryRegistry pf = ParticleFactoryRegistry.getInstance();
		pf.register(ModParticles.GLOW, MaxiParticle.Provider::new);
		pf.register(ModParticles.SPARK, MaxiParticle.Provider::new);
		pf.register(ModParticles.SOUL, MaxiParticle.Provider::new);
		pf.register(ModParticles.BLOOD, MaxiParticle.Provider::new);
		pf.register(ModParticles.FLASH, MaxiParticle.Provider::new);
		pf.register(ModParticles.BONE_SHARD, com.maxi.client.fx.BoneParticle.Shard::new);
		pf.register(ModParticles.SPECTRAL, com.maxi.client.fx.BoneParticle.Mote::new);
		// the Time path's own particles are timeless: they keep moving inside a stopped dome (TimeZonesClient)
		pf.register(ModParticles.TIME_SHARD, sprites -> com.maxi.client.fx.TimeZonesClient.timeless(new com.maxi.client.fx.BoneParticle.Shard(sprites)));
		pf.register(ModParticles.TIME_CRACKLE, sprites -> com.maxi.client.fx.TimeZonesClient.timeless(new com.maxi.client.fx.BoneParticle.Mote(sprites)));
		pf.register(ModParticles.MERCURY_DROP, new com.maxi.client.fx.MercuryParticle.DropProvider());
		pf.register(ModParticles.MERCURY_SPLASH, new com.maxi.client.fx.MercuryParticle.SplashProvider());
		// Life: leaves and petals drift down; pollen rises like a spectral mote, splinters fly like bone shards
		pf.register(ModParticles.LIFE_LEAF, com.maxi.client.fx.LifeParticle.Leaf::new);
		pf.register(ModParticles.LIFE_PETAL, com.maxi.client.fx.LifeParticle.Petal::new);
		pf.register(ModParticles.LIFE_POLLEN, com.maxi.client.fx.BoneParticle.Mote::new);
		pf.register(ModParticles.LIFE_SPLINTER, com.maxi.client.fx.BoneParticle.Shard::new);
		// Wind: curling air threads, leaves in the wind, swelling puffs, flat rings (WindParticle)
		pf.register(ModParticles.WIND_WISP, com.maxi.client.fx.WindParticle.Wisp::new);
		pf.register(ModParticles.WIND_LEAF, com.maxi.client.fx.WindParticle.Leaf::new);
		pf.register(ModParticles.WIND_PUFF, com.maxi.client.fx.WindParticle.Puff::new);
		pf.register(ModParticles.WIND_RING, com.maxi.client.fx.WindParticle.Ring::new);
		pf.register(ModParticles.BOMB_MARK, com.maxi.client.fx.BombMarksClient::sprites);

		com.maxi.client.render.FxModels.register();
		EntityRendererRegistry.register(ModEntities.FLYING_BLOCK, BlockFxRenderers.Flying::new);
		EntityRendererRegistry.register(ModEntities.FX_BLOCK, BlockFxRenderers.Fx::new);
		EntityRendererRegistry.register(ModEntities.METEOR, BlockFxRenderers.Meteor::new);
		EntityRendererRegistry.register(ModEntities.SPELL, com.maxi.client.render.SpellRenderers.Projectile::new);
		EntityRendererRegistry.register(ModEntities.TETHER, com.maxi.client.render.SpellRenderers.Tether::new);
		EntityRendererRegistry.register(ModEntities.CORPSE, CorpseRenderer::new);
		EntityRendererRegistry.register(ModEntities.CAGE, com.maxi.client.render.CageRenderer::new);
		EntityRendererRegistry.register(ModEntities.GROVE, com.maxi.client.render.GroveRenderer::new);
		EntityRendererRegistry.register(ModEntities.NIGHT, com.maxi.client.render.NightRenderer::new);
		EntityRendererRegistry.register(ModEntities.TIME_FX, com.maxi.client.render.TimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.WIND_FX, com.maxi.client.render.WindRenderer::new);
		com.maxi.client.fx.WindBodyClient.init(); // Wind Task 4: Windgeist renderer, Sturmgestalt's wind body layer
		EntityRendererRegistry.register(ModEntities.HOLY, com.maxi.client.render.HolyRenderer::new);
		EntityRendererRegistry.register(ModEntities.BONE, com.maxi.client.render.BoneRenderer::new);
		EntityRendererRegistry.register(ModEntities.SKELETON_RIP, com.maxi.client.render.SkeletonRipRenderer::new);
		EntityRendererRegistry.register(ModEntities.MIRROR_DOUBLE, com.maxi.client.render.MirrorDoubleRenderer::new);
		EntityRendererRegistry.register(ModEntities.MIRROR_SHOW, com.maxi.client.render.MirrorShowRenderer::new);
		EntityRendererRegistry.register(ModEntities.BONE_OVERGROWTH, com.maxi.client.render.OvergrowthRenderer.Marker::new);
		EntityRendererRegistry.register(ModEntities.VIAL, com.maxi.client.render.VialRenderer::new);
		EntityRendererRegistry.register(ModEntities.MIRROR_DISC, com.maxi.client.render.MirrorDiscRenderer::new);
		// Task 4 (mirror skills): standing chrome (wall, lance, cabinet, flow, reflections) and the flying blade
		EntityRendererRegistry.register(ModEntities.MIRROR_FORM, com.maxi.client.render.MirrorFormRenderer::new);
		EntityRendererRegistry.register(ModEntities.MIRROR_SHARD, com.maxi.client.render.MirrorShardRenderer::new);
		com.maxi.client.fx.MirrorFlowClient.init();
		// Task 5 (the chrome body and the mastery): the body packets, the holes, the mask textures
		com.maxi.client.fx.MirrorBodyClient.init();
		com.maxi.client.fx.MirrorChromeClient.init();
		com.maxi.client.fx.MirrorBloomClient.init();
		com.maxi.client.render.MirrorBodyTextures.init();
		EntityRendererRegistry.register(ModEntities.ALCHEMY_FX, com.maxi.client.render.AlchemyRenderer::new);
		EntityRendererRegistry.register(ModEntities.STONE_COLOSSUS, c -> new BossRenderers.Geo<>(c, "colossus", 1.6f, 0xFFB84A, 2.9f));
		EntityRendererRegistry.register(ModEntities.BLOOD_COUNTESS, c -> new BossRenderers.Geo<>(c, "countess", 0.6f, 0xFF3348, 1.4f));
		EntityRendererRegistry.register(ModEntities.BONE_KING, c -> new BossRenderers.Geo<>(c, "king", 0.6f, 0x5CFFB4, 1.3f));
		EntityRendererRegistry.register(ModEntities.URGRUND, c -> new BossRenderers.Geo<>(c, "urgrund", 1.4f, 0xFFFFFF, 3.6f));

		SkillHud.init();
		com.maxi.item.HandbookItem.clientOpen = com.maxi.client.gui.HandbookScreen::open;
		com.maxi.client.gui.RipOverlay.init();
		com.maxi.client.fate.CalamityCutscene.init();
		com.maxi.client.render.LightHammerRenderer.install();
		// the awakening of light draws the player's body as light
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) helper.register(new com.maxi.client.render.LightBodyLayer(pr));
			// the Mirror path's chrome body (passive tiers and the mastery)
			if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr2) helper.register(new com.maxi.client.render.MirrorBodyLayer(pr2));
		});
		com.maxi.client.render.DruidStaffRenderer.install();
		com.maxi.client.render.BloodScytheRenderer.install();

		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (mc.player == null) return;
			// R casts the skill picked, whatever is in the hand (right-click stays the hand's own: placing, eating, blocking);
			// a held skill runs while R is held (released in END_CLIENT_TICK)
			while (TOGGLE.consumeClick()) {
				if (!ClientMagic.hasMagic()) { mc.player.displayClientMessage(Component.translatable("msg.maxi.no_magic"), true); continue; }
				if (mc.screen != null) continue;
				com.maxi.magic.Skill s = com.maxi.magic.Skills.get(ClientMagic.DATA.bar[ClientMagic.selected]);
				if (s != null && s.channelled()) {
					if (ClientMagic.channelSlot < 0) {
						ClientMagic.channelSlot = ClientMagic.selected;
						ClientPlayNetworking.send(new Net.ChannelC2S(ClientMagic.selected, true));
					}
					continue;
				}
				long now = mc.player.level().getGameTime();
				if (now - ClientMagic.lastCast < 4) continue;
				ClientMagic.lastCast = now;
				ClientPlayNetworking.send(new Net.CastC2S(ClientMagic.selected));
			}
			// Alt + 1..5 picks a skill slot (without Alt they pick the hotbar slot as usual); Alt + wheel: InventoryMixin
			if (ClientMagic.hasMagic() && mc.screen == null && PICK.isDown()) {
				for (int i = 0; i < 5; i++) while (mc.options.keyHotbarSlots[i].consumeClick()) ClientMagic.selected = i;
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			long perfT0 = com.maxi.client.perf.ClientPerf.begin();
			ClientMagic.tick();
			com.maxi.client.perf.ClientPerf.endTick("ClientMagic.tick (all Maxi client tick work)", perfT0);
			if (mc.player == null) { ClientMagic.channelSlot = -1; return; }
			DevHook.tick(mc);
			// Light path: every swing of the light hammer is one blow of the combo
			// an empty-handed attack (not at a block: digging by hand stays digging) calls the path weapon
			if (mc.player.swinging && mc.player.swingTime == 0 && mc.player.getMainHandItem().isEmpty()
					&& (mc.hitResult == null || mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK)) {
				com.maxi.magic.PathType w = WeaponShow.attackPath();
				if (w != null) ClientPlayNetworking.send(new Net.WeaponSwingC2S(w.ordinal()));
				if (w == com.maxi.magic.PathType.BONE) boneThrow = true;
			}
			if (boneThrow && (!mc.options.keyAttack.isDown() || mc.screen != null)) {
				boneThrow = false;
				ClientPlayNetworking.send(new Net.ThrowReleaseC2S(0));
			}
			if (ClientMagic.channelSlot >= 0 && (!TOGGLE.isDown() || mc.screen != null || ClientMagic.selected != ClientMagic.channelSlot)) {
				ClientMagic.channelSlot = -1;
				ClientPlayNetworking.send(new Net.ChannelC2S(0, false));
			}
			while (TREE.consumeClick()) {
				if (ClientMagic.hasMagic()) mc.setScreen(new SkillTreeScreen());
				else mc.player.displayClientMessage(Component.translatable("msg.maxi.no_magic"), true);
			}
			boolean want = CHARGE.isDown() && mc.screen == null && ClientMagic.hasMagic();
			if (want != charging) {
				charging = want;
				ClientPlayNetworking.send(new Net.ChargeC2S(want));
			}
			while (CHARGE.consumeClick()) {}
			while (MINIONS.consumeClick()) ClientPlayNetworking.send(new Net.MinionCmdC2S(0));
			// Wind: the jump key pressed (not held) in the air asks for a Luftsprung; the server checks breath and jumps left
			boolean jumpDown = mc.options.keyJump.isDown() && mc.screen == null;
			airTicks = mc.player.onGround() || mc.player.isInWater() ? 0 : airTicks + 1;
			if (mc.player.onGround() || mc.player.isInWater() || mc.player.onClimbable()) airJumps = 0;
			if (jumpDown && !jumpWasDown && airTicks >= 2 && ClientMagic.DATA.has(com.maxi.magic.PathType.WIND) && !mc.player.onGround() && !mc.player.isInWater()
					&& !mc.player.isFallFlying() && !mc.player.isPassenger() && !mc.player.getAbilities().flying && !mc.player.onClimbable()) {
				ClientPlayNetworking.send(new Net.AirJumpC2S(0));
				// predicted on the press, so body and leap start together (the server's answer follows a tick or two later and
				// changes nothing when the guess was right): the speed, and the leap clip
				if (ClientMagic.DATA.breath >= com.maxi.paths.wind.WindAirJump.cost() && airJumps < com.maxi.paths.wind.WindAirJump.allowed(ClientMagic.DATA)) {
					airJumps++;
					mc.player.setDeltaMovement(com.maxi.paths.wind.WindAirJump.launch(mc.player, ClientMagic.DATA));
					ClientMagic.POSES.put(mc.player.getId(), new ClientMagic.PoseState(com.maxi.magic.Pose.LEAP, mc.player.tickCount, 18, "wind_air_jump"));
				}
			}
			jumpWasDown = jumpDown;
		});
	}
}
