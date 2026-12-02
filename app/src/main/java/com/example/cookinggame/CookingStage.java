package com.example.cookinggame;

/**
 * COOKING: heat, blend, flip on the kitchen table (see KitchenStage).
 * The timer text above the station is shown on TIMER steps.
 *
 * Scoring a TIMER step: the food should cook for the step's time (step.timerSeconds).
 * The timer dings when that's reached, and the player presses DONE. Pressing DONE:
 *   too early        loses EARLY_PENALTY points for every second short
 *   right on time    (within GRACE_SECONDS after the ding) loses nothing
 *   too late         loses LATE_PENALTY points for every second after that
 */

import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

public class CookingStage extends KitchenStage {

    /** Points lost per second for taking the food off before the ding (undercooked). */
    private static final float EARLY_PENALTY = 4f;
    /** Points lost per second for leaving it on after the grace time (overcooked). */
    private static final float LATE_PENALTY = 10f;
    /** Seconds after the ding that still count as right on time. */
    private static final int GRACE_SECONDS = 3;

    private static final long TICK_MS = 100;
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private long cookingStartTime;
    private int targetSeconds;
    private boolean timerRunning = false;
    private boolean dinged = false;

    private MediaPlayer timer;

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
    }

    @Override
    public void onStepChanged(Recipe.Step step, int stepIndex) {
        super.onStepChanged(step, stepIndex);

        stopTimer();

        if (step.action == Recipe.Action.TIMER) {
            startTimer(step.timerSeconds);
        }
    }

    private void startTimer(int seconds) {
        targetSeconds = Math.max(1, seconds);
        cookingStartTime = SystemClock.elapsedRealtime();
        timerRunning = true;
        dinged = false;

        timerText.setText(formatTime(0));

        playDing();

        timerHandler.post(timerRunnable);
    }

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!timerRunning) return;

            long elapsedMillis = SystemClock.elapsedRealtime() - cookingStartTime;
            int seconds = (int) (elapsedMillis / 1000);
            timerText.setText(formatTime(seconds));

            // Ding when it's cooked: that's the player's cue to press DONE.

            if (!dinged && elapsedMillis >= targetSeconds * 1000L) {
                dinged = true;
                //playDing();
            }


            timerHandler.postDelayed(this, TICK_MS);
        }
    };

    /** The player pressed DONE: score how close to the cooking time they were, then move on. */
    public void finishCooking() {
        if (!timerRunning) return;

        float elapsed = (SystemClock.elapsedRealtime() - cookingStartTime) / 1000f;
        float penalty;
        if (elapsed < targetSeconds) {
            penalty = (targetSeconds - elapsed) * EARLY_PENALTY;                  // undercooked
        } else {
            penalty = Math.max(0f, elapsed - targetSeconds - GRACE_SECONDS) * LATE_PENALTY; // overcooked
        }

        stopTimer();
        game.completeCookingTimerStep(Math.round(penalty));
    }

    private void playDing() {
        if (timer != null) timer.release();
        timer = MediaPlayer.create(game, R.raw.timer);
        if (timer != null) timer.start();
    }

    private String formatTime(int seconds) {
        int minutes = seconds / 60;
        int remainingSec = seconds % 60;

        return String.format(java.util.Locale.US, "%02d:%02d", minutes, remainingSec);
    }

    private void stopTimer() {
        timerRunning = false;
        timerHandler.removeCallbacks(timerRunnable);

        if (timer != null) {
            if (timer.isPlaying()) {
                timer.stop();
            }
            timer.release();
            timer = null;
        }
    }

    @Override
    public void onExit() {
        stopTimer();

        super.onExit();
    }
}
