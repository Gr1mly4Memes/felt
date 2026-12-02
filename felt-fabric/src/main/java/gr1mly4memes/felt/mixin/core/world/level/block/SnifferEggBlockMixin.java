package gr1mly4memes.felt.mixin.core.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import gr1mly4memes.felt.bridge.core.world.level.WorldBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnifferEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnifferEggBlock.class)
public abstract class SnifferEggBlockMixin {
    @Shadow @Final private static int REGULAR_HATCH_TIME_TICKS;
    @Shadow @Final private static int BOOSTED_HATCH_TIME_TICKS;
    @Shadow @Final private static int RANDOM_HATCH_OFFSET_TICKS;

    @ModifyVariable(method = "onPlace", at = @At("STORE"), index = 7)
    private int felt$configuredHatchTime(int vanillaTime, @Local(argsOnly = true) Level level, @Local(index = 6) boolean boosted) {
        return level instanceof ServerLevel server ? felt$hatchTime(server, boosted) : vanillaTime;
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),
        cancellable = true)
    private void felt$advanceEgg(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!CraftEventFactory.handleBlockGrowEvent(level, pos, state.cycle(SnifferEggBlock.HATCH), Block.UPDATE_CLIENTS)) {
            this.felt$rescheduleEgg(level, pos);
            ci.cancel();
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean felt$skipAppliedGrowth(ServerLevel level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        return true;
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),
        cancellable = true)
    private void felt$fadeBeforeHatching(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CraftEventFactory.callBlockFadeEvent(level, pos, state.getFluidState().createLegacyBlock()).isCancelled()) {
            this.felt$rescheduleEgg(level, pos);
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private void felt$eggSpawnReason(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        ((WorldBridge) level).bridge$pushAddEntityReason(CreatureSpawnEvent.SpawnReason.EGG);
    }

    @Unique
    private static int felt$hatchTime(ServerLevel level, boolean boosted) {
        var config = ((WorldBridge) level).bridge$paperConfig().entities.sniffer;
        return boosted ? config.boostedHatchTime.or(BOOSTED_HATCH_TIME_TICKS) : config.hatchTime.or(REGULAR_HATCH_TIME_TICKS);
    }

    @Unique
    private void felt$rescheduleEgg(ServerLevel level, BlockPos pos) {
        int hatchTime = felt$hatchTime(level, SnifferEggBlock.hatchBoost(level, pos));
        level.scheduleTick(pos, (SnifferEggBlock) (Object) this, hatchTime / 3 + level.getRandom().nextInt(RANDOM_HATCH_OFFSET_TICKS));
    }
}
