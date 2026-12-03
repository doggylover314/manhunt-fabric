package net.reysen.manhunt.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.reysen.manhunt.game.ManhuntItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mod items cannot be put into bundles (which could then be stored in a chest). */
@Mixin(BundleContents.class)
public abstract class BundleContentsMixin {
	@Inject(method = "canItemBeInBundle", at = @At("HEAD"), cancellable = true)
	private static void manhunt$noLockedItems(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (ManhuntItems.isLocked(stack)) {
			cir.setReturnValue(false);
		}
	}
}
