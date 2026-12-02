package gr1mly4memes.felt.mixin.core.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gr1mly4memes.felt.bridge.core.world.level.WorldBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DriedGhastBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DriedGhastBlock.class)
public abstract class DriedGhastBlockMixin {
    @Inject(method = "tickWaterlogged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),
        cancellable = true)
    private void felt$hydrate(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        BlockState next = state.cycle(DriedGhastBlock.HYDRATION_LEVEL);
        if (!CraftEventFactory.handleBlockGrowEvent(level, pos, next, Block.UPDATE_CLIENTS)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "tickWaterlogged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean felt$skipAppliedHydration(ServerLevel level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        return true;
    }

    @Inject(method = "tickWaterlogged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/DriedGhastBlock;spawnGhastling(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"),
        cancellable = true)
    private void felt$fadeBeforeHatching(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CraftEventFactory.callBlockFadeEvent(level, pos, state.getFluidState().createLegacyBlock()).isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "spawnGhastling", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private void felt$rehydrationReason(ServerLevel level, BlockPos pos, BlockState state, CallbackInfo ci) {
        ((WorldBridge) level).bridge$pushAddEntityReason(CreatureSpawnEvent.SpawnReason.REHYDRATION);
    }
}
