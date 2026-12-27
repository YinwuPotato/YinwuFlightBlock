package org.yinwu.flightblock.flight;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yinwu.flightblock.YinwuFlightBlockPlugin;
import org.yinwu.flightblock.config.ConfigManager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class FlightBlockManager {

    private final YinwuFlightBlockPlugin plugin;
    private final ConfigManager config;
    private final Set<FlightBlockPos> blocks = ConcurrentHashMap.newKeySet();
    private final Map<FlightBlockPos, Boolean> showRange = new ConcurrentHashMap<>();
    private volatile Material blockMaterial;
    private final Set<FlightBlockPos> tracked = java.util.Collections.unmodifiableSet(blocks);
    private final java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean dirty = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean loaded;

    public FlightBlockManager(YinwuFlightBlockPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.blockMaterial = config.blockMaterial();
    }

    public void load() {
        File file = file();
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            if (file.exists()) yaml.load(file);
            if (yaml.contains("blocks") && (!yaml.isList("blocks")
                    || yaml.getMapList("blocks").size() != yaml.getList("blocks").size())) {
                plugin.getLogger().severe("flightblocks.yml 的 blocks 格式无效，已停止加载并保护原文件。");
                return;
            }
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            plugin.getLogger().log(Level.SEVERE, "读取 flightblocks.yml 失败，已停止加载并保护原文件。", ex);
            return;
        }
        for (Map<?, ?> entry : yaml.getMapList("blocks")) {
            try {
                UUID world = UUID.fromString(String.valueOf(entry.get("world")));
                int x = ((Number) entry.get("x")).intValue();
                int y = ((Number) entry.get("y")).intValue();
                int z = ((Number) entry.get("z")).intValue();
                boolean range = Boolean.parseBoolean(String.valueOf(entry.get("show-range")));
                FlightBlockPos pos = new FlightBlockPos(world, x, y, z);
                blocks.add(pos);
                if (range) showRange.put(pos, true);
            } catch (Exception e) {
                plugin.getLogger().severe("飞行方块记录无效，已停止加载并保护原文件: " + entry);
                return;
            }
        }
        loaded = true;
        plugin.getLogger().info("已加载 " + blocks.size() + " 个飞行方块");
    }

    // 多个区域可同时变动方块，合并待写任务。停服同步保存与后台写互斥。
    private void requestSave() {
        dirty.set(true);
        if (!loaded || !queued.compareAndSet(false, true)) return;
        plugin.scheduler().async(() -> {
            try {
                while (dirty.getAndSet(false)) save();
            } finally {
                queued.set(false);
                if (dirty.get()) requestSave();
            }
        });
    }

    public boolean isLoaded() {
        return loaded;
    }

    public synchronized void save() {
        if (!loaded) return;
        File file = file();
        YamlConfiguration yaml = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (FlightBlockPos pos : snapshot()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("world", pos.world().toString());
            entry.put("x", pos.x());
            entry.put("y", pos.y());
            entry.put("z", pos.z());
            entry.put("show-range", showRange.getOrDefault(pos, false));
            list.add(entry);
        }
        yaml.set("blocks", list);
        try {
            var temp = file.toPath().resolveSibling(file.getName() + ".tmp");
            yaml.save(temp.toFile());
            try {
                java.nio.file.Files.move(temp, file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                java.nio.file.Files.move(temp, file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "保存飞行方块数据失败", e);
        }
    }

    private File file() {
        return new File(plugin.getDataFolder(), "flightblocks.yml");
    }

    public void add(FlightBlockPos pos, boolean range) {
        blocks.add(pos);
        if (range) showRange.put(pos, true);
        requestSave();
    }

    public void remove(FlightBlockPos pos) {
        blocks.remove(pos);
        showRange.remove(pos);
        requestSave();
    }

    public void setShowRange(FlightBlockPos pos, boolean on) {
        if (!blocks.contains(pos)) return;
        if (on) {
            showRange.put(pos, true);
        } else {
            showRange.remove(pos);
        }
        requestSave();
    }

    /** 高频扫描只读并发视图，避免每名玩家每轮复制整个集合。 */
    Set<FlightBlockPos> trackedBlocks() {
        return tracked;
    }

    public Set<FlightBlockPos> snapshot() {
        return Set.copyOf(blocks);
    }

    public boolean isTracked(FlightBlockPos pos) {
        return blocks.contains(pos);
    }

    public boolean isShowingRange(FlightBlockPos pos) {
        return showRange.getOrDefault(pos, false);
    }

    public boolean anyShowingRange() {
        return !showRange.isEmpty();
    }

    public Material blockMaterial() {
        return blockMaterial;
    }

    /** 周期验证：方块材质不匹配则移除（覆盖爆炸/活塞等不触发 BlockBreakEvent 的破坏）。 */
    public void validateAll() {
        for (FlightBlockPos pos : snapshot()) {
            Location loc = pos.toLocation();
            if (loc == null) continue;
            Bukkit.getRegionScheduler().run(plugin, loc, task -> {
                World world = loc.getWorld();
                if (!world.isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) return;
                if (world.getBlockAt(loc).getType() != blockMaterial) remove(pos);
            });
        }
    }

    public void reload() {
        blockMaterial = config.blockMaterial();
        validateAll();
    }
}
