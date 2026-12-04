package com.griffenders.sora.stats;

import net.minecraft.nbt.CompoundTag;

public final class PlayerStats {
    String name;
    long playtimeMs;
    int deaths;
    int advancements;
    int sessions;
    long firstSeen;
    long lastSeen;
    // last count seen while the player was online: FTB Quests only knows about loaded teams
    int quests;
    String title = "";
    int anniversaryYear;

    PlayerStats(String name, long now) {
        this.name = name;
        this.firstSeen = now;
        this.lastSeen = now;
    }

    public String name() {
        return name;
    }

    public int deaths() {
        return deaths;
    }

    public int advancements() {
        return advancements;
    }

    public int sessions() {
        return sessions;
    }

    public long firstSeen() {
        return firstSeen;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public int quests() {
        return quests;
    }

    public void setQuests(int quests) {
        this.quests = quests;
    }

    public String title() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int anniversaryYear() {
        return anniversaryYear;
    }

    public void setAnniversaryYear(int year) {
        this.anniversaryYear = year;
    }

    /** Playtime saved so far, without the session in progress: see {@link StatsTracker#playtime}. */
    long savedPlaytime() {
        return playtimeMs;
    }

    /**
     * Takes counters kept somewhere else for the same player. Both may have counted the same
     * sessions, so the larger value wins rather than the sum: importing twice changes nothing.
     */
    void merge(long playtimeMs, int deaths, int advancements, int sessions, long firstSeen, long lastSeen) {
        this.playtimeMs = Math.max(this.playtimeMs, playtimeMs);
        this.deaths = Math.max(this.deaths, deaths);
        this.advancements = Math.max(this.advancements, advancements);
        this.sessions = Math.max(this.sessions, sessions);
        if (firstSeen > 0) {
            this.firstSeen = Math.min(this.firstSeen, firstSeen);
        }
        this.lastSeen = Math.max(this.lastSeen, lastSeen);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", name);
        tag.putLong("playtime", playtimeMs);
        tag.putInt("deaths", deaths);
        tag.putInt("advancements", advancements);
        tag.putInt("sessions", sessions);
        tag.putLong("first_seen", firstSeen);
        tag.putLong("last_seen", lastSeen);
        tag.putInt("quests", quests);
        tag.putString("title", title);
        tag.putInt("anniversary_year", anniversaryYear);
        return tag;
    }

    static PlayerStats load(CompoundTag tag) {
        PlayerStats stats = new PlayerStats(tag.getString("name"), tag.getLong("first_seen"));
        stats.playtimeMs = tag.getLong("playtime");
        stats.deaths = tag.getInt("deaths");
        stats.advancements = tag.getInt("advancements");
        stats.sessions = tag.getInt("sessions");
        stats.lastSeen = tag.getLong("last_seen");
        stats.quests = tag.getInt("quests");
        stats.title = tag.getString("title");
        stats.anniversaryYear = tag.getInt("anniversary_year");
        return stats;
    }
}
