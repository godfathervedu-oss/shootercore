package com.shooterlab.core.client;

/** Footstep spring rig of the tactical sprint hand animation. Constants and logic are Double Time's SprintRig. */
final class Rig {
    final Spring pitch = new Spring(), yaw = new Spring(), roll = new Spring(), free = new Spring();
    private int seed;
    private float stepPhase, stepLength = 1.0F, jolt, rollTarget, swayTarget, restPitch, restYaw, restRoll;
    private int foot = 1, gripIn = 4;
    private float driftPitch, driftYaw, driftPitchTarget, driftYawTarget, driftClock, reach, peekAge = 10.0F, falling;
    private boolean wasGround = true;

    Rig(int seed) { this.seed = seed == 0 ? 625341585 : seed; }

    float random() {
        int x = seed;
        x ^= x << 13; x ^= x >>> 17; x ^= x << 5;
        seed = x;
        return (float) (x >>> 8) / 1.6777216E7F;
    }

    private static float mix(float h, float light, float heavy) { return light + (heavy - light) * h; }

    void tick(boolean ground, float speed, float drop, float h) {
        float pace = Math.max(0.4F, Math.min(2.0F, speed / 0.38F));
        float gain = Math.max(0.5F, Math.min(1.8F, speed / 0.38F));
        if (!ground) {
            if (wasGround) jolt -= 2.5F;
            falling = Math.max(falling, drop);
        } else if (!wasGround) {
            float landing = Math.max(2.0F, Math.min(10.0F, falling * 14.0F));
            jolt += landing * mix(h, 1.0F, 0.6F);
            falling = 0.0F;
            stepPhase = 0.1F;
        } else if (speed > 0.03F) {
            float steps = mix(h, 3.6F, 3.1F) * (float) Math.pow(pace, 0.6);
            stepPhase += steps * stepLength * 0.05F;
            if (stepPhase >= 1.0F) { stepPhase--; footfall(h, gain); }
        }
        wasGround = ground;
        jolt *= (float) Math.exp(-0.05F / mix(h, 0.16F, 0.15F));
        driftClock += 0.05F;
        if (driftClock >= 0.9F) {
            driftClock = 0.0F;
            driftPitchTarget = 0.8F * (2.0F * random() - 1.0F);
            driftYawTarget = 0.8F * (2.0F * random() - 1.0F);
        }
        driftPitch += (driftPitchTarget - driftPitch) * 0.08F;
        driftYaw += (driftYawTarget - driftYaw) * 0.08F;
        pitch.towards(restPitch + driftPitch + jolt, mix(h, 36.0F, 30.0F), 0.32F);
        roll.towards(restRoll + rollTarget, mix(h, 14.0F, 9.0F), mix(h, 0.6F, 0.55F));
        yaw.towards(restYaw + driftYaw + swayTarget, mix(h, 12.0F, 10.0F), mix(h, 0.7F, 0.6F));
        peekAge += 0.05F;
        free.towards(reach * window(peekAge) * (1.0F - h), 20.0F, 0.55F);
    }

    private void footfall(float h, float gain) {
        foot = -foot;
        float size = (foot > 0 ? 1.0F : mix(h, 0.45F, 0.75F)) * (1.0F + 0.35F * (2.0F * random() - 1.0F));
        jolt += mix(h, 12.0F, 5.0F) * size * gain;
        rollTarget = foot * mix(h, 5.0F, 6.5F) * (0.7F + 0.6F * random()) * gain;
        swayTarget = foot * mix(h, 2.2F, 1.5F) * (0.7F + 0.6F * random()) * gain;
        stepLength = 1.0F + 0.12F * (2.0F * random() - 1.0F);
        if (--gripIn <= 0) {
            gripIn = 4 + (int) (random() * 6.0F);
            restPitch = 1.2F * (2.0F * random() - 1.0F);
            restYaw = 1.5F * (2.0F * random() - 1.0F);
            restRoll = 3.0F * (2.0F * random() - 1.0F);
        }
        if (foot > 0) {
            float r = random();
            reach = r < 0.35F ? 0.55F + 0.45F * random() : 0.15F * random();
            peekAge = 0.0F;
        }
    }

    static float window(float age) {
        if (age <= 0.0F || age >= 0.3F) return 0.0F;
        if (age < 0.1F) { float t = age / 0.1F; return t * t * (3.0F - 2.0F * t); }
        if (age < 0.16F) return 1.0F;
        float t = (age - 0.16F) / 0.14000002F;
        return 1.0F - t * t * (3.0F - 2.0F * t);
    }

    void letGo() { free.value = 1.3F; free.was = 1.3F; free.velocity = -2.0F; }

    void reset() {
        pitch.reset(); yaw.reset(); roll.reset(); free.reset();
        jolt = rollTarget = swayTarget = stepPhase = falling = reach = 0.0F;
        wasGround = true;
    }

    static final class Spring {
        float value, was, velocity;

        void towards(float target, float omega, float damping) {
            was = value;
            float step = 0.0125F;
            for (int i = 0; i < 4; i++) {
                velocity += (omega * omega * (target - value) - 2.0F * damping * omega * velocity) * step;
                value += velocity * step;
            }
        }

        float at(float partial) { return was + (value - was) * partial; }

        void reset() { value = was = velocity = 0.0F; }
    }
}
