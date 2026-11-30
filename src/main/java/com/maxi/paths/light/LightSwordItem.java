package com.maxi.paths.light;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.Unbreakable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Supplier;

/**
 * The light sword: a real sword of light, held and swung like any sword. It is drawn by a GeckoLib
 * renderer (the glowing Blockbench model); each swing also sends a cut of light (LightSkills.slash).
 */
public class LightSwordItem extends SwordItem implements GeoItem {
	/** Set by the client entry point: makes the GeckoLib renderer (main code may not touch client classes). */
	public static Supplier<Object> RENDER_PROVIDER;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public LightSwordItem(Properties props) {
		super(Tiers.NETHERITE, props.attributes(SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.2f))
				.component(DataComponents.UNBREAKABLE, new Unbreakable(false)).fireResistant().stacksTo(1));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(RawAnimation.begin().thenLoop("animation.light_sword.idle"))));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	private Object provider;

	/** GeckoLib asks for the renderer here; the object comes from the client side and stays typed as Object. */
	@Override
	public Object getRenderProvider() {
		if (provider == null && RENDER_PROVIDER != null) provider = RENDER_PROVIDER.get();
		return provider;
	}
}
