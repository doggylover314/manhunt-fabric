package net.reysen.manhunt.gui;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.reysen.manhunt.game.GameManager;

/**
 * A 6-row chest menu that never lets items move. Every click type is swallowed here; vanilla's
 * click handling then resends the real slot contents, which undoes whatever the client predicted
 * (shift-click, number keys, drag, double-click collect, offhand swap, throw).
 */
public final class ManhuntMenu extends ChestMenu {
	private final SimpleContainer container;
	private final Page page;
	private int renderedVersion = -1;

	public ManhuntMenu(int containerId, Inventory inventory, SimpleContainer container, Page page) {
		super(MenuType.GENERIC_9x6, containerId, inventory, container, 6);
		this.container = container;
		this.page = page;
	}

	public Page page() {
		return page;
	}

	/** Re-render if the game state changed since the last render. */
	public void refresh(int version) {
		if (version != renderedVersion) {
			renderedVersion = version;
			page.render(container);
			broadcastChanges();
		}
	}

	@Override
	public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		boolean simpleClick = (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) && (buttonNum == 0 || buttonNum == 1);
		if (simpleClick && slotIndex >= 0 && slotIndex < Page.SIZE) {
			page.click(slotIndex, new Click(buttonNum == 1, input == ContainerInput.QUICK_MOVE));
			GameManager manager = GameManager.get();
			if (manager != null && serverPlayer.containerMenu == this) {
				manager.changed();
				refresh(manager.version());
			}
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
		return false;
	}

	@Override
	public boolean canDragTo(Slot slot) {
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}
}
