package com.morevanillaish.enchants.fabric;

/** Collects the experience an ore would pop, so Prospector can drop it all in one place (see BlockExperienceMixin). */
public final class ExperienceCapture {
    private static int[] total;

    private ExperienceCapture() {
    }

    public static int capture(Runnable action) {
        int[] previous = total;
        int[] mine = total = new int[1];
        try {
            action.run();
        } finally {
            total = previous;
        }
        return mine[0];
    }

    /** True if the experience was taken. */
    public static boolean take(int amount) {
        if (total == null) {
            return false;
        }
        total[0] += amount;
        return true;
    }
}
