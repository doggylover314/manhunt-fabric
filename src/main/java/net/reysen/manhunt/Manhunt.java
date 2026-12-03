package net.reysen.manhunt;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.game.ManhuntItems;
import net.reysen.manhunt.gui.Gui;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Entry point: wires Fabric API events to the {@link GameManager}. */
public final class Manhunt implements ModInitializer {
	public static final String MOD_ID = "manhunt";
	public static final Logger LOGGER = LoggerFactory.getLogger("Manhunt");

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (Boolean.getBoolean("manhunt.mixinAudit")) {
				// Porting aid: force every mixin target to load so a broken injection fails at startup.
				org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
				LOGGER.info("Mixin audit finished");
			}
			GameManager.onServerStarted(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(GameManager::onServerStopping);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> GameManager.onServerStopped());

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			GameManager manager = GameManager.get();
			if (manager != null) {
				manager.tick();
				if (server.getTickCount() % 5 == 0) {
					Gui.refreshAll(server);
				}
			}
		});

		ServerPlayerEvents.JOIN.register(player -> with(m -> m.onJoin(player)));
		ServerPlayerEvents.LEAVE.register(player -> {
			Gui.forget(player);
			with(m -> m.onLeave(player));
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> with(m -> m.onRespawn(newPlayer)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> with(m -> m.onDeath(entity, source)));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			GameManager manager = GameManager.get();
			return manager == null || manager.allowDamage(entity);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
			with(m -> m.onChangeLevel(player, destination)));

		UseItemCallback.EVENT.register((player, level, hand) -> {
			GameManager manager = GameManager.get();
			if (manager == null || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			if (ManhuntItems.isLobbyItem(stack)) {
				Gui.openFromItem(serverPlayer);
				return InteractionResult.SUCCESS;
			}
			if (manager.blocksInteraction(player)) return InteractionResult.FAIL;
			if (ManhuntItems.isCompass(stack) && !player.isSpectator()) {
				return manager.cycleCompass(serverPlayer);
			}
			return InteractionResult.PASS;
		});

		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			GameManager manager = GameManager.get();
			if (manager == null || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			if (ManhuntItems.isLobbyItem(stack)) {
				Gui.openFromItem(serverPlayer);
				return InteractionResult.SUCCESS;
			}
			if (manager.blocksInteraction(player)) return InteractionResult.FAIL;
			if (ManhuntItems.isCompass(stack)) {
				// Never let the tracking compass bind to a lodestone or go into a decorated pot.
				BlockState state = level.getBlockState(hit.getBlockPos());
				if (state.is(Blocks.LODESTONE) || state.is(Blocks.DECORATED_POT)) {
					return InteractionResult.FAIL;
				}
			}
			return InteractionResult.PASS;
		});

		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			GameManager manager = GameManager.get();
			if (manager == null) return InteractionResult.PASS;
			if (manager.blocksInteraction(player)) return InteractionResult.FAIL;
			if (ManhuntItems.isLocked(player.getItemInHand(hand))
				&& (entity instanceof ItemFrame || entity instanceof ArmorStand || entity instanceof Allay)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> blockIfFrozen(player));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> blockIfFrozen(player));

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> ManhuntCommands.register(dispatcher));
	}

	private static InteractionResult blockIfFrozen(Player player) {
		GameManager manager = GameManager.get();
		return manager != null && manager.blocksInteraction(player) ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	private static void with(java.util.function.Consumer<GameManager> action) {
		GameManager manager = GameManager.get();
		if (manager != null) {
			action.accept(manager);
		}
	}
}
