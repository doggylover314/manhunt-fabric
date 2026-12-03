package net.reysen.manhunt.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * End portals in a game overworld/Nether lead to that game's End; the exit portal in the game End leads back to the
 * game overworld (bed or game spawn). Mirrors vanilla's EndPortalBlock#getPortalDestination.
 */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalBlockMixin {
	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void manhunt$gameDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos,
			CallbackInfoReturnable<TeleportTransition> cir) {
		GameWorlds.GameSet set = GameWorlds.gameSetOf(currentLevel);
		if (set == null) {
			return;
		}
		if (currentLevel == set.end) {
			if (entity instanceof ServerPlayer player) {
				// Bed or anchor in the game overworld, otherwise the game spawn (see TeleportTransitionMixin).
				cir.setReturnValue(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
				return;
			}
			Vec3 pos = Vec3.atBottomCenterOf(entity.adjustSpawnLocation(set.overworld, GameWorlds.spawnOf(set)));
			cir.setReturnValue(new TeleportTransition(set.overworld, pos, Vec3.ZERO, 0.0F, 0.0F,
				Relative.union(Relative.DELTA, Relative.ROTATION),
				TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET)));
			return;
		}
		ServerLevel end = set.end;
		Vec3 spawnPos = Vec3.atBottomCenterOf(ServerLevel.END_SPAWN_POINT);
		EndPlatformFeature.createEndPlatform(end, BlockPos.containing(spawnPos).below(), true);
		if (entity instanceof ServerPlayer) {
			spawnPos = spawnPos.subtract(0.0, 1.0, 0.0);
		}
		cir.setReturnValue(new TeleportTransition(end, spawnPos, Vec3.ZERO, Direction.WEST.toYRot(), 0.0F,
			Relative.union(Relative.DELTA, Set.of(Relative.X_ROT)),
			TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET)));
	}
}
