package net.reysen.manhunt.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nether portals in a game overworld lead to that game's Nether and back. Same math as vanilla. */
@Mixin(NetherPortalBlock.class)
public abstract class NetherPortalBlockMixin {
	@Shadow
	private TeleportTransition getExitPortal(ServerLevel newLevel, Entity entity, BlockPos portalEntryPos, BlockPos approximateExitPos,
			boolean toNether, WorldBorder worldBorder) {
		throw new AssertionError();
	}

	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void manhunt$gameDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos,
			CallbackInfoReturnable<TeleportTransition> cir) {
		ServerLevel newLevel = GameWorlds.netherPortalTarget(currentLevel);
		if (newLevel == null) {
			return;
		}
		boolean toNether = GameWorlds.isGameNether(newLevel);
		WorldBorder border = newLevel.getWorldBorder();
		double scale = DimensionType.getTeleportationScale(currentLevel.dimensionType(), newLevel.dimensionType());
		BlockPos approximateExit = border.clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);
		cir.setReturnValue(this.getExitPortal(newLevel, entity, portalEntryPos, approximateExit, toNether, border));
	}
}
