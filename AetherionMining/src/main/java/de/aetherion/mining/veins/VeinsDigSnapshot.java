package de.aetherion.mining.veins;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

public final class VeinsDigSnapshot {
    private static final int MAGIC = -1367534078;
    private static final int VERSION = 2;

    private VeinsDigSnapshot() {
    }

    public static File file(File dataFolder) {
        return new File(dataFolder, "veins-dig-snapshot.bin.gz");
    }

    public static void save(File dataFolder, List<Entry> entries) throws IOException {
        if (dataFolder == null) {
            return;
        }
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            throw new IOException("Cannot create " + String.valueOf(dataFolder));
        }
        File target = VeinsDigSnapshot.file(dataFolder);
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(target))));){
            out.writeInt(-1367534078);
            out.writeInt(2);
            out.writeInt(entries.size());
            for (Entry entry : entries) {
                out.writeInt(entry.x);
                out.writeInt(entry.y);
                out.writeInt(entry.z);
                out.writeUTF(entry.data.getAsString());
            }
        }
    }

    public static final class Entry {
        public final int x;
        public final int y;
        public final int z;
        public final BlockData data;

        public Entry(int x, int y, int z, BlockData data) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.data = data;
        }

        public static Entry of(Block block) {
            return new Entry(block.getX(), block.getY(), block.getZ(), block.getBlockData().clone());
        }

        public static Entry of(int x, int y, int z, Material material) {
            return new Entry(x, y, z, material.createBlockData());
        }
    }
}
