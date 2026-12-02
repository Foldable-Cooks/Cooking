package com.example.cookinggame;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.media.MediaPlayer;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;

/**
 * Plays one recipe as a book: Assembly and Cooking pages for each step,
 * then Results, then back to the recipe book.
 *
 * The recipe's steps decide which stage is showing (see Recipes). Mechanics
 * live in the GameStage subclasses and call completeCurrentStep() when done.
 */
public class Gameplay extends AppCompatActivity {

    /** Intent extra holding the chosen Recipe's id (see Recipes.byId). */
    public static final String EXTRA_RECIPE_ID = "recipeId";

    private static final String KEY_STEP = "stepIndex";
    private static final String KEY_START = "startTime";
    private static final String KEY_FINISH = "finishTime";

    private static final String KEY_SCORE = "score";

    private Recipe recipe;
    private int stepIndex = 0;
    private long startTime;
    private long finishTime = 0;

    private BookSpreadView book;
    private FrameLayout leftPage;
    private FrameLayout rightPage;
    private View cover;
    private View header;
    private GameStage stage;

    //Sensor for shaking mechanic
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private ShakeDetector shakeDetector;

    private int requiredShakes = 15;
    private boolean shakeActive = false;

    //Score
    private int score = 100;

    //Music & Sound effects
    private MediaPlayer backgroundMusic;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);


        recipe = Recipes.byId(getIntent().getStringExtra(EXTRA_RECIPE_ID));
        if (recipe == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_gameplay);
        FullScreen.apply(this);
        book = findViewById(R.id.book);
        leftPage = findViewById(R.id.bookLeftPage);
        rightPage = findViewById(R.id.bookRightPage);
        cover = findViewById(R.id.bookCover);
        header = findViewById(R.id.bookHeader);

        if (savedInstanceState != null) {
            stepIndex = savedInstanceState.getInt(KEY_STEP, 0);
            startTime = savedInstanceState.getLong(KEY_START);
            finishTime = savedInstanceState.getLong(KEY_FINISH);
            score = savedInstanceState.getInt(KEY_SCORE, 100);
        } else {
            startTime = SystemClock.elapsedRealtime();
        }

        book.setOnStateChangedListener(state -> {
            if (stage != null) stage.onBookStateChanged(state);
        });
        // Placeholder "DONE" buttons skip steps whose mechanic isn't built yet.
        cover.findViewById(R.id.stepDoneButton).setOnClickListener(v -> completeCurrentStep());
        header.findViewById(R.id.stepDoneButton).setOnClickListener(v -> completeCurrentStep());

        //If shaker step, update the shaker when shook. If enough shakes, complete step
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        shakeDetector = new ShakeDetector(count -> {
            if (!shakeActive) return;

            runOnUiThread(( )-> {
                updateShakeProgress(count);

                if (count >= requiredShakes) {
                    shakeActive = false;
                    // A short pause so the finished mix/smoothie can be seen before moving on.
                    getWindow().getDecorView().postDelayed(this::completeCurrentStep, 800);
                }
            });
        });
        // Things in the blender slosh the way the phone is shaken.
        shakeDetector.setMotionListener((x, y) -> {
            if (!(stage instanceof KitchenStage)) return;
            float[] screen = toScreen(x, y);
            ((KitchenStage) stage).onPhoneMoved(screen[0], screen[1]);
        });

        SoundEffects.load(this);
        showCurrentStep();
        startBackgroundMusic();

    }

    // ---- For stages ----

    public Recipe getRecipe() {
        return recipe;
    }

    /**
     * Test controls: one shake, as if the phone was shaken. Things in the blender or
     * bowl get a jolt in a random direction too.
     */
    public void simulateShake() {
        if (!shakeActive || shakeDetector == null) return;
        if (stage instanceof KitchenStage) {
            double angle = Math.random() * Math.PI * 2;
            ((KitchenStage) stage).onPhoneMoved((float) Math.cos(angle) * 8f, (float) Math.sin(angle) * 8f);
        }
        shakeDetector.simulateShake();
    }

    /**
     * Turns a movement measured along the phone's own edges (x right, y toward the top)
     * into screen directions (x right, y down), whichever way the screen is turned.
     */
    private float[] toScreen(float x, float y) {
        int rotation = getDisplay() != null ? getDisplay().getRotation() : android.view.Surface.ROTATION_0;
        switch (rotation) {
            case android.view.Surface.ROTATION_90:  return new float[]{y, x};
            case android.view.Surface.ROTATION_180: return new float[]{-x, y};
            case android.view.Surface.ROTATION_270: return new float[]{-y, -x};
            default:                                return new float[]{x, -y};
        }
    }

    /** What's in the blender. Kept here so it carries over from Assembly to Cooking. */
    private final BlenderView.Contents blenderContents = new BlenderView.Contents();

    public BlenderView.Contents getBlenderContents() {
        return blenderContents;
    }

    /** The smoothie bowl. Kept here so the results page shows the same bowl. */
    private final BowlContents bowlContents = new BowlContents();

    public BowlContents getBowlContents() {
        return bowlContents;
    }

    /** What's in the cup. Kept here so the results page shows the same cup, still moving. */
    private final CupContents cupContents = new CupContents();

    public CupContents getCupContents() {
        return cupContents;
    }

    /** The step being played, or null once the recipe is finished (Results). */
    public Recipe.Step getCurrentStep() {
        return stepIndex < recipe.steps.length ? recipe.steps[stepIndex] : null;
    }

    public int getStepIndex() {
        return stepIndex;
    }

    /** Whether the phone is folded (COVER), half open or open. */
    public BookSpreadView.State getBookState() {
        return book.getState();
    }

    /** How long the player has been cooking (stops counting at Results). */
    public long getElapsedMillis() {
        long end = finishTime > 0 ? finishTime : SystemClock.elapsedRealtime();
        return end - startTime;
    }

    /** Call when the player has finished the current step; moves to the next step or stage. */
    public void completeCurrentStep() {
        if (stage instanceof CookingStage) {
            Recipe.Step step = getCurrentStep();

            if (step != null && step.action == Recipe.Action.TIMER) {
                ((CookingStage) stage).finishCooking();
                return;
            }
        }

        goNextStep();
    }

    public void completeCookingTimerStep(int penalty) {
        subtractScore(penalty);
        goNextStep();
    }

    private void goNextStep() {
        if (stepIndex >= recipe.steps.length) return;
        stepIndex++;
        if (stepIndex == recipe.steps.length) {
            finishTime = SystemClock.elapsedRealtime();
        }
        showCurrentStep();
    }

    /** Restart this recipe from the first step. */
    public void cookAgain() {
        stepIndex = 0;
        startTime = SystemClock.elapsedRealtime();
        finishTime = 0;
        score = 100;
        showCurrentStep();
    }

    /** Close the game and go back to the recipe book (it stays on this recipe's page). */
    public void returnToRecipeBook() {
        finish();
    }

    // ---- Stage switching ----

    private void showCurrentStep() {
        Recipe.Step step = getCurrentStep();
        Stage wanted = step != null ? step.stage : Stage.RESULTS;

        if (stage == null || stage.getType() != wanted) {
            switchTo(createStage(wanted));
        }

        bindStepViews(header, step);
        bindStepViews(cover, step);
        setText(cover, R.id.coverHint, getString(
                step == null ? R.string.cover_open_for_results : R.string.cover_open_to_cook));
        stage.onStepChanged(step, stepIndex);
    }

    private GameStage createStage(Stage type) {
        switch (type) {
            case ASSEMBLY: return new AssemblyStage(this);
            case COOKING:  return new CookingStage(this);
            default:       return new ResultsStage(this);
        }
    }

    private void switchTo(GameStage next) {
        if (stage != null) stage.onExit();

        leftPage.removeAllViews();
        rightPage.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        View left = inflater.inflate(next.getLeftPageLayout(), leftPage, false);
        View right = inflater.inflate(next.getRightPageLayout(), rightPage, false);
        leftPage.addView(left);
        rightPage.addView(right);

        stage = next;
        stage.attach(left, right);
        stage.onEnter();
    }

    /** Fills in the step views (instruction bar or cover). step is null on Results. */
    private void bindStepViews(View root, Recipe.Step step) {
        boolean finished = step == null;
        setText(root, R.id.recipeName, recipe.name);
        setText(root, R.id.stageTitle, stage.getType().label);
        setShown(root, R.id.stepCounter, !finished);
        setShown(root, R.id.stepAction, !finished);
        // Drag and fold-to-split steps work for real; everything else needs the temp button.
        setShown(root, R.id.stepDoneButton, !finished && (!step.hasMechanic() || step.action == Recipe.Action.TIMER));

        if (finished) {
            setText(root, R.id.stepInstruction, getString(R.string.results_made, recipe.name));
        } else {
            setText(root, R.id.stepCounter,
                    getString(R.string.step_counter, stepIndex + 1, recipe.steps.length));
            setText(root, R.id.stepAction, step.action.label);
            setText(root, R.id.stepInstruction, step.text);
        }
    }

    private static void setText(View root, int id, CharSequence text) {
        TextView view = root.findViewById(id);
        if (view != null) view.setText(text);
    }

    private static void setShown(View root, int id, boolean shown) {
        View view = root.findViewById(id);
        if (view != null) view.setVisibility(shown ? View.VISIBLE : View.GONE);
    }

    /** True while the game is visible and in front (not behind the lock screen). */
    public boolean isOnScreen() {
        return getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
    }

    //Shaker step methods
    public void startShakeStep(int required) {
        if (shakeDetector == null) return;

        requiredShakes = required;

        shakeDetector.reset();
        shakeActive = true;

        updateShakeProgress(0);
    }

    public void stopShakeStep() {

        shakeActive = false;

        if (shakeDetector != null) {
            shakeDetector.reset();
        }
    }

    private void updateShakeProgress(int count) {
        if (stage instanceof KitchenStage) {
            ((KitchenStage) stage).showShakeProgress(count, requiredShakes);
        }
    }

    //score
    public int getScore() {
        return score;
    }

    public void subtractScore(int amount) {
        score = Math.max(0, score - amount);
    }

    //music
    private void startBackgroundMusic() {
        if (backgroundMusic == null) {
            backgroundMusic = MediaPlayer.create(this, R.raw.background);

            if (backgroundMusic != null) {
                backgroundMusic.setLooping(true);
                backgroundMusic.setVolume(0.25f, 0.25f);
            }
        }

        if (backgroundMusic != null && !backgroundMusic.isPlaying()){
            backgroundMusic.start();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (stage != null) stage.onResume();
        if (sensorManager != null && accelerometer != null && shakeDetector != null) {
            sensorManager.registerListener(shakeDetector, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }

        if (backgroundMusic != null && !backgroundMusic.isPlaying()){
            backgroundMusic.start();
        }
    }

    @Override
    protected void onDestroy() {
        if (stage != null) stage.onExit();

        if (backgroundMusic != null){
            backgroundMusic.release();
            backgroundMusic = null;
        }
        SoundEffects.release();

        super.onDestroy();
    }

    @Override
    protected void onPause() {
        super.onPause();
        SoundEffects.stopLoop(); // don't keep sizzling / blending while the game is hidden

        if (sensorManager != null && shakeDetector != null){
            sensorManager.unregisterListener(shakeDetector);
        }

        if (backgroundMusic != null && backgroundMusic.isPlaying()){
            backgroundMusic.pause();
        }
    }
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(KEY_STEP, stepIndex);
        outState.putLong(KEY_START, startTime);
        outState.putLong(KEY_FINISH, finishTime);
        outState.putInt(KEY_SCORE, score);
        super.onSaveInstanceState(outState);
    }

    // Hide the status and navigation bars again after a pop-up or coming back to the app.
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) FullScreen.apply(this);
    }
}
