package net.reysen.manhunt.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.reysen.manhunt.game.GameManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players in a game respawn at the game world spawn (not the lobby) when they have no bed or anchor. */
@Mixin(TeleportTransition.class)
public abstract class TeleportTransitionMixin {
	@Inject(method = "createDefault", at = @At("HEAD"), cancellable = true)
	private static void manhunt$gameSpawn(ServerPlayer player, TeleportTransition.PostTeleportTransition post,
			CallbackInfoReturnable<TeleportTransition> cir) {
		GameManager manager = GameManager.get();
		if (manager != null) {
			TeleportTransition target = manager.defaultRespawnTarget(player, false, post);
			if (target != null) cir.setReturnValue(target);
		}
	}

	@Inject(method = "missingRespawnBlock", at = @At("HEAD"), cancellable = true)
	private static void manhunt$gameSpawnMissingBlock(ServerPlayer player, TeleportTransition.PostTeleportTransition post,
			CallbackInfoReturnable<TeleportTransition> cir) {
		GameManager manager = GameManager.get();
		if (manager != null) {
			TeleportTransition target = manager.defaultRespawnTarget(player, true, post);
			if (target != null) cir.setReturnValue(target);
		}
	}
}
