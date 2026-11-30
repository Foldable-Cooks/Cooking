package com.example.cookinggame;

/**
 * COOKING: heat, blend, flip on the kitchen table (see KitchenStage).
 * The timer text above the station is shown on TIMER steps.
 */

import android.os.CountDownTimer;

import java.util.Locale;

public class CookingStage extends KitchenStage {

    private CountDownTimer countdownTimer;

    public CookingStage(Gameplay game) {
        super(game);
    }

    @Override
    public Stage getType() {
        return Stage.COOKING;
    }

    @Override
    public void onStepChanged(Recipe.Step step, int stepIndex) {
        super.onStepChanged(step, stepIndex);

        stopTimer();

        if (step.action == Recipe.Action.TIMER) {
            startTimer(step.timerSeconds);
        }

        /*
        // PLACEHOLDER: TIMER steps start a countdown in timerText here and
        // call game.completeCurrentStep() when it rings.
        timerText.setText(R.string.timer_placeholder);

         */
    }

    private void startTimer(int durationSec) {
        if (durationSec <= 0) {
            game.completeCurrentStep();
            return;
        }

        timerText.setText(formatTime(durationSec));

        countdownTimer = new CountDownTimer(durationSec * 1000L, 1000) {
            @Override
            public void onFinish() {
                timerText.setText("00:00");
                countdownTimer = null;
                game.completeCurrentStep();
            }

            @Override
            public void onTick(long l) {
                int seconds = (int) Math.ceil( l / 1000.0);

                timerText.setText(formatTime(seconds));
            }
        }.start();
    }

    private String formatTime(int seconds) {
        int minutes = seconds / 60;
        int remainingSec = seconds % 60;

        return String.format(java.util.Locale.US, "%02d:%02d", minutes, remainingSec);
    }

    private void stopTimer() {
        if (countdownTimer != null) {
            countdownTimer.cancel();
            countdownTimer = null;
        }
    }

    @Override
    public void onExit() {
        stopTimer();
        super.onExit();
    }
}
