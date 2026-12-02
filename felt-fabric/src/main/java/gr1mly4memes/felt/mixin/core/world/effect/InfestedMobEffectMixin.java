package gr1mly4memes.felt.mixin.core.world.effect;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import gr1mly4memes.felt.bridge.core.world.level.WorldBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.effect.InfestedMobEffect")
public abstract class InfestedMobEffectMixin {
    @WrapOperation(method = "spawnSilverfish", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean felt$spawnFromPotion(ServerLevel level, Entity silverfish, Operation<Boolean> original, @Cancellable CallbackInfo ci) {
        ((WorldBridge) level).bridge$pushAddEntityReason(CreatureSpawnEvent.SpawnReason.POTION_EFFECT);
        boolean added = original.call(level, silverfish);
        if (!added) {
            ci.cancel();
        }
        return added;
    }
}
