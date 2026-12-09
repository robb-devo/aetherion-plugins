package de.aetherion.mining.lullveins;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/**
 * Lullveins: the whole hollow sphere comes from {@link LullShape}, chunk by chunk. No vanilla terrain, caves,
 * decorations, structures or mobs. Heaven (upper half) sits in an End biome, Hell (lower half) in Nether Wastes:
 * neither has ambient particles.
 */
public final class LullGenerator extends ChunkGenerator {

    private final BlockData[] heaven;
    private final BlockData[] hell;

    public LullGenerator() {
        this.heaven = palette(LullShape.HEAVEN);
        this.hell = palette(LullShape.HELL);
    }

    /** The block a shape code stands for in a district; null for air and unknown codes. */
    BlockData block(boolean inHeaven, short code) {
        BlockData[] palette = inHeaven ? heaven : hell;
        return code < 0 || code >= palette.length ? null : palette[code];
    }

    private static BlockData[] palette(String[] names) {
        BlockData[] out = new BlockData[names.length];
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (name == null || i == LullShape.Code.AIR) {
                continue;
            }
            try {
                out[i] = Bukkit.createBlockData(name);
            } catch (IllegalArgumentException ex) {
                out[i] = Bukkit.createBlockData("minecraft:stone");
            }
        }
        return out;
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        if (!LullShape.chunkInside(chunkX, chunkZ)) {
            return;
        }
        int min = data.getMinHeight();
        int max = data.getMaxHeight();
        LullShape.paintChunk(chunkX, chunkZ, (lx, y, lz, code) -> {
            if (code == LullShape.Code.AIR || y < min || y >= max) {
                return;
            }
            BlockData block = (y >= LullShape.CY ? heaven : hell)[code];
            if (block != null) {
                data.setBlock(lx, y, lz, block);
            }
        });
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return Lullveins.spawnPoint(world);
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return y >= LullShape.CY ? Biome.THE_END : Biome.NETHER_WASTES;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.THE_END, Biome.NETHER_WASTES);
            }
        };
    }
}
