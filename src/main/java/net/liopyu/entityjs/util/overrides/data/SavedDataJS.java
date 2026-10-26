package net.liopyu.entityjs.util.overrides.data;


import net.liopyu.entityjs.EntityJSMod;
import net.liopyu.entityjs.util.EntitySerializerType;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class SavedDataJS extends SavedData {
    public static final String ID = EntityJSMod.MOD_ID + "_synced";
    private static final Codec<SavedDataJS> CODEC = CompoundTag.CODEC.xmap(SavedDataJS::loadTag, SavedDataJS::saveTag);
    private static final SavedDataType<SavedDataJS> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(EntityJSMod.MOD_ID, "synced"), SavedDataJS::new, CODEC, DataFixTypes.LEVEL);
    private final Map<UUID, Map<String, Tag>> values = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> types = new HashMap<>();
    private final Set<String> migratedDimensions = new HashSet<>();

    public static SavedDataJS get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        SavedDataJS shared = getDimensionData(overworld);
        List<ServerLevel> pending = new ArrayList<>();
        for (ServerLevel source : level.getServer().getAllLevels()) {
            if (source != overworld && !shared.migratedDimensions.contains(source.dimension().toString())) {
                pending.add(source);
            }
        }
        pending.sort(Comparator.comparing(source -> source.dimension().toString()));
        for (ServerLevel source : pending) {
            shared.mergeLegacy(getDimensionData(source));
            shared.migratedDimensions.add(source.dimension().toString());
            shared.setDirty();
        }
        return shared;
    }

    private void mergeLegacy(SavedDataJS legacy) {
        for (var entity : legacy.values.entrySet()) {
            Map<String, Tag> destination = values.computeIfAbsent(entity.getKey(), key -> new HashMap<>());
            Map<String, Integer> legacyTypes = legacy.types.getOrDefault(entity.getKey(), Map.of());
            for (var entry : entity.getValue().entrySet()) {
                if (destination.containsKey(entry.getKey())) continue;
                destination.put(entry.getKey(), entry.getValue().copy());
                Integer type = legacyTypes.get(entry.getKey());
                if (type != null) {
                    types.computeIfAbsent(entity.getKey(), key -> new HashMap<>()).put(entry.getKey(), type);
                }
            }
        }
    }

    private static SavedDataJS getDimensionData(ServerLevel level) {
        migrateLegacyFile(level);
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private static void migrateLegacyFile(ServerLevel level) {
        Path worldRoot = level.getServer().getWorldPath(LevelResource.ROOT);
        Path dataFolder = DimensionType.getStorageFolder(level.dimension(), worldRoot).resolve("data");
        Path legacyFile = dataFolder.resolve(ID + ".dat");
        Path currentFile = TYPE.id().withSuffix(".dat").resolveAgainst(dataFolder);

        if (Files.exists(currentFile) || !Files.isRegularFile(legacyFile)) {
            return;
        }

        try {
            Files.createDirectories(currentFile.getParent());
            Files.copy(legacyFile, currentFile);
            EntityJSMod.LOGGER.info("Migrated EntityJS synced saved data from {} to {}; the legacy file was retained", legacyFile, currentFile);
        } catch (IOException exception) {
            EntityJSMod.LOGGER.warn("Could not migrate EntityJS synced saved data from {}; the legacy file was left untouched", legacyFile, exception);
        }
    }

    private static SavedDataJS loadTag(CompoundTag tag) {
        SavedDataJS d = new SavedDataJS();
        d.migratedDimensions.addAll(tag.getCompoundOrEmpty("migrated_dimensions").keySet());
        ListTag ents = tag.getListOrEmpty("entries");
        for (Tag t : ents) {
            CompoundTag c = (CompoundTag) t;
            UUID id = c.read("id", UUIDUtil.CODEC).orElse(null);
            if (id == null) continue;
            Map<String, Tag> vmap = new HashMap<>();
            Map<String, Integer> tmap = new HashMap<>();
            ListTag vals = c.getListOrEmpty("values");
            for (Tag vt : vals) {
                CompoundTag vc = (CompoundTag) vt;
                String name = vc.getStringOr("name", "");
                Tag v = vc.get("v");
                int type = vc.getIntOr("t", -1);
                boolean validType = type < 0 || EntitySerializerType.byOrdinal(type).isPresent();
                if (v != null && validType) vmap.put(name, v.copy());
                if (type >= 0 && validType) tmap.put(name, type);
            }
            d.values.put(id, vmap);
            d.types.put(id, tmap);
        }
        return d;
    }

    private CompoundTag saveTag() {
        CompoundTag out = new CompoundTag();
        ListTag ents = new ListTag();
        for (var e : values.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.store("id", UUIDUtil.CODEC, e.getKey());
            ListTag vals = new ListTag();
            Map<String, Integer> tmap = types.getOrDefault(e.getKey(), Map.of());
            for (var n : e.getValue().entrySet()) {
                CompoundTag vc = new CompoundTag();
                vc.putString("name", n.getKey());
                vc.put("v", n.getValue().copy());
                if (tmap.containsKey(n.getKey())) vc.putInt("t", tmap.get(n.getKey()));
                vals.add(vc);
            }
            c.put("values", vals);
            ents.add(c);
        }
        out.put("entries", ents);
        CompoundTag migrations = new CompoundTag();
        migratedDimensions.forEach(dimension -> migrations.putBoolean(dimension, true));
        out.put("migrated_dimensions", migrations);
        return out;
    }

    public Map<String, Tag> getAll(UUID id) {
        Map<String, Tag> m = values.get(id);
        if (m == null) return Map.of();
        Map<String, Tag> copy = new HashMap<>();
        m.forEach((k, v) -> copy.put(k, v.copy()));
        return copy;
    }

    public Map<String, Integer> getTypes(UUID id) {
        Map<String, Integer> m = types.get(id);
        if (m == null) return Map.of();
        return new HashMap<>(m);
    }

    public Tag get(UUID id, String name) {
        Map<String, Tag> m = values.get(id);
        if (m == null) return null;
        Tag t = m.get(name);
        return t == null ? null : t.copy();
    }

    public boolean has(UUID id, String name) {
        Map<String, Tag> m = values.get(id);
        return m != null && m.containsKey(name);
    }

    public void put(UUID id, String name, Tag v) {
        values.computeIfAbsent(id, k -> new HashMap<>()).put(name, v.copy());
        setDirty();
    }

    public void putWithType(UUID id, String name, Tag v, EntitySerializerType type) {
        values.computeIfAbsent(id, k -> new HashMap<>()).put(name, v.copy());
        types.computeIfAbsent(id, k -> new HashMap<>()).put(name, type.ordinal());
        setDirty();
    }

    public Optional<EntitySerializerType> getType(UUID id, String name) {
        Integer i = types.getOrDefault(id, Map.of()).get(name);
        return i == null ? Optional.empty() : EntitySerializerType.byOrdinal(i);
    }

    public void remove(UUID id, String name) {
        var m = values.get(id);
        if (m != null) m.remove(name);
        var tm = types.get(id);
        if (tm != null) tm.remove(name);
        setDirty();
    }
}