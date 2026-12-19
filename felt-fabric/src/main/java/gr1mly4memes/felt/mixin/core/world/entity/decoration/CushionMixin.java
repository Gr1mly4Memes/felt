package gr1mly4memes.felt.mixin.core.world.entity.decoration;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.Cushion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Cushion.class)
public abstract class CushionMixin extends BlockAttachedEntityMixin {
    @WrapOperation(method = "thunderHit", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/decoration/Cushion;kill(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"),
        require = 1)
    private void felt$rememberLightningDamage(Cushion cushion, ServerLevel level, DamageSource source, Operation<Void> original) {
        this.felt$setDecorationDeathSource(source);
        original.call(cushion, level, source);
    }
}
