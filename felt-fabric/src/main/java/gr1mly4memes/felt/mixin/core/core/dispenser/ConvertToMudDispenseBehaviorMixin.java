package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.ConvertToMudDispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ConvertToMudDispenseBehavior.class)
public abstract class ConvertToMudDispenseBehaviorMixin {
    @Inject(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getRandom()Lnet/minecraft/util/RandomSource;"), cancellable = true)
    private void felt$allowConversion(BlockSource source, ItemStack item, CallbackInfoReturnable<DispenseResult> cir,
                                      @Local(ordinal = 1) BlockPos target) {
        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, item, (DispenseBehavior) this);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
