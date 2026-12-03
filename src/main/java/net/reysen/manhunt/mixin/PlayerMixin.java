package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.game.ManhuntItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Death drops: mod items never drop, and runners can keep their inventory without the global gamerule. */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void manhunt$removeLockedItems(ServerLevel level, CallbackInfo ci) {
		ManhuntItems.removeLocked(((Player) (Object) this).getInventory());
	}

	@WrapOperation(method = {"dropEquipment", "getBaseExperienceReward"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object manhunt$runnerKeepInventory(GameRules rules, GameRule<?> rule, Operation<Object> original) {
		Object value = original.call(rules, rule);
		if (rule == GameRules.KEEP_INVENTORY && !Boolean.TRUE.equals(value)) {
			GameManager manager = GameManager.get();
			if (manager != null && manager.keepInventoryOnDeath((Player) (Object) this)) {
				return Boolean.TRUE;
			}
		}
		return value;
	}
}
