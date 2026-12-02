package com.example.cookinggame;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.RawRes;

/**
 * Sound effects while cooking.
 *
 * Short sounds (placing, pouring, cutting) use SoundPool, which plays them instantly.
 * Long sounds that run for as long as something is happening (the blender while you
 * shake, the pan sizzling during the timer) loop on a MediaPlayer until stopped.
 *
 * Files in res/raw:
 *   sfx_place.wav        placing something down (PLACEHOLDER made in code)
 *   sfx_pour.mp3         pouring (cut short to the length of each pour)
 *   sfx_cut.mp3          cutting fruit / breaking bars
 *   sfx_cut_veggies.mp3  cutting vegetables (tomato, bell pepper)
 *   sfx_blender.mp3      the blender running (loops)
 *   sfx_sizzle.mp3       food sizzling in the pan (loops)
 */
public final class SoundEffects {

    private SoundEffects() {}

    private static final float VOLUME = 0.7f;
    private static final float LOOP_VOLUME = 0.5f;
    /** How long a pour takes to fade out at the end. */
    private static final int FADE_MS = 300;

    private static SoundPool pool;
    private static int placeSound, pourSound, cutSound, cutVeggiesSound;
    private static MediaPlayer loop;
    @RawRes private static int loopRes;
    private static Context appContext;
    private static final Handler handler = new Handler(Looper.getMainLooper());

    /** Loads the sounds. Call once when the game starts. */
    public static void load(Context context) {
        appContext = context.getApplicationContext();
        if (pool != null) return;
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build();
        placeSound = pool.load(context, R.raw.sfx_place, 1);
        pourSound = pool.load(context, R.raw.sfx_pour, 1);
        cutSound = pool.load(context, R.raw.sfx_cut, 1);
        cutVeggiesSound = pool.load(context, R.raw.sfx_cut_veggies, 1);
    }

    /** Frees the sounds. Call when the game closes. */
    public static void release() {
        stopLoop();
        handler.removeCallbacksAndMessages(null);
        if (pool != null) pool.release();
        pool = null;
    }

    // ---- Short sounds ----

    /** Something set down: an ingredient on the board, in the bowl, cup or blender. */
    public static void place() {
        play(placeSound, 0.92f + (float) Math.random() * 0.16f); // a slightly different pitch each time
    }

    /** Something poured, for about as long as the pour takes, then fading out. */
    public static void pour(int ms) {
        if (pool == null || pourSound == 0) return;
        int stream = pool.play(pourSound, VOLUME, VOLUME, 1, 0, 1f);
        if (stream == 0) return;
        int steps = 6;
        for (int i = 1; i <= steps; i++) {
            float volume = VOLUME * (1f - i / (float) steps);
            handler.postDelayed(() -> {
                if (pool != null) pool.setVolume(stream, volume, volume);
            }, ms + (long) FADE_MS * i / steps);
        }
        handler.postDelayed(() -> {
            if (pool != null) pool.stop(stream);
        }, ms + FADE_MS + 20);
    }

    /** A knife cut: the vegetable sound for vegetables, the short one for everything else. */
    public static void cut(boolean vegetable) {
        play(vegetable ? cutVeggiesSound : cutSound, 1f);
    }

    private static void play(int sound, float rate) {
        if (pool != null && sound != 0) pool.play(sound, VOLUME, VOLUME, 1, 0, rate);
    }

    // ---- Looping sounds ----

    /** Starts a sound looping (does nothing if it's already the one playing). */
    public static void startLoop(@RawRes int res) {
        if (appContext == null) return;
        if (loop != null && loopRes == res) return;
        stopLoop();
        loop = MediaPlayer.create(appContext, res);
        if (loop == null) return;
        loopRes = res;
        loop.setLooping(true);
        loop.setVolume(LOOP_VOLUME, LOOP_VOLUME);
        loop.start();
    }

    /** Stops the looping sound, if any. */
    public static void stopLoop() {
        if (loop != null) {
            loop.stop();
            loop.release();
        }
        loop = null;
        loopRes = 0;
    }
}
