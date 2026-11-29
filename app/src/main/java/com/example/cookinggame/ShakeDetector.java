package com.example.cookinggame;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;

public class ShakeDetector implements SensorEventListener {

    public interface ShakeListener {
        void onShake(int shakeCount);
    }

    private final ShakeListener listener;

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

    public void reset() {
        shakeCount = 0;
        lastShakeTime = 0;
        firstReading = true;
    }

}
