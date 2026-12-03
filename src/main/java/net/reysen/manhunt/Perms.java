package net.reysen.manhunt;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

/** Admin = permission node {@value #ADMIN} via fabric-permissions-api, falling back to op level 2. */
public final class Perms {
	public static final String ADMIN = "manhunt.admin";

	private Perms() {
	}

	public static boolean isAdmin(ServerPlayer player) {
		return Permissions.check(player, ADMIN, PermissionLevel.GAMEMASTERS);
	}

	public static boolean isAdmin(CommandSourceStack source) {
		return Permissions.check(source, ADMIN, PermissionLevel.GAMEMASTERS);
	}
}
