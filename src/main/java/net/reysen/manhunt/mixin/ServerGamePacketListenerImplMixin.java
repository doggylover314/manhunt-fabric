package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.reysen.manhunt.gui.ManhuntMenu;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	/** Offhand swap (F) would move the lobby item out of its slot. Runs after the main-thread check. */
	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"), cancellable = true)
	private void manhunt$noLobbySwap(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
		if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
			&& GameWorlds.isLobby(this.player.level()) && !this.player.isCreative()) {
			this.player.inventoryMenu.sendAllDataToRemote();
			ci.cancel();
		}
	}

	/** Vanilla ignores menu clicks from spectators; let a spectating host still use the Manhunt menus. */
	@WrapOperation(method = "handleContainerClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isSpectator()Z"))
	private boolean manhunt$spectatorMenus(ServerPlayer instance, Operation<Boolean> original) {
		if (instance.containerMenu instanceof ManhuntMenu) {
			return false;
		}
		return original.call(instance);
	}
}
