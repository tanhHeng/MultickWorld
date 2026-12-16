package com.multickworld.compat;

//? if <1.20 {
/*import com.multickworld.world.ChildServer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

// Field names and descriptors must match Carpet's TickSpeed in both runtime namespaces.
public final class CarpetTickState {
    private static final CarpetTickState MAIN = new CarpetTickState();
    private static final ThreadLocal<CarpetTickState> CHILD = ThreadLocal.withInitial(CarpetTickState::new);

    public float tickrate = 20.0f;
    public float mspt = 50.0f;
    public long time_bias;
    public long time_warp_start_time;
    public long time_warp_scheduled_ticks;
    public ServerPlayer time_advancerer;
    public String tick_warp_callback;
    public CommandSourceStack tick_warp_sender;
    public int player_active_timeout;
    public boolean process_entities = true;
    public boolean deepFreeze;
    public boolean is_paused;
    public boolean is_superHot;
    public final Map<String, BiConsumer<String, Float>> tickrateListeners = new HashMap<>();

    private CarpetTickState() {
    }

    public static CarpetTickState current() {
        return ChildServer.current() == null ? MAIN : CHILD.get();
    }
}
*///?}
