package com.hbm.ntm.cleanroom;

/** Optional per-recipe demand shared by generic and dedicated machine formats. */
public interface CleanroomRecipeRequirement {
    boolean requiresCleanroom();
}
