package com.example.cookinggame;

/**
 * COOKING: heat, blend, flip on the kitchen table (see KitchenStage).
 * The timer text above the station is shown on TIMER steps.
 */

import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Locale;

public class CookingStage extends KitchenStage {

    private static final int TARGET_SECONDS = 7;
    private static final long TICK_MS = 100;
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private long cookingStartTime;
    private boolean timerRunning = false;
    private boolean targetReached = false;
    private ToneGenerator toneGenerator;

    private int lastPenaltySecond = TARGET_SECONDS;

    public CookingStage(Gameplay game) {
        super(game);
    }

    @Override
    public Stage getType() {
        return Stage.COOKING;
    }

    @Override
    public void onEnter() {
        super.onEnter();

        toneGenerator = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100);
    }

    @Override
    public void onStepChanged(Recipe.Step step, int stepIndex) {
        super.onStepChanged(step, stepIndex);

        stopTimer();

        if (step.action == Recipe.Action.TIMER) {
            startTimer();
        }

        /*
        // PLACEHOLDER: TIMER steps start a countdown in timerText here and
        // call game.completeCurrentStep() when it rings.
        timerText.setText(R.string.timer_placeholder);

         */
    }

    private void startTimer() {
        cookingStartTime = SystemClock.elapsedRealtime();
        timerRunning = true;
        targetReached = false;

        timerText.setText(formatTime(0));

        timerHandler.post(timerRunnable);
    }

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!timerRunning) return;

            long elapsedMillis = SystemClock.elapsedRealtime() - cookingStartTime;

            int seconds = (int) (elapsedMillis / 1000);

            timerText.setText(formatTime(seconds));

            if (seconds >= TARGET_SECONDS && !targetReached) {
                targetReached = true;

                if (toneGenerator != null) {
                    toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 300);
                }
            }

            if (seconds > TARGET_SECONDS && targetReached && seconds > lastPenaltySecond) {
                game.subtractScore(2);
                lastPenaltySecond = seconds;
            }

            timerHandler.postDelayed(this, TICK_MS);
        }
    };

    public void finishCooking() {
        if (!timerRunning) return;

        long elapsedMillis = SystemClock.elapsedRealtime() - cookingStartTime;

        int seconds = (int) (elapsedMillis / 1000);

        int extraSec = Math.max(0, seconds - (TARGET_SECONDS + 10));

        int penalty = extraSec * 2;

        stopTimer();

        game.completeCookingTimerStep(penalty);
    }

    private String formatTime(int seconds) {
        int minutes = seconds / 60;
        int remainingSec = seconds % 60;

        return String.format(java.util.Locale.US, "%02d:%02d", minutes, remainingSec);
    }

    private void stopTimer() {
        timerRunning = false;
        lastPenaltySecond = TARGET_SECONDS;
        timerHandler.removeCallbacks(timerRunnable);
    }

    @Override
    public void onExit() {
        stopTimer();

        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }

        super.onExit();
    }
}
