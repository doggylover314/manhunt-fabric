package net.reysen.manhunt;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.gui.Gui;

/**
 * /manhunt              settings GUI (host/admin) or role picker (everyone else)
 * /manhunt start        start a game (host/admin); "start force" skips the role check (admin/console, for testing)
 * /manhunt stop         stop the running game (host/admin)
 * /manhunt lobby        everyone back to the lobby (host/admin)
 * /manhunt host <name>  hand the host role over (host/admin)
 */
public final class ManhuntCommands {
	private ManhuntCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("manhunt")
			.executes(ManhuntCommands::open)
			.then(Commands.literal("start")
				.executes(ctx -> start(ctx, false))
				.then(Commands.literal("force").executes(ctx -> start(ctx, true))))
			.then(Commands.literal("stop").executes(ManhuntCommands::stop))
			.then(Commands.literal("lobby").executes(ManhuntCommands::lobby))
			.then(Commands.literal("host")
				.then(Commands.argument("player", EntityArgument.player()).executes(ManhuntCommands::host))));
	}

	private static GameManager manager(CommandSourceStack source) {
		GameManager manager = GameManager.get();
		if (manager == null) {
			source.sendFailure(Component.literal("Manhunt is not ready yet."));
		}
		return manager;
	}

	/** Host or admin. The console counts as admin. */
	private static boolean mayControl(CommandSourceStack source, GameManager manager) {
		ServerPlayer player = source.getPlayer();
		if (player != null && manager.isHost(player)) {
			return true;
		}
		if (Perms.isAdmin(source)) {
			return true;
		}
		source.sendFailure(Messages.notAllowed());
		return false;
	}

	private static String name(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		return player != null ? player.getGameProfile().name() : "Console";
	}

	private static int open(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		if (manager(source) == null) return 0;
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(Messages.consoleNeedsPlayer());
			return 0;
		}
		Gui.openFor(player);
		return 1;
	}

	private static int start(CommandContext<CommandSourceStack> ctx, boolean force) {
		CommandSourceStack source = ctx.getSource();
		GameManager manager = manager(source);
		if (manager == null || !mayControl(source, manager)) return 0;
		if (force && !Perms.isAdmin(source)) {
			source.sendFailure(Messages.notAllowed());
			return 0;
		}
		Component error = manager.start(name(source), force);
		if (error != null) {
			source.sendFailure(error);
			return 0;
		}
		source.sendSuccess(() -> Messages.chat("Starting a game.", net.minecraft.ChatFormatting.GRAY), true);
		return 1;
	}

	private static int stop(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		GameManager manager = manager(source);
		if (manager == null || !mayControl(source, manager)) return 0;
		Component error = manager.stop(name(source));
		if (error != null) {
			source.sendFailure(error);
			return 0;
		}
		source.sendSuccess(() -> Messages.chat("Game stopped.", net.minecraft.ChatFormatting.GRAY), true);
		return 1;
	}

	private static int lobby(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		GameManager manager = manager(source);
		if (manager == null || !mayControl(source, manager)) return 0;
		if (!manager.backToLobby(name(source))) {
			source.sendFailure(Messages.chat(Messages.ALREADY_IN_LOBBY, net.minecraft.ChatFormatting.RED));
			return 0;
		}
		source.sendSuccess(() -> Messages.chat("Everyone is back in the lobby.", net.minecraft.ChatFormatting.GRAY), true);
		return 1;
	}

	private static int host(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		GameManager manager = manager(source);
		if (manager == null || !mayControl(source, manager)) return 0;
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		manager.transferHost(target);
		source.sendSuccess(() -> Messages.hostTransferred(target.getGameProfile().name()), true);
		return 1;
	}
}
