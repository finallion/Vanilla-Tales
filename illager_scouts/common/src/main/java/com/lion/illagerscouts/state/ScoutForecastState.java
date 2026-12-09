package com.lion.illagerscouts.state;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/// Keyed by bell position, so a village holds at most one forecast.
public final class ScoutForecastState extends PersistentState {
    public static final String ID = "illager_scouts";
    private static final PersistentStateType<ScoutForecastState> TYPE = new PersistentStateType<>(
            ID,
            context -> new ScoutForecastState(),
            context -> NbtCompound.CODEC.xmap(
                    nbt -> ScoutForecastState.fromNbt(nbt, context.getWorldOrThrow().getRegistryManager()),
                    state -> state.writeNbt(new NbtCompound(), context.getWorldOrThrow().getRegistryManager())
            ),
            null
    );

    private final Map<Long, Forecast> forecasts = new HashMap<>();

    /// A missing mapTarget means no outpost search yet. The search runs when a player kills the scout.
    public record Forecast(long dueTick, UUID scoutUuid, long scoutPost, @Nullable Long mapTarget) {}

    public static ScoutForecastState get(ServerWorld world) {
        return world.getServer().getOverworld().getPersistentStateManager().getOrCreate(TYPE);
    }

    public boolean has(long bellPos) {
        return forecasts.containsKey(bellPos);
    }

    public Forecast get(long bellPos) {
        return forecasts.get(bellPos);
    }

    public void put(long bellPos, Forecast forecast) {
        forecasts.put(bellPos, forecast);
        markDirty();
    }

    public void remove(long bellPos) {
        if (forecasts.remove(bellPos) != null) {
            markDirty();
        }
    }

    public void removeForScout(UUID scoutUuid) {
        Iterator<Map.Entry<Long, Forecast>> iterator = forecasts.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().scoutUuid().equals(scoutUuid)) {
                iterator.remove();
                markDirty();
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

    private static ScoutForecastState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        ScoutForecastState state = new ScoutForecastState();
        NbtList list = nbt.getListOrEmpty("Forecasts");
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompoundOrEmpty(i);
            Optional<UUID> scoutUuid = entry.get("ScoutUuid", Uuids.INT_STREAM_CODEC);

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

    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        NbtList list = new NbtList();
        for (Map.Entry<Long, Forecast> entry : forecasts.entrySet()) {
            NbtCompound entryNbt = new NbtCompound();
            entryNbt.putLong("Bell", entry.getKey());
            entryNbt.putLong("Due", entry.getValue().dueTick());
            entryNbt.put("ScoutUuid", Uuids.INT_STREAM_CODEC, entry.getValue().scoutUuid());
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
