package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import gr1mly4memes.felttools.mixin.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.FillBucketDispenseBehavior;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.util.DummyLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FillBucketDispenseBehavior.class)
public abstract class FillBucketDispenseBehaviorMixin {
    @Decorate(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack felt$allowPickup(BucketPickup pickup, LivingEntity user, LevelAccessor level, BlockPos pos,
                                      BlockState state, @Local(ordinal = 0) BlockSource source,
                                      @Local(ordinal = 0) ItemStack dispensed) throws Throwable {
        ItemStack probe = pickup.pickupBlock(user, DummyLevelAccessor.INSTANCE, pos, state);
        if (probe.isEmpty()) {
            return probe;
        }
        var result = CraftEventFactory.handleBlockDispenseEvent(source, pos, dispensed, (DispenseBehavior) this);
        if (result != null) {
            return (ItemStack) DecorationOps.cancel().invoke(result);
        }
        return (ItemStack) DecorationOps.callsite().invoke(pickup, user, level, pos, state);
    }
}
