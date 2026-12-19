package gr1mly4memes.felt.mixin.core.world.level.levelgen.structure;

import ca.spottedleaf.moonrise.common.map.SynchronisedLong2BooleanMap;
import ca.spottedleaf.moonrise.common.map.SynchronisedLong2ObjectMap;
import gr1mly4memes.felt.mod.mixins.annotation.LoadIfMod;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

@Mixin(StructureCheck.class)
@LoadIfMod(modid = "moonrise", condition = LoadIfMod.ModCondition.ABSENT)
public abstract class MoonriseStructureCheckMixin {

    @Shadow @Final private RandomState randomState;
    @Shadow @Final @Mutable private LongSet chunksWithoutStartsInStorage;
    @Shadow private boolean canCreateStructure(ChunkPos pos, Structure structure) { throw new AssertionError(); }
    @Shadow private static Object2IntMap<Structure> deduplicateEmptyMap(Object2IntMap<Structure> starts) { throw new AssertionError(); }

    @Unique private static final int felt$CACHE_LIMIT = 50 * (2 * 100 + 1) * (2 * 100 + 1);
    @Unique private final SynchronisedLong2ObjectMap<Object2IntMap<Structure>> felt$loadedChunks = new SynchronisedLong2ObjectMap<>(felt$CACHE_LIMIT);
    @Unique private final ConcurrentHashMap<Structure, SynchronisedLong2BooleanMap> felt$featureChecks = new ConcurrentHashMap<>();
    @Unique private ThreadLocal<Climate.Sampler> felt$climateSamplers;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void felt$initCaches(CallbackInfo ci) {
        this.chunksWithoutStartsInStorage = LongSets.synchronize(this.chunksWithoutStartsInStorage);
        this.felt$climateSamplers = ThreadLocal.withInitial(
            () -> this.randomState.createClimateSampler(SamplerContext.builder().enableCaches().build()));
    }

    @Redirect(method = "checkStart", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;get(J)Ljava/lang/Object;"))
    private Object felt$getLoadedStructureStarts(Long2ObjectMap<?> vanilla, long key) {
        return this.felt$loadedChunks.get(key);
    }

    @Inject(method = "checkStart", cancellable = true, at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/level/levelgen/structure/StructureCheck;featureChecks:Ljava/util/Map;"))
    private void felt$checkFeatureChunk(ChunkPos pos, Structure structure, StructurePlacement placement,
                                       boolean requireUnreferenced, CallbackInfoReturnable<StructureCheckResult> cir) {
        boolean featureChunk = this.felt$featureChecks
            .computeIfAbsent(structure, ignored -> new SynchronisedLong2BooleanMap(felt$CACHE_LIMIT))
            .getOrCompute(pos.pack(), ignored -> this.canCreateStructure(pos, structure));
        cir.setReturnValue(featureChunk ? StructureCheckResult.CHUNK_LOAD_NEEDED : StructureCheckResult.START_NOT_PRESENT);
    }

    @Redirect(method = "canCreateStructure", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/level/levelgen/structure/StructureCheck;climateSampler:Lnet/minecraft/world/level/biome/Climate$Sampler;"))
    private Climate.Sampler felt$getClimateSampler(StructureCheck instance) {
        return this.felt$climateSamplers.get();
    }

    /**
     * @author Felt
     * @reason Publish loaded structure starts safely across Moonrise workers.
     */
    @Overwrite
    private void storeFullResults(long key, Object2IntMap<Structure> starts) {
        this.felt$loadedChunks.put(key, deduplicateEmptyMap(starts));
        this.felt$featureChecks.values().forEach(cache -> cache.remove(key));
        this.chunksWithoutStartsInStorage.remove(key);
    }

    @Redirect(method = "incrementReference", at = @At(value = "INVOKE",
        target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;compute(JLjava/util/function/BiFunction;)Ljava/lang/Object;"))
    private Object felt$incrementReference(Long2ObjectMap<Object2IntMap<Structure>> vanilla, long key,
                                          BiFunction<Long, Object2IntMap<Structure>, Object2IntMap<Structure>> increment) {
        // Readers may hold the previous map after releasing the cache lock.
        return this.felt$loadedChunks.compute(key, (pos, counts) ->
            increment.apply(pos, counts == null ? null : new Object2IntOpenHashMap<>(counts)));
    }
}
