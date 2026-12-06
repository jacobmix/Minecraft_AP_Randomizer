package gg.archipelago.aprandomizer.APStorage;

import com.google.gson.annotations.SerializedName;

public class APMCData {

    @SerializedName("world_seed")
    public long world_seed;
    @SerializedName("seed_name")
    public String seed_name;
    @SerializedName("player_name")
    public String player_name;
    @SerializedName("player_id")
    public int player_id;
    @SerializedName("client_version")
    public int client_version;
    @SerializedName("race")
    public boolean race = false;

    @SerializedName("server")
    public String server;

    @SerializedName("port")
    public int port;

    @SerializedName("chunk_count")
    public int chunk_count = 1;

    @SerializedName("progressive_chunks")
    public boolean progressive_chunks = false;

    // Missing from seeds generated before the option existed, so it keeps the default.
    @SerializedName("clear_remotely_checked_layers")
    public boolean clear_remotely_checked_layers = true;

    public State state = State.VALID;

    public enum State {
        VALID, MISSING, INVALID_VERSION, INVALID_SEED
    }

}
