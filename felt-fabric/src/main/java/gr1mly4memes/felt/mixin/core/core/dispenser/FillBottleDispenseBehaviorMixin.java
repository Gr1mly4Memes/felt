package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.FillBottleDispenseBehavior;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FillBottleDispenseBehavior.class)
public abstract class FillBottleDispenseBehaviorMixin {
    @Inject(method = "execute", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/BeehiveBlock;releaseBeesAndResetHoneyLevel(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/entity/BeehiveBlockEntity$BeeReleaseStatus;)V"),
        @At(value = "INVOKE", target = "Lnet/minecraft/core/dispenser/FillBottleDispenseBehavior;takeLiquid(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/core/dispenser/DispenseBehavior$DispenseResult;", ordinal = 1)
    }, cancellable = true, require = 2)
    private void felt$allowFill(BlockSource source, ItemStack item, CallbackInfoReturnable<DispenseResult> cir,
                                @Local BlockPos target) {
        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, item, (DispenseBehavior) this);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
