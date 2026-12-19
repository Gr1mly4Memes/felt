package gr1mly4memes.felt.mixin.core.world.entity;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import gr1mly4memes.felt.bridge.core.entity.PaperEntityStateBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InsideBlockEffectType.class)
public abstract class InsideBlockFreezeControlMixin {
    @WrapWithCondition(method = "lambda$static$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;freezeForTicks(I)V"))
    private static boolean felt$lockedPowderSnowTicks(Entity entity, int ticks) {
        return !((PaperEntityStateBridge) entity).bridge$freezeLocked();
    }
}
