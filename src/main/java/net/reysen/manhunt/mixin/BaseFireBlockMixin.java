package net.reysen.manhunt.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla only lights Nether portals in minecraft:overworld and minecraft:the_nether; allow the game copies too. */
@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin {
	@Inject(method = "inPortalDimension", at = @At("HEAD"), cancellable = true)
	private static void manhunt$gamePortalDimensions(Level level, CallbackInfoReturnable<Boolean> cir) {
		if (GameWorlds.isGameOverworld(level) || GameWorlds.isGameNether(level)) {
			cir.setReturnValue(true);
		}
	}
}
