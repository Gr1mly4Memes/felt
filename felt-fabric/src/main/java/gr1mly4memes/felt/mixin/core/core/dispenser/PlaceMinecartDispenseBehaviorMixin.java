package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.PlaceMinecartDispenseBehavior;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.util.Vector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlaceMinecartDispenseBehavior.class)
public abstract class PlaceMinecartDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;createMinecart(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;"))
    private AbstractMinecart felt$selectMinecart(Level level, double x, double y, double z, EntitySpawnReason reason,
            ItemStack stack, Player user, Operation<AbstractMinecart> original, @Local(argsOnly = true) BlockSource source,
            @Share(value = "keepStack", namespace = "felt:dispense-vehicle") LocalBooleanRef keepStack,
            @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        var item = CraftItemStack.asBukkitCopy(stack.copyWithCount(1));
        var event = new BlockDispenseEvent(CraftBlock.at(level, source.pos()), item.clone(), new Vector(x, y, z));
        if (!event.callEvent()) {
            cir.setReturnValue(DispenseResult.stoppingFailure());
            return null;
        }
        var selected = CraftItemStack.asNMSCopy(event.getItem());
        if (!event.getItem().equals(item)) {
            var redirect = DispenseReplacement.redirect(source, stack, selected);
            if (redirect != null) {
                cir.setReturnValue(redirect);
                return null;
            }
            keepStack.set(true);
        }
        var position = event.getVelocity();
        return original.call(level, position.getX(), position.getY(), position.getZ(), reason, selected, user);
    }
}
