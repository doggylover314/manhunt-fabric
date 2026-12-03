package net.reysen.manhunt.gui;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.reysen.manhunt.Manhunt;
import net.reysen.manhunt.Messages;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.logic.Phase;
import net.reysen.manhunt.logic.Settings;

import java.util.List;
import java.util.Optional;

/**
 * Vanilla data-driven dialogs (sent inline, nothing registered) for the two text inputs: seed and goal item.
 * The answer comes back as a custom click action, handled by {@link #handle}.
 */
public final class Dialogs {
	private static final String KIND_SEED = "seed";
	private static final String KIND_ITEM = "item";
	public static final Identifier SEED_ACTION = Identifier.fromNamespaceAndPath(Manhunt.MOD_ID, "dialog/seed");
	public static final Identifier ITEM_ACTION = Identifier.fromNamespaceAndPath(Manhunt.MOD_ID, "dialog/goal_item");
	public static final Identifier CANCEL_ACTION = Identifier.fromNamespaceAndPath(Manhunt.MOD_ID, "dialog/cancel");
	private static final int ITEM_MAX_LENGTH = 64;

	private Dialogs() {
	}

	public static void openSeed(ServerPlayer player) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		String current = manager.settings().seed;
		open(player, KIND_SEED, Messages.DIALOG_SEED_TITLE, Messages.DIALOG_SEED_BODY, Messages.DIALOG_SEED_LABEL,
			"seed", current, Settings.SEED_MAX_LENGTH, SEED_ACTION);
	}

	public static void openGoalItem(ServerPlayer player) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		String current = manager.settings().goalItem;
		open(player, KIND_ITEM, Messages.DIALOG_ITEM_TITLE, Messages.DIALOG_ITEM_BODY, Messages.DIALOG_ITEM_LABEL,
			"item", current.length() > ITEM_MAX_LENGTH ? "" : current, ITEM_MAX_LENGTH, ITEM_ACTION);
	}

	private static void open(ServerPlayer player, String kind, String title, String body, String label, String key,
			String initial, int maxLength, Identifier action) {
		GameManager manager = GameManager.get();
		if (manager == null) return;
		TextInput input = new TextInput(200, Component.literal(label), true, initial, maxLength, Optional.empty());
		CommonDialogData common = new CommonDialogData(
			Component.literal(title),
			Optional.empty(),
			true,
			false,
			DialogAction.CLOSE,
			List.of(new PlainMessage(Component.literal(body), 250)),
			List.of(new Input(key, input)));
		ActionButton save = new ActionButton(new CommonButtonData(Component.literal(Messages.DIALOG_SAVE), 100),
			Optional.of(new CustomAll(action, Optional.empty())));
		ActionButton cancel = new ActionButton(new CommonButtonData(Component.literal(Messages.DIALOG_CANCEL), 100),
			Optional.of(new CustomAll(CANCEL_ACTION, Optional.empty())));
		ConfirmationDialog dialog = new ConfirmationDialog(common, save, cancel);
		manager.defer(() -> {
			if (player.containerMenu instanceof ManhuntMenu) {
				player.closeContainer();
			}
			manager.expectDialog(player, kind);
			player.openDialog(Holder.direct(dialog));
		});
	}

	/** Returns true if the custom click action belonged to this mod. */
	public static boolean handle(ServerPlayer player, Identifier id, Optional<Tag> payload) {
		if (!Manhunt.MOD_ID.equals(id.getNamespace())) {
			return false;
		}
		GameManager manager = GameManager.get();
		if (manager == null) return true;
		if (id.equals(CANCEL_ACTION)) {
			boolean wasSeed = manager.takeDialog(player, KIND_SEED);
			boolean wasItem = !wasSeed && manager.takeDialog(player, KIND_ITEM);
			if ((wasSeed || wasItem) && manager.canEdit(player)) {
				Gui.open(player, wasSeed ? Pages.World::new : Pages.Goals::new);
			}
			return true;
		}
		boolean seed = id.equals(SEED_ACTION);
		boolean item = id.equals(ITEM_ACTION);
		if (!seed && !item) return true;
		// Only accept answers to dialogs we opened, from players who may still edit, in the lobby.
		if (!manager.takeDialog(player, seed ? KIND_SEED : KIND_ITEM)) return true;
		if (!manager.canEdit(player) || manager.phase() != Phase.LOBBY) {
			player.sendSystemMessage(manager.canEdit(player) ? Messages.settingsLocked() : Messages.notAllowed());
			return true;
		}
		String text = payload.filter(t -> t instanceof CompoundTag).map(t -> ((CompoundTag) t).getStringOr(seed ? "seed" : "item", ""))
			.orElse("");
		if (seed) {
			manager.settings().setSeed(text);
			manager.settingsChanged();
			player.sendSystemMessage(Messages.seedSet(manager.settings().seed));
			Gui.open(player, Pages.World::new);
		} else {
			String trimmed = text.trim();
			Identifier itemId = trimmed.isEmpty() || trimmed.length() > ITEM_MAX_LENGTH ? null : Identifier.tryParse(trimmed);
			Item found = itemId == null ? null : BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
			if (found == null || found == Items.AIR) {
				player.sendSystemMessage(Messages.invalidItem(trimmed.length() > ITEM_MAX_LENGTH ? trimmed.substring(0, ITEM_MAX_LENGTH) : trimmed));
				Gui.deny(player);
				openGoalItem(player);
				return true;
			}
			String normalized = BuiltInRegistries.ITEM.getKey(found).toString();
			manager.settings().goalItem = normalized;
			manager.settingsChanged();
			player.sendSystemMessage(Messages.goalItemSet(normalized));
			Gui.open(player, Pages.Goals::new);
		}
		return true;
	}
}
