package com.lion.illagerscouts.state;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/// Keyed by bell position, so a village holds at most one forecast.
public final class ScoutForecastState extends SavedData {
    public static final String ID = "illager_scouts";
    private static final SavedDataType<ScoutForecastState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ID, ID),
            ScoutForecastState::new,
            CompoundTag.CODEC.xmap(ScoutForecastState::fromNbt, state -> state.writeNbt(new CompoundTag())),
            null
    );

    private final Map<Long, Forecast> forecasts = new HashMap<>();

    /// A missing mapTarget means no outpost search yet. The search runs when a player kills the scout.
    public record Forecast(long dueTick, UUID scoutUuid, long scoutPost, @Nullable Long mapTarget) {}

    public static ScoutForecastState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world.getServer().overworld(), TYPE, ID);
    }

    public boolean has(long bellPos) {
        return forecasts.containsKey(bellPos);
    }

    public Forecast get(long bellPos) {
        return forecasts.get(bellPos);
    }

    public void put(long bellPos, Forecast forecast) {
        forecasts.put(bellPos, forecast);
        setDirty();
    }

    public void remove(long bellPos) {
        if (forecasts.remove(bellPos) != null) {
            setDirty();
        }
    }

    public void removeForScout(UUID scoutUuid) {
        Iterator<Map.Entry<Long, Forecast>> iterator = forecasts.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().scoutUuid().equals(scoutUuid)) {
                iterator.remove();
                setDirty();
            }
        }
    }

    @Nullable
    public Forecast findByScoutUuid(UUID scoutUuid) {
        for (Forecast forecast : forecasts.values()) {
            if (forecast.scoutUuid().equals(scoutUuid)) {
                return forecast;
            }
        }
        return null;
    }

    public Map<Long, Forecast> snapshot() {
        return Map.copyOf(forecasts);
    }

    private static ScoutForecastState fromNbt(CompoundTag nbt) {
        ScoutForecastState state = new ScoutForecastState();
        ListTag list = nbt.getListOrEmpty("Forecasts");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompoundOrEmpty(i);
            Optional<UUID> scoutUuid = entry.read("ScoutUuid", UUIDUtil.CODEC);

            if (entry.getLong("Bell").isEmpty() || entry.getLong("Due").isEmpty()
                    || scoutUuid.isEmpty() || entry.getLong("Post").isEmpty()) {
                continue;
            }

            Long mapTarget = entry.getLong("MapTarget").orElse(null);
            state.forecasts.put(
                    entry.getLong("Bell").get(),
                    new Forecast(entry.getLong("Due").get(), scoutUuid.get(), entry.getLong("Post").get(), mapTarget)
            );
        }
        return state;
    }

    public CompoundTag writeNbt(CompoundTag nbt) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, Forecast> entry : forecasts.entrySet()) {
            CompoundTag entryNbt = new CompoundTag();
            entryNbt.putLong("Bell", entry.getKey());
            entryNbt.putLong("Due", entry.getValue().dueTick());
            entryNbt.store("ScoutUuid", UUIDUtil.CODEC, entry.getValue().scoutUuid());
            entryNbt.putLong("Post", entry.getValue().scoutPost());

            if (entry.getValue().mapTarget() != null) {
                entryNbt.putLong("MapTarget", entry.getValue().mapTarget());
            }

            list.add(entryNbt);
        }
        nbt.put("Forecasts", list);
        return nbt;
    }
}
