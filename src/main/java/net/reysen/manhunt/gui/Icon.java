package net.reysen.manhunt.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import net.reysen.manhunt.game.ManhuntItems;

import java.util.ArrayList;
import java.util.List;

/** Small builder for GUI icons: colored non-italic name, non-italic lore, optional glint. */
public final class Icon {
	private final ItemStack stack;
	private final List<Component> lore = new ArrayList<>();

	private Icon(ItemStack stack) {
		this.stack = stack;
	}

	public static Icon of(Item item) {
		return new Icon(new ItemStack(item));
	}

	public static Icon head(ServerPlayer player) {
		Icon icon = of(net.minecraft.world.item.Items.PLAYER_HEAD);
		icon.stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
		return icon;
	}

	public Icon name(String text, ChatFormatting... formats) {
		stack.set(DataComponents.CUSTOM_NAME, ManhuntItems.name(text, formats));
		return this;
	}

	public Icon lore(String text, ChatFormatting color) {
		lore.add(ManhuntItems.loreLine(text, color));
		return this;
	}

	public Icon lore(String text) {
		return lore(text, ChatFormatting.GRAY);
	}

	public Icon hint(String text) {
		return lore(text, ChatFormatting.YELLOW);
	}

	public Icon blank() {
		lore.add(Component.empty());
		return this;
	}

	public Icon glint(boolean glint) {
		if (glint) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
		return this;
	}

	public Icon count(int count) {
		stack.setCount(Math.max(1, Math.min(stack.getMaxStackSize(), count)));
		return this;
	}

	public ItemStack build() {
		if (!lore.isEmpty()) {
			stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lore)));
		}
		stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT
			.withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true)
			.withHidden(DataComponents.ENCHANTMENTS, true));
		return stack;
	}
}
