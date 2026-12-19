package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DispenseBehavior.class)
public interface DispenseBehaviorMixin {
    @Decorate(method = "dispense", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/dispenser/DispenseBehavior;execute(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/core/dispenser/DispenseBehavior$DispenseResult;"))
    private static DispenseBehavior.DispenseResult felt$execute(DispenseBehavior behavior, BlockSource source,
                                                                ItemStack stack) throws Throwable {
        DispenseBehavior.DispenseResult result;
        boolean replaced;
        try (var replacement = DispenseReplacement.open(source, stack)) {
            result = (DispenseBehavior.DispenseResult) DecorationOps.callsite().invoke(behavior, source, stack);
            replaced = replacement.apply();
        }
        if (replaced) {
            return (DispenseBehavior.DispenseResult) DecorationOps.cancel().invoke(stack);
        }
        return result;
    }
}
