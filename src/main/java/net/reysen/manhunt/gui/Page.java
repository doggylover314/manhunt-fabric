package net.reysen.manhunt.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One chest-menu page. Pages are re-rendered in place whenever the game state changes. */
public abstract class Page {
	public static final int SIZE = 54;
	public static final int BACK_SLOT = 49;

	protected final ServerPlayer viewer;

	protected Page(ServerPlayer viewer) {
		this.viewer = viewer;
	}

	public abstract String title();

	/** Fill all 54 slots. */
	public abstract void render(Container container);

	/** Handle a click on one of the 54 page slots. */
	public abstract void click(int slot, Click click);

	protected static ItemStack filler() {
		return Icon.of(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY)).name(" ").build();
	}

	protected static void fill(Container container) {
		ItemStack filler = filler();
		for (int i = 0; i < SIZE; i++) {
			container.setItem(i, filler.copy());
		}
	}

	protected static ItemStack backButton() {
		return Icon.of(Items.ARROW).name(net.reysen.manhunt.Messages.BACK, ChatFormatting.WHITE)
			.lore(net.reysen.manhunt.Messages.BACK_LORE).build();
	}
}
