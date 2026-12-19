package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.TransformBlockDispenseBehavior;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TransformBlockDispenseBehavior.class)
public abstract class TransformBlockDispenseBehaviorMixin {
    @Inject(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/component/BlockTransformer;transformBlock(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"),
        cancellable = true)
    private void felt$allowTransform(BlockSource source, ItemStack item, CallbackInfoReturnable<DispenseResult> cir,
                                     @Local BlockPos target) {
        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, item, (DispenseBehavior) this);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
