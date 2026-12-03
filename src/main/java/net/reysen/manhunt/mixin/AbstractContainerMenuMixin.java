package net.reysen.manhunt.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In the lobby the inventory only holds the lobby item, which must stay in its slot: every click is ignored
 * (vanilla then resyncs the real contents to the client).
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void manhunt$lockLobbyInventory(int slotIndex, int buttonNum, ContainerInput input, Player player, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer && GameWorlds.isLobby(serverPlayer.level()) && !serverPlayer.isCreative()) {
			ci.cancel();
		}
	}
}
