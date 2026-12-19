package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import gr1mly4memes.felt.mod.server.block.DispenserBlockHooks;
import net.minecraft.core.dispenser.EquipDispenseBehavior;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

@Mixin(EquipDispenseBehavior.class)
public abstract class EquipDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack felt$deferConsumption(ItemStack stack, int count, Operation<ItemStack> split) {
        return stack.copyWithCount(count);
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"))
    private void felt$equipSelectedItem(LivingEntity target, EquipmentSlot slot, ItemStack item, Operation<Void> equip,
            @Local(argsOnly = true) BlockSource source, @Local(argsOnly = true) ItemStack dispensed,
            @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        var selection = DispenserBlockHooks.selectEquipment(source, dispensed, target, DispenseResult.failure());
        if (selection.result() != null) {
            cir.setReturnValue(selection.result());
            return;
        }
        equip.call(target, slot, selection.item());
        if (selection.consumeOriginal()) {
            dispensed.shrink(1);
        }
    }
}
