package com.maxi.paths.blood;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Unbreakable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Supplier;

/** The vampire's blood scythe: every swing is one blow of the combo (Vampire.swing). Drawn from the Blockbench model. */
public class BloodScytheItem extends Item implements GeoItem {
	/** Set by the client entry point (main code may not see client classes). */
	public static Supplier<Object> RENDER_PROVIDER;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private Object provider;

	public BloodScytheItem(Properties props) {
		super(props.component(DataComponents.UNBREAKABLE, new Unbreakable(false)).stacksTo(1));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "idle", 0, s -> s.setAndContinue(RawAnimation.begin().then("loop", Animation.LoopType.DEFAULT))));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	@Override
	public Object getRenderProvider() {
		if (provider == null && RENDER_PROVIDER != null) provider = RENDER_PROVIDER.get();
		return provider;
	}
}
