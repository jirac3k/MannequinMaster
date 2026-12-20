package dev.mannequinmaster;

/** What a bot does each tick. Behaviours move the bot via {@link Body}; {@link Bots} syncs it to the entity. */
interface Behavior {
    void tick(Bot b);

    /** Stand still (gravity still applies). */
    Behavior IDLE = Body::idle;
}
