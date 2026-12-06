package dev.krivetka.client.util;

/** Frame-rate independent exponential smoothing. Allocation free. */
public final class Anim {
    private float value;
    private long lastNanos = System.nanoTime();

    public Anim(float initial) { this.value = initial; }

    public float update(float target, float speed) {
        long now = System.nanoTime();
        float dt = Math.min((now - lastNanos) / 1_000_000_000f, 0.1f);
        lastNanos = now;
        float k = 1f - (float) Math.exp(-speed * dt * dev.krivetka.client.gui.Theme.animSpeed());
        value += (target - value) * k;
        if (Math.abs(target - value) < 0.001f) value = target;
        return value;
    }

    public float get() { return value; }
    public void set(float v) { value = v; lastNanos = System.nanoTime(); }
}
