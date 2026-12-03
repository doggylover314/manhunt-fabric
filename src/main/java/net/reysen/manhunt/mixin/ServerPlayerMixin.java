package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.game.ManhuntItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	/** Q key: mod items stay in the hotbar. */
	@Inject(method = "drop(Z)V", at = @At("HEAD"), cancellable = true)
	private void manhunt$keepSelected(boolean all, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (ManhuntItems.isLocked(self.getInventory().getSelectedItem())) {
			self.containerMenu.sendAllDataToRemote();
			ci.cancel();
		}
	}

	/** Any other drop path (throw from a menu, cursor outside the window): put the item back. */
	@Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
		at = @At("HEAD"), cancellable = true)
	private void manhunt$keepLocked(ItemStack stack, boolean thrownFromHand, Prediction prediction, CallbackInfoReturnable<ItemEntity> cir) {
		if (ManhuntItems.isLocked(stack)) {
			ServerPlayer self = (ServerPlayer) (Object) this;
			self.getInventory().add(stack.copy());
			stack.setCount(0);
			self.containerMenu.sendAllDataToRemote();
			cir.setReturnValue(null);
		}
	}

	/** Dead hunters with a respawn timer reappear at their death spot. */
	@Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
	private void manhunt$waitingHunter(boolean consumeSpawnBlock, TeleportTransition.PostTeleportTransition post,
			CallbackInfoReturnable<TeleportTransition> cir) {
		GameManager manager = GameManager.get();
		if (manager != null) {
			TeleportTransition target = manager.waitingRespawnTarget((ServerPlayer) (Object) this);
			if (target != null) {
				cir.setReturnValue(target);
			}
		}
	}

	/** Copy the inventory to the respawned runner if it was kept at death. */
	@WrapOperation(method = "restoreFrom",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object manhunt$restoreKept(GameRules rules, GameRule<?> rule, Operation<Object> original) {
		Object value = original.call(rules, rule);
		if (rule == GameRules.KEEP_INVENTORY && !Boolean.TRUE.equals(value)) {
			GameManager manager = GameManager.get();
			if (manager != null && manager.restoreKeptInventory((ServerPlayer) (Object) this)) {
				return Boolean.TRUE;
			}
		}
		return value;
	}
}
