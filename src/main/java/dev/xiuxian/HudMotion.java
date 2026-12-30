package dev.xiuxian;

/** Real-time curves independent of frame rate and server tick speed. */
final class HudMotion {
    static float ease(long elapsed, int duration) {
        float t = Math.min(1f, Math.max(0f, (float)elapsed / duration));
        return t*t*(3-2*t);
    }
    static float visibility(long age, float start) {
        return (start + (1-start)*ease(age,220)) * (1-ease(age-3500,750));
    }
    static double approach(double from, double to, long millis) {
        return to + (from-to)*Math.exp(-Math.max(0,millis)/125.0);
    }
}
