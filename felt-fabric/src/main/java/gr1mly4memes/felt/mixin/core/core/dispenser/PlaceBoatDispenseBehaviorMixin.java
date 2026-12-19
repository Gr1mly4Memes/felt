package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.PlaceBoatDispenseBehavior;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PostSpawnProcessor;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.Level;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.util.Vector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlaceBoatDispenseBehavior.class)
public abstract class PlaceBoatDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;)Lnet/minecraft/world/entity/Entity;"))
    private Entity felt$selectBoat(EntityType<?> type, Level level, EntitySpawnReason reason, Operation<Entity> original,
            @Local(argsOnly = true) BlockSource source, @Local(argsOnly = true) ItemStack stack,
            @Local(ordinal = 1) double x,
            @Local(ordinal = 2) double y, @Local(ordinal = 3) double z, @Local(ordinal = 4) double offset,
            @Share("selectedBoat") LocalRef<ItemStack> selected, @Share("boatPosition") LocalRef<Vector> position,
            @Share(value = "keepStack", namespace = "felt:dispense-vehicle") LocalBooleanRef keepStack,
            @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        var item = CraftItemStack.asBukkitCopy(stack.copyWithCount(1));
        var event = new BlockDispenseEvent(CraftBlock.at(source.level(), source.pos()), item.clone(), new Vector(x, y + offset, z));
        if (!event.callEvent()) {
            cir.setReturnValue(DispenseResult.stoppingFailure());
            return null;
        }
        var selectedStack = CraftItemStack.asNMSCopy(event.getItem());
        if (!event.getItem().equals(item)) {
            var redirect = DispenseReplacement.redirect(source, stack, selectedStack);
            if (redirect != null) {
                cir.setReturnValue(redirect);
                return null;
            }
            keepStack.set(true);
        }
        EntityType<?> selectedType = TypedEntityData.getType(selectedStack);
        if (selectedType == null) {
            cir.setReturnValue(DispenseResult.stoppingFailure());
            return null;
        }
        selected.set(selectedStack);
        position.set(event.getVelocity());
        return original.call(selectedType, level, reason);
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;setInitialPos(DDD)V"))
    private void felt$setBoatPosition(AbstractBoat boat, double x, double y, double z, Operation<Void> original,
                                     @Share("boatPosition") LocalRef<Vector> selected) {
        var position = selected.get();
        original.call(boat, position.getX(), position.getY(), position.getZ());
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/EntityType;createDefaultStackConfig(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/PostSpawnProcessor;"))
    private PostSpawnProcessor<? extends Entity> felt$applySelectedBoat(Level level, ItemStack stack, LivingEntity user,
            Operation<PostSpawnProcessor<? extends Entity>> original, @Share("selectedBoat") LocalRef<ItemStack> selected) {
        return original.call(level, selected.get(), user);
    }
}
