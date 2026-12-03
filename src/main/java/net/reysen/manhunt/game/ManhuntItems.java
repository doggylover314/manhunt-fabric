package net.reysen.manhunt.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.reysen.manhunt.Messages;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The mod's own items (lobby items and the tracking compass). They are marked with a custom data tag
 * and can never be dropped, stored in containers or lost on death.
 */
public final class ManhuntItems {
	private static final String KEY = "manhunt_item";
	private static final CustomData SETTINGS_DATA = tagged("settings");
	private static final CustomData PICKER_DATA = tagged("role_picker");
	private static final CustomData COMPASS_DATA = tagged("compass");
	/** Hotbar slot used for the lobby item. */
	public static final int LOBBY_SLOT = 4;

	private ManhuntItems() {
	}

	private static CustomData tagged(String value) {
		CompoundTag tag = new CompoundTag();
		tag.putString(KEY, value);
		return CustomData.of(tag);
	}

	// ------------------------------------------------------------------ checks (no allocation)

	public static boolean isSettingsItem(ItemStack stack) {
		return !stack.isEmpty() && SETTINGS_DATA.equals(stack.get(DataComponents.CUSTOM_DATA));
	}

	public static boolean isPickerItem(ItemStack stack) {
		return !stack.isEmpty() && PICKER_DATA.equals(stack.get(DataComponents.CUSTOM_DATA));
	}

	public static boolean isCompass(ItemStack stack) {
		return !stack.isEmpty() && COMPASS_DATA.equals(stack.get(DataComponents.CUSTOM_DATA));
	}

	public static boolean isLobbyItem(ItemStack stack) {
		return isSettingsItem(stack) || isPickerItem(stack);
	}

	/** Items that may never leave the player's inventory. */
	public static boolean isLocked(ItemStack stack) {
		if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_DATA)) {
			return false;
		}
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return SETTINGS_DATA.equals(data) || PICKER_DATA.equals(data) || COMPASS_DATA.equals(data);
	}

	// ------------------------------------------------------------------ factories

	public static MutableComponent name(String text, ChatFormatting... formats) {
		return Component.literal(text).withStyle(formats).withStyle(s -> s.withItalic(false));
	}

	public static Component loreLine(String text, ChatFormatting color) {
		return Component.literal(text).withStyle(color).withStyle(s -> s.withItalic(false));
	}

	public static ItemStack settingsItem() {
		ItemStack stack = new ItemStack(Items.NETHER_STAR);
		stack.set(DataComponents.CUSTOM_NAME, name(Messages.SETTINGS_ITEM, ChatFormatting.GOLD, ChatFormatting.BOLD));
		stack.set(DataComponents.LORE, new ItemLore(List.of(loreLine(Messages.SETTINGS_ITEM_LORE, ChatFormatting.GRAY))));
		stack.set(DataComponents.CUSTOM_DATA, SETTINGS_DATA);
		return stack;
	}

	public static ItemStack pickerItem() {
		ItemStack stack = new ItemStack(Items.NAME_TAG);
		stack.set(DataComponents.CUSTOM_NAME, name(Messages.PICKER_ITEM, ChatFormatting.AQUA, ChatFormatting.BOLD));
		stack.set(DataComponents.LORE, new ItemLore(List.of(loreLine(Messages.PICKER_ITEM_LORE, ChatFormatting.GRAY))));
		stack.set(DataComponents.CUSTOM_DATA, PICKER_DATA);
		return stack;
	}

	public static ItemStack compass(String targetName, Optional<GlobalPos> target) {
		ItemStack stack = new ItemStack(Items.COMPASS);
		stack.set(DataComponents.CUSTOM_NAME, name(Messages.COMPASS_NAME, ChatFormatting.AQUA, ChatFormatting.BOLD));
		stack.set(DataComponents.CUSTOM_DATA, COMPASS_DATA);
		stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		setCompassLore(stack, targetName);
		// tracked = false: vanilla never clears the target because there is no lodestone block.
		stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(target, false));
		return stack;
	}

	public static void setCompassLore(ItemStack stack, String targetName) {
		List<Component> lore = new ArrayList<>(3);
		lore.add(loreLine(Messages.COMPASS_LORE_1, ChatFormatting.GRAY));
		lore.add(loreLine(Messages.COMPASS_LORE_2, ChatFormatting.GRAY));
		if (targetName != null) {
			lore.add(Messages.compassLoreTarget(targetName).copy().withStyle(s -> s.withItalic(false)));
		}
		stack.set(DataComponents.LORE, new ItemLore(lore));
	}

	// ------------------------------------------------------------------ inventory helpers

	/** Remove every locked item from the player's inventory (used before death drops and on reset). */
	public static void removeLocked(Inventory inventory) {
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (isLocked(inventory.getItem(i))) {
				inventory.removeItemNoUpdate(i);
			}
		}
	}

	public static void removeCompasses(Inventory inventory) {
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (isCompass(inventory.getItem(i))) {
				inventory.removeItemNoUpdate(i);
			}
		}
	}

	/** Slot index of the first tracking compass, or -1. */
	public static int findCompass(Inventory inventory) {
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (isCompass(inventory.getItem(i))) {
				return i;
			}
		}
		return -1;
	}

	/** Put the lobby item in the middle of the hotbar and select it. */
	public static void giveLobbyItem(ServerPlayer player, boolean settings) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (isLobbyItem(inventory.getItem(i))) {
				inventory.removeItemNoUpdate(i);
			}
		}
		inventory.setItem(LOBBY_SLOT, settings ? settingsItem() : pickerItem());
		inventory.setSelectedSlot(LOBBY_SLOT);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(LOBBY_SLOT));
		player.inventoryMenu.broadcastChanges();
	}
}
