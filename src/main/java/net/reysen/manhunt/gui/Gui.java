package net.reysen.manhunt.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.reysen.manhunt.game.GameManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Opening pages and keeping open pages up to date. */
public final class Gui {
	private Gui() {
	}

	/** Open a page. Done at the end of the tick so it never happens inside another menu's click handling. */
	public static void open(ServerPlayer player, Function<ServerPlayer, Page> factory) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		manager.defer(() -> openNow(player, factory.apply(player)));
	}

	private static void openNow(ServerPlayer player, Page page) {
		GameManager manager = GameManager.get();
		if (manager == null || player.isRemoved()) return;
		SimpleContainer container = new SimpleContainer(Page.SIZE);
		page.render(container);
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
			ManhuntMenu menu = new ManhuntMenu(id, inventory, container, page);
			menu.refresh(manager.version());
			return menu;
		}, Component.literal(page.title())));
	}

	/** Last tick a menu was opened from an item, per player (a right-click on a block sends two packets). */
	private static final Map<UUID, Integer> lastItemOpen = new HashMap<>();

	/** Open from the lobby/settings item, ignoring the duplicate packet of the same right-click. */
	public static void openFromItem(ServerPlayer player) {
		int now = player.level().getServer().getTickCount();
		Integer last = lastItemOpen.put(player.getUUID(), now);
		if (last != null && now - last < 5) {
			return;
		}
		openFor(player);
	}

	public static void forget(ServerPlayer player) {
		lastItemOpen.remove(player.getUUID());
	}

	/** Settings for host/admins, the role picker for everyone else. */
	public static void openFor(ServerPlayer player) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		if (manager.canEdit(player)) {
			open(player, Pages.Main::new);
		} else {
			open(player, Pages.RolePicker::new);
		}
	}

	public static void close(ServerPlayer player) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		manager.defer(() -> {
			if (player.containerMenu instanceof ManhuntMenu) {
				player.closeContainer();
			}
		});
	}

	/** Called every few ticks: re-render open pages whose data changed. */
	public static void refreshAll(MinecraftServer server) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		int version = manager.version();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.containerMenu instanceof ManhuntMenu menu) {
				menu.refresh(version);
			}
		}
	}

	public static void click(ServerPlayer player) {
		GameManager.playSound(player, SoundEvents.UI_BUTTON_CLICK, 1.0F);
	}

	public static void deny(ServerPlayer player) {
		GameManager.playSound(player, SoundEvents.NOTE_BLOCK_BASS, 0.6F);
	}
}
