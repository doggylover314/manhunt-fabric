package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.reysen.manhunt.game.GameManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Locator bar (26.3 waypoints): vanilla asks WaypointTransmitter#doesSourceIgnoreReceiver before it creates a
 * connection. During a game a runner is ignored by every receiver who is not a runner, so hunters and spectators
 * never see runners, runners still see each other, and hunters see each other as usual.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityWaypointMixin {
	@WrapOperation(method = "makeWaypointConnectionWith", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/waypoints/WaypointTransmitter;doesSourceIgnoreReceiver(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerPlayer;)Z"))
	private boolean manhunt$hideRunners(LivingEntity source, ServerPlayer receiver, Operation<Boolean> original) {
		GameManager manager = GameManager.get();
		if (manager != null && manager.hidesWaypoint(source, receiver)) {
			return true;
		}
		return original.call(source, receiver);
	}
}
