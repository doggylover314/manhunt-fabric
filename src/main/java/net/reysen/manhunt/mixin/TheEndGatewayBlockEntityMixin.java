package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** End gateways in the game End find their exit like they do in minecraft:the_end. */
@Mixin(TheEndGatewayBlockEntity.class)
public abstract class TheEndGatewayBlockEntityMixin {
	@ModifyExpressionValue(method = "getPortalPosition",
		at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/Level;END:Lnet/minecraft/resources/ResourceKey;"))
	private ResourceKey<Level> manhunt$gameEnd(ResourceKey<Level> original, @Local(argsOnly = true) ServerLevel currentLevel) {
		return GameWorlds.isGameEnd(currentLevel) ? currentLevel.dimension() : original;
	}
}
