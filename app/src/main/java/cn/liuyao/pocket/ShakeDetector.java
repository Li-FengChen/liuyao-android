package cn.liuyao.pocket;

final class ShakeDetector {
    private static final long NANOS_PER_MS = 1_000_000L;
    private static final double SHAKE_FORCE = 10.5;
    private static final double REST_FORCE = 3.5;
    private static final long PEAK_WINDOW = 180 * NANOS_PER_MS;
    private static final long REST_TIME = 250 * NANOS_PER_MS;
    private static final long COOLDOWN = 650 * NANOS_PER_MS;
    private final float[] gravity = new float[3];
    private boolean initialized;
    private long firstPeak = -1;
    private long quietSince = -1;
    private long lastToss = -1;
    private long suppressedUntil;
    private boolean armed = true;

    void suppressUntil(long time) {
        suppressedUntil = time;
        firstPeak = -1;
        quietSince = -1;
        armed = false;
    }

    boolean sample(long time, float[] input, boolean includesGravity) {
        double squaredForce = 0;
        for (int i = 0; i < 3; i++) {
            float component = input[i];
            if (includesGravity) {
                gravity[i] = initialized ? 0.85f * gravity[i] + 0.15f * component : component;
                component -= gravity[i];
            }
            squaredForce += component * component;
        }
        initialized = true;
        if (time < suppressedUntil) return false;
        if (!armed) {
            if (squaredForce > REST_FORCE * REST_FORCE) quietSince = -1;
            else if (quietSince < 0) quietSince = time;
            else if (time - quietSince >= REST_TIME && (lastToss < 0 || time - lastToss >= COOLDOWN)) armed = true;
            return false;
        }
        if (squaredForce < SHAKE_FORCE * SHAKE_FORCE) return false;
        if (firstPeak < 0 || time - firstPeak > PEAK_WINDOW) {
            firstPeak = time;
            return false;
        }
        firstPeak = -1;
        armed = false;
        quietSince = -1;
        lastToss = time;
        return true;
    }
}
