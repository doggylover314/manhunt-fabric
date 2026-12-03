package net.reysen.manhunt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.reysen.manhunt.world.GameWorlds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.nucleoid.fantasy.RuntimeLevel;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	/**
	 * Runtime levels use their own seed for chunk generation, but vanilla's structure check (eyes of ender, /locate,
	 * explorer maps) and the dragon fight read the server seed. Give them the level's seed instead.
	 */
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/WorldOptions;seed()J"))
	private long manhunt$levelSeed(WorldOptions options, Operation<Long> original) {
		if ((Object) this instanceof RuntimeLevel level) {
			return level.getSeed();
		}
		return original.call(options);
	}

	/**
	 * Weather is shared by every level that can have it. While a game exists the game overworld drives it, so the
	 * empty vanilla overworld must not advance it a second time each tick.
	 */
	@Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
	private void manhunt$singleWeatherDriver(CallbackInfo ci) {
		if (GameWorlds.shouldSkipVanillaOverworldWeather((ServerLevel) (Object) this)) {
			ci.cancel();
		}
	}
}
