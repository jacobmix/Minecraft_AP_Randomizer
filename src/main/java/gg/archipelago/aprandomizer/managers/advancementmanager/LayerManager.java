package gg.archipelago.aprandomizer.managers.advancementmanager;

import gg.archipelago.aprandomizer.APRandomizer;
import gg.archipelago.aprandomizer.APStorage.APMCData;
import gg.archipelago.aprandomizer.capability.data.WorldData;
import gg.archipelago.aprandomizer.common.Utils.Utils;
import gg.archipelago.aprandomizer.managers.FossilManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

@Mod.EventBusSubscriber
public class LayerManager {

    private static final Set<Integer> checkLayers = new HashSet<>();

    // Stores cleared (chunkIndex * 192 + layerIndex) keys
    private static final Set<Long> clearedLayers = new HashSet<>();

    public static final long START_INDEX = 50000;
    private static final long ITEM_SHOP_START_ID = 54800;
    private static final int ITEM_SHOP_COUNT = 27;

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        int chunkCount = APRandomizer.getMaxChunks();
        int side = APRandomizer.getChunkSide();

        for (int y : checkLayers) {
            Level overWorld = APRandomizer.server.getLevel(Level.OVERWORLD);
            assert overWorld != null;

            // Check only chunks that actually exist (matching generation order: outer cz, inner cx)
            int chunkIndex = 0;
            for (int cz = 0; cz < side && chunkIndex < chunkCount; cz++) {
                for (int cx = 0; cx < side && chunkIndex < chunkCount; cx++) {
                    long key = (long) chunkIndex * 192 + (y + 63);

                    if (clearedLayers.contains(key)) {
                        chunkIndex++;
                        continue;
                    }

                    boolean allAir = true;
                    int ox = cx * 16;
                    int oz = cz * 16;

                    checkBlock:
                    for (int x = ox; x < ox + 16; x++) {
                        for (int z = oz; z < oz + 16; z++) {
                            BlockPos blockPos = new BlockPos(x, y, z);
                            BlockState block = overWorld.getBlockState(blockPos);
                            if (!block.isAir()) {
                                allAir = false;
                                break checkBlock;
                            }
                        }
                    }

                    if (allAir) {
                        clearedLayers.add(key);
                        if (chunkCount == 1) {
                            Utils.sendTitleToAll(Component.literal("Layer " + y + " clear!"), Component.empty(), 0, 20, 0);
                        } else {
                            Utils.sendTitleToAll(Component.literal("Chunk " + chunkIndex + " Layer " + y + " clear!"), Component.empty(), 0, 20, 0);
                        }
                        // Play level up sound when layer is cleared
                        Utils.PlaySoundToAll(SoundEvents.PLAYER_LEVELUP);
                        APRandomizer.getGoalManager().updateGoal(true);
                        APRandomizer.getAP().checkLocation(START_INDEX + key);
                    }
                    chunkIndex++;
                }
            }
        }
        checkLayers.clear();
    }

    public void addLayerCheck(int y) {
        if (y <= 128) {
            checkLayers.add(y);
        }
    }

    public void setCheckedLayers(Set<Long> locations) {
        clearedLayers.clear();
        for (Long location : locations) {
            // location is the AP location ID; key = locationID - START_INDEX
            clearedLayers.add(location - START_INDEX);
        }
    }

    // Applies locations checked outside the game (release, collect, /send_location).
    public void clearLayersFromServer(Collection<Long> locations) {
        MinecraftServer server = APRandomizer.getServer();
        if (server == null || locations == null) return;
        List<Long> ids = new ArrayList<>(locations);

        server.execute(() -> {
            ServerLevel overWorld = server.getLevel(Level.OVERWORLD);
            if (overWorld == null) return;
            WorldData worldData = APRandomizer.worldData;
            int chunkCount = APRandomizer.getMaxChunks();
            int side = APRandomizer.getChunkSide();
            int removed = 0;
            int fossils = 0;
            int shopSlots = 0;
            boolean clearLayers = isRemoteClearEnabled();

            for (long id : ids) {
                if (id >= ITEM_SHOP_START_ID && id < ITEM_SHOP_START_ID + ITEM_SHOP_COUNT) {
                    int shopIndex = (int) (id - ITEM_SHOP_START_ID);
                    if (worldData != null && !worldData.isShopLocationPurchased(shopIndex)) {
                        worldData.markShopLocationPurchased(shopIndex);
                        shopSlots++;
                    }
                    continue;
                }
                if (!clearLayers) continue;
                long key = id - START_INDEX;
                if (key < 0 || key >= (long) chunkCount * 192) continue;

                int chunkIndex = (int) (key / 192);
                int y = (int) (key % 192) - 63;
                int ox = (chunkIndex % side) * 16;
                int oz = (chunkIndex / side) * 16;

                boolean changed = false;
                for (int x = ox; x < ox + 16; x++) {
                    for (int z = oz; z < oz + 16; z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (overWorld.getBlockState(pos).isAir()) continue;
                        if (collectFossil(worldData, pos)) fossils++;
                        overWorld.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        changed = true;
                    }
                }
                clearedLayers.add(key);
                if (changed) removed++;
            }

            if (removed > 0) {
                Utils.sendMessageToAll(removed + " layer(s) cleared by the Archipelago server.");
            }
            if (fossils > 0 && worldData != null) {
                Utils.sendMessageToAll("§a" + fossils + " fossil(s) recovered from cleared layers. §7Balance: §e"
                    + worldData.getFossilBalance());
            }
            if (shopSlots > 0) {
                Utils.sendMessageToAll("§7" + shopSlots + " shop item(s) already sent by the Archipelago server.");
            }
            if (fossils > 0 || shopSlots > 0) {
                server.saveEverything(true, true, true);
            }
            APRandomizer.getGoalManager().updateGoal(true);
        });
    }

    public static boolean isRemoteClearEnabled() {
        WorldData worldData = APRandomizer.worldData;
        if (worldData != null && worldData.getClearRemoteLayersOverride() != null) {
            return worldData.getClearRemoteLayersOverride();
        }
        APMCData apmc = APRandomizer.getApmcData();
        return apmc == null || apmc.clear_remotely_checked_layers;
    }

    // Credits a fossil about to be erased, since the orphan check only sees fossils near players.
    private static boolean collectFossil(WorldData worldData, BlockPos pos) {
        if (worldData == null) return false;
        long posLong = pos.asLong();
        if (!worldData.isFossilPosition(posLong) || worldData.isFossilCollected(posLong)) return false;
        FossilManager.killShulkersAt(pos);
        worldData.markFossilCollected(posLong);
        worldData.addFossils(1);
        return true;
    }

    public int getFinishedAmount() {
        return clearedLayers.size();
    }
}
