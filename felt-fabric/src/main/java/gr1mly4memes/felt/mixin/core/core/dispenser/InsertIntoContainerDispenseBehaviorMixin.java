package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felt.bridge.core.world.IInventoryBridge;
import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import gr1mly4memes.felttools.mixin.Local;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.InsertIntoContainerDispenseBehavior;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventoryDoubleChest;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InsertIntoContainerDispenseBehavior.class)
public abstract class InsertIntoContainerDispenseBehaviorMixin {
    @Decorate(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack felt$moveItem(Container from, Container to, ItemStack stack, Direction direction,
                                  @Local(ordinal = 0) ItemStack originalStack) throws Throwable {
        var source = ((IInventoryBridge) from).getOwnerInventory();
        var destination = to instanceof CompoundContainer doubleChest
            ? new CraftInventoryDoubleChest(doubleChest) : ((IInventoryBridge) to).getOwnerInventory();
        var originalItem = CraftItemStack.asBukkitCopy(stack);
        var event = new InventoryMoveItemEvent(source, originalItem.clone(), destination, true);
        if (!event.callEvent()) {
            return (ItemStack) DecorationOps.cancel().invoke((DispenseBehavior.DispenseResult) DispenseBehavior.DispenseResult.stoppingFailure());
        }
        var remaining = (ItemStack) DecorationOps.callsite().invoke(
            from, to, CraftItemStack.asNMSCopy(event.getItem()), direction);
        if (remaining.isEmpty() && !event.getItem().equals(originalItem)) {
            return (ItemStack) DecorationOps.cancel().invoke((DispenseBehavior.DispenseResult) DispenseBehavior.DispenseResult.success(originalStack));
        }
        return remaining;
    }
}
