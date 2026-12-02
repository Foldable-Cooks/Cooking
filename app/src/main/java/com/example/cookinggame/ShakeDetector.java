package com.example.cookinggame;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;

public class ShakeDetector implements SensorEventListener {

    public interface ShakeListener {
        void onShake(int shakeCount);
    }

    /** Told how the phone is moving across its screen (gravity removed), every reading. */
    public interface MotionListener {
        /** x: toward the phone's right edge, y: toward its top edge, in m/s². */
        void onMotion(float x, float y);
    }

    private final ShakeListener listener;
    private MotionListener motionListener;
    /** Slowly-updated average of the readings: that's gravity. What's left is the shaking. */
    private float gravityX, gravityY;
    private boolean gravityKnown = false;

    public void setMotionListener(MotionListener motionListener) {
        this.motionListener = motionListener;
    }

    private float lastX, lastY, lastZ;
    private boolean firstReading = true;

    private int shakeCount = 0;

    private static final float SHAKE_THRESHOLD = 3.0f;

    private long lastShakeTime = 0;
    private final long SHAKE_DELAY = 250;

    public ShakeDetector(ShakeListener listener) {
        this.listener = listener;
    }


    @Override
    public void onAccuracyChanged(Sensor sensor, int i) {

    }

    @Override
    public void onSensorChanged(SensorEvent sensorEvent) {

        float x = sensorEvent.values[0];
        float y = sensorEvent.values[1];
        float z = sensorEvent.values[2];

        if (motionListener != null) {
            if (!gravityKnown) {
                gravityX = x;
                gravityY = y;
                gravityKnown = true;
            }
            gravityX = 0.85f * gravityX + 0.15f * x;
            gravityY = 0.85f * gravityY + 0.15f * y;
            motionListener.onMotion(x - gravityX, y - gravityY);
        }

        if (firstReading) {
            lastX = x;
            lastY = y;
            lastZ = z;
            firstReading = false;
            return;
        }

        float dx = x - lastX;
        float dy = y - lastY;
        float dz = z - lastZ;

        float movement = (float) Math.sqrt(
                (dx * dx) + (dy * dy) + (dz * dz)
        );

        lastX = x;
        lastY = y;
        lastZ = z;

        long currTime = System.currentTimeMillis();

        if (movement > SHAKE_THRESHOLD && (currTime - lastShakeTime) > SHAKE_DELAY) {

            shakeCount++;
            lastShakeTime = currTime;

            listener.onShake(shakeCount);
        }
    }

    /** Counts one shake as if the phone had been shaken (for the test controls). */
    public void simulateShake() {
        shakeCount++;
        lastShakeTime = System.currentTimeMillis();
        listener.onShake(shakeCount);
    }

    public void reset() {
        shakeCount = 0;
        lastShakeTime = 0;
        firstReading = true;
    }

}
