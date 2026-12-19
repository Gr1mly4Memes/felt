package gr1mly4memes.felt.mixin.core.world.level.levelgen;

import gr1mly4memes.felt.bridge.core.world.level.LevelAccessorBridge;
import gr1mly4memes.felt.bridge.core.world.level.levelgen.NoiseBasedChunkGeneratorBridge;
import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import gr1mly4memes.felttools.mixin.Local;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import gr1mly4memes.felt.mod.server.worldgen.TerrainGenerationContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.bukkit.craftbukkit.generator.CustomChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin implements NoiseBasedChunkGeneratorBridge {

    @Unique
    private final ThreadLocal<CustomChunkGenerator> felt$customGenerator = new ThreadLocal<>();

    @Override
    public CompletableFuture<ChunkAccess> bridge$buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
            StructureManager structureManager, WorldGenRegion carverBiomeRegion,
            Set<Holder<Biome>> possibleBiomes, CustomChunkGenerator customGenerator) {
        CustomChunkGenerator previous = this.felt$customGenerator.get();
        this.felt$customGenerator.set(customGenerator);
        try {
            return ((NoiseBasedChunkGenerator) (Object) this).buildTerrain(chunk, blender, randomState,
                structureManager, carverBiomeRegion, possibleBiomes);
        } finally {
            this.felt$restoreGenerator(previous);
        }
    }

    @Unique
    private void felt$restoreGenerator(CustomChunkGenerator previous) {
        if (previous == null) {
            this.felt$customGenerator.remove();
        } else {
            this.felt$customGenerator.set(previous);
        }
    }

    @Decorate(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;supplyAsync(Ljava/util/function/Supplier;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"), require = 1, allow = 1)
    private CompletableFuture<ChunkAccess> felt$carryGenerator(Supplier<ChunkAccess> work, Executor executor) throws Throwable {
        CustomChunkGenerator generator = this.felt$customGenerator.get();
        Supplier<ChunkAccess> wrapped = work;
        if (generator != null) {
            wrapped = () -> {
                CustomChunkGenerator previous = this.felt$customGenerator.get();
                this.felt$customGenerator.set(generator);
                try {
                    return work.get();
                } finally {
                    this.felt$restoreGenerator(previous);
                }
            };
        }
        return (CompletableFuture<ChunkAccess>) DecorationOps.callsite().invoke(wrapped, io.papermc.paper.FeatureHooks.getWorldgenExecutor());
    }

    @Decorate(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;completedFuture(Ljava/lang/Object;)Ljava/util/concurrent/CompletableFuture;"), require = 1, allow = 1)
    private CompletableFuture<ChunkAccess> felt$emptyTerrain(Object value) throws Throwable {
        CompletableFuture<ChunkAccess> original = (CompletableFuture<ChunkAccess>) DecorationOps.callsite().invoke(value);
        CustomChunkGenerator generator = this.felt$customGenerator.get();
        if (generator == null) {
            return original;
        }
        return original.thenApplyAsync(chunk -> {
            generator.fillFromNoise(chunk);
            generator.buildSurface(chunk);
            generator.applyCarvers(chunk);
            return chunk;
        }, io.papermc.paper.FeatureHooks.getWorldgenExecutor());
    }

    @Decorate(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;",
        at = @At(value = "NEW", target = "(Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/densityfunction/DensitySamplerSet;Lnet/minecraft/world/level/levelgen/densityfunction/DensityVolume;Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;Lnet/minecraft/world/level/biome/BiomeResolver;Ljava/util/Set;)Lnet/minecraft/world/level/levelgen/ChunkTerrainBuilder;"),
        require = 1, allow = 1)
    private ChunkTerrainBuilder felt$terrainContext(RandomState random, DensitySamplerSet samplers, DensityVolume volume,
            MaterialRule rule, BiomeResolver biomes, Set<Holder<Biome>> possibleBiomes,
            @Local(ordinal = 0) StructureManager structures, @Local(ordinal = 0) ChunkAccess chunk) throws Throwable {
        Level level = ((LevelAccessorBridge) structures.level).bridge$getMinecraftWorld();
        CustomChunkGenerator generator = this.felt$customGenerator.get();
        MaterialRule effectiveRule = generator == null || generator.shouldGenerateSurface(chunk)
            ? rule : MaterialRules.sequence();
        try (var context = TerrainGenerationContext.open(level)) {
            return (ChunkTerrainBuilder) DecorationOps.callsite().invoke(random, samplers, volume, effectiveRule, biomes, possibleBiomes);
        }
    }

    @Decorate(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;generateCarvingMask(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/biome/NoiseBiomeResolver;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/VerticalAnchor$Context;)Lnet/minecraft/world/level/chunk/CarvingMask;"),
        require = 1, allow = 1)
    private CarvingMask felt$shouldGenerateCarvers(NoiseBasedChunkGenerator self, ChunkAccess chunk, Blender blender,
            RandomState random, WorldGenRegion region, NoiseBiomeResolver biomes, LevelHeightAccessor height,
            VerticalAnchor.Context verticalAnchors) throws Throwable {
        CustomChunkGenerator generator = this.felt$customGenerator.get();
        if (generator != null && !generator.shouldGenerateCaves(chunk)) {
            return null;
        }
        return (CarvingMask) DecorationOps.callsite().invoke(self, chunk, blender, random, region, biomes, height, verticalAnchors);
    }

    @Decorate(method = "buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/ChunkTerrainBuilder;fillChunk(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseChunk;Lnet/minecraft/world/level/chunk/CarvingMask;)V"),
        require = 1, allow = 1)
    private void felt$fillTerrain(ChunkTerrainBuilder builder, ChunkAccess chunk, NoiseChunk noise, CarvingMask mask) throws Throwable {
        CustomChunkGenerator generator = this.felt$customGenerator.get();
        if (generator == null || generator.shouldGenerateNoise(chunk)) {
            DecorationOps.callsite().invoke(builder, chunk, noise, mask);
        }
        if (generator != null) {
            generator.fillFromNoise(chunk);
            generator.buildSurface(chunk);
            generator.applyCarvers(chunk);
        }
    }
}