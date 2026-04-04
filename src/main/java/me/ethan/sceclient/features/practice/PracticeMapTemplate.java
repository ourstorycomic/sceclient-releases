package me.ethan.sceclient.features.practice;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles capturing, saving, loading and pasting practice arena templates.
 */
public class PracticeMapTemplate {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class RelativeBlock {
        public int x, y, z;
        public String blockId;
        public int meta;

        public RelativeBlock(int x, int y, int z, String blockId, int meta) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.meta = meta;
        }
    }

    private final List<RelativeBlock> blocks = new ArrayList<>();

    public void capture(World world, BlockPos center, int radius) {
        blocks.clear();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = center.add(x, y, z);
                    IBlockState state = world.getBlockState(pos);
                    if (!world.isAirBlock(pos)) {
                        String id = Block.blockRegistry.getNameForObject(state.getBlock()).toString();
                        int meta = state.getBlock().getMetaFromState(state);
                        blocks.add(new RelativeBlock(x, y, z, id, meta));
                    }
                }
            }
        }
    }

    public void paste(World world, BlockPos center) {
        for (RelativeBlock rb : blocks) {
            Block block = Block.getBlockFromName(rb.blockId);
            if (block != null) {
                IBlockState state = block.getStateFromMeta(rb.meta);
                world.setBlockState(center.add(rb.x, rb.y, rb.z), state, 2);
            }
        }
    }

    public void pasteRotated180(World world, BlockPos center) {
        for (RelativeBlock rb : blocks) {
            Block block = Block.getBlockFromName(rb.blockId);
            if (block != null) {
                // Flip X and Z for 180 degree rotation
                int rx = -rb.x;
                int rz = -rb.z;
                
                // Meta flip for rotation (basic support for 180 degree flip)
                int meta = rb.meta;
                if (block instanceof net.minecraft.block.BlockStairs) {
                    // 0: East, 1: West, 2: South, 3: North
                    if (meta == 0) meta = 1; else if (meta == 1) meta = 0;
                    else if (meta == 2) meta = 3; else if (meta == 3) meta = 2;
                } else if (block instanceof net.minecraft.block.BlockDirectional || block instanceof net.minecraft.block.BlockChest) {
                    // Handle directional blocks (facing)
                    if (meta == 2) meta = 3; else if (meta == 3) meta = 2;
                    else if (meta == 4) meta = 5; else if (meta == 5) meta = 4;
                }

                IBlockState state = block.getStateFromMeta(meta);
                world.setBlockState(center.add(rx, rb.y, rz), state, 2);
            }
        }
    }

    public void saveToDisk(File file) {
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            GSON.toJson(this, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static PracticeMapTemplate loadFromResource(ResourceLocation resource) {
        try {
            InputStream is = Minecraft.getMinecraft().getResourceManager().getResource(resource).getInputStream();
            Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
            return GSON.fromJson(reader, PracticeMapTemplate.class);
        } catch (Exception e) {
            return null;
        }
    }
    
    public static PracticeMapTemplate loadFromDisk(File file) {
        if (!file.exists()) return null;
        try (Reader reader = new FileReader(file)) {
            return GSON.fromJson(reader, PracticeMapTemplate.class);
        } catch (IOException e) {
            return null;
        }
    }

    public List<RelativeBlock> getBlocks() {
        return blocks;
    }
}
