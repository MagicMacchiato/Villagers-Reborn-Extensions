package com.magicmacchiato.vrextensions.Actions;

import net.minecraft.nbt.CompoundTag;

/**
 * What {@link TalkAction} remembers about one villager: the cooldown and the per-day count of conversations. Until the
 * stored game time the villager neither starts a conversation nor can be picked by another villager. Saved with the
 * villager; game time carries over with the world.
 */
public class TalkHistory {
    private static final String NEXT_TALK_KEY = "next_talk";
    private static final String TALK_DAY_KEY = "talk_day";
    private static final String TALK_COUNT_KEY = "talk_count";

    private long nextTalk;
    private long talkDay;
    private int talkCount;

    /** Conversations counted on this day, 0 if the stored count belongs to another day. */
    public int getTalks(long day) {
        return day == this.talkDay ? this.talkCount : 0;
    }

    /** Counts one conversation on this day. */
    public void addTalk(long day) {
        this.talkCount = getTalks(day) + 1;
        this.talkDay = day;
    }

    public long getNextTalk() {
        return this.nextTalk;
    }

    public void setNextTalk(long gameTime) {
        this.nextTalk = gameTime;
    }

    public void save(CompoundTag tag) {
        tag.putLong(NEXT_TALK_KEY, this.nextTalk);
        tag.putLong(TALK_DAY_KEY, this.talkDay);
        tag.putInt(TALK_COUNT_KEY, this.talkCount);
    }

    public void load(CompoundTag tag) {
        this.nextTalk = tag.getLong(NEXT_TALK_KEY); // 0 (ready) if absent
        this.talkDay = tag.getLong(TALK_DAY_KEY);
        this.talkCount = tag.getInt(TALK_COUNT_KEY);
    }
}
