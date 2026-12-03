package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.reysen.manhunt.game.GameManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Locator bar: an existing waypoint connection breaks (and is removed) when the source should be hidden from the
 * receiver. Same check as {@link LivingEntityWaypointMixin}, applied to the three connection kinds.
 */
@Mixin(targets = {
	"net.minecraft.world.waypoints.WaypointTransmitter$EntityAzimuthConnection",
	"net.minecraft.world.waypoints.WaypointTransmitter$EntityBlockConnection",
	"net.minecraft.world.waypoints.WaypointTransmitter$EntityChunkConnection"
})
public abstract class WaypointConnectionMixin {
	@WrapOperation(method = "isBroken", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/waypoints/WaypointTransmitter;doesSourceIgnoreReceiver(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerPlayer;)Z"))
	private boolean manhunt$hideRunners(LivingEntity source, ServerPlayer receiver, Operation<Boolean> original) {
		GameManager manager = GameManager.get();
		if (manager != null && manager.hidesWaypoint(source, receiver)) {
			return true;
		}
		return original.call(source, receiver);
	}
}
