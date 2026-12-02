package gr1mly4memes.felt.mixin.core.world.effect;

import gr1mly4memes.felt.bridge.core.world.level.WorldBridge;
import net.minecraft.world.level.Level;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.effect.OozingMobEffect")
public abstract class OozingMobEffectMixin {
    @Inject(method = "spawnSlimeOffspring", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private void felt$spawnFromPotion(Level level, double x, double y, double z, CallbackInfo ci) {
        if (level instanceof WorldBridge world) {
            world.bridge$pushAddEntityReason(CreatureSpawnEvent.SpawnReason.POTION_EFFECT);
        }
    }
}
