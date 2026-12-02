package com.example.cookinggame;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.DragEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The kitchen table, shared by the Assembly and Cooking stages.
 *
 * Left side: square ingredient tiles. Right side: the step's station
 * (board, bowl, pan...). Drag a tile to the right side to drop it on the station.
 * A DRAG step finishes once everything in step.needs has been dropped.
 * A fold-to-split step finishes when the phone is folded and reopened: the fruit
 * plays its cut-open animation and becomes "Halved ...".
 * Other steps (shake, tap, timer, plain folds) are finished by their own mechanic.
 */
public abstract class KitchenStage extends GameStage {

    private static final int DROPPED_ITEM_DP = 96;
    private static final long NEXT_STEP_DELAY_MS = 600;
    private static final long MESSAGE_MS = 1500;

    protected GridLayout tray;
    protected View station;
    protected ImageView stationImage;
    protected TextView stationLabel;
    protected FrameLayout stationItems;

    protected ImageView bowlImage;
    protected ImageView panImage;
    protected CupView cupImage;

    protected BlenderView blenderImage;
    protected BowlView bowlTopView;
    /**
     * Overlay on top of the bowl for the egg cracking animation.
     */
    protected FrameLayout crackLayer;
    protected ImageView targetShakeImage;
    protected ProgressBar shakeProgressBar;

    protected View stationHighlight;
    protected TextView stationMessage;
    protected TextView timerText;

    private Station currentStation;
    private final List<TileView> tiles = new ArrayList<>();
    /**
     * How many of each item have been dropped on the station during the current step.
     */
    private final Map<String, Integer> dropped = new HashMap<>();
    private int droppedTotal = 0;

    private int droppedCount(String item) {
        Integer count = dropped.get(item);
        return count == null ? 0 : count;
    }

    /**
     * Everything currently sitting on the station, by item name.
     */
    private final Map<String, ImageView> stationSprites = new HashMap<>();
    /**
     * Fold-to-split step in progress: waiting for the phone to fold, then reopen.
     */
    private boolean awaitingSplit = false;
    private boolean foldedForSplit = false;
    /**
     * Reopened while the game was hidden: play the split once it's visible.
     */
    private boolean splitWhenVisible = false;
    private HingeWatcher hinge;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int[] screenPos = new int[2];

    private static class TileView {
        final String name;
        final View root;
        final View square;

        TileView(String name, View root, View square) {
            this.name = name;
            this.root = root;
            this.square = square;
        }
    }

    protected KitchenStage(Gameplay game) {
        super(game);
    }

    @Override
    public int getLeftPageLayout() {
        return R.layout.stage_kitchen_left;
    }

    @Override
    public int getRightPageLayout() {
        return R.layout.stage_kitchen_right;
    }

    @Override
    public void onEnter() {
        tray = leftPage.findViewById(R.id.ingredientTray);
        station = rightPage.findViewById(R.id.station);
        stationImage = rightPage.findViewById(R.id.stationImage);
        stationLabel = rightPage.findViewById(R.id.stationLabel);
        stationItems = rightPage.findViewById(R.id.stationItems);
        bowlImage = rightPage.findViewById(R.id.bowlImage);
        panImage = rightPage.findViewById(R.id.panImage);
        cupImage = rightPage.findViewById(R.id.cupImage);
        // The game's own cup, so the results page can keep showing it.
        cupImage.setContents(game.getCupContents());
        blenderImage = rightPage.findViewById(R.id.blenderImage);
        bowlTopView = rightPage.findViewById(R.id.bowlTopView);
        crackLayer = rightPage.findViewById(R.id.crackLayer);
        bowlTopView.setContents(game.getBowlContents());
        blenderImage.setContents(game.getBlenderContents());
        targetShakeImage = rightPage.findViewById(R.id.targetShakeImage);
        shakeProgressBar = rightPage.findViewById(R.id.shakeProgressBar);
        stationHighlight = rightPage.findViewById(R.id.stationHighlight);
        stationMessage = rightPage.findViewById(R.id.stationMessage);
        timerText = rightPage.findViewById(R.id.timerText);

        // The whole right side accepts drops (they land on the station).
        rightPage.setOnDragListener(this::onDrag);

        hinge = new HingeWatcher(game, new HingeWatcher.Listener() {
            @Override
            public void onFolded() {
                if (awaitingSplit) {
                    foldedForSplit = true;
                    return;
                }

                Recipe.Step step = game.getCurrentStep();

                if (step != null && step.action == Recipe.Action.FOLD) {
                    hinge.stop();
                    game.completeCurrentStep();
                }
            }

            @Override
            public void onReopened() {
                if (awaitingSplit && foldedForSplit) requestSplit();
            }
        });
    }

    @Override
    public void onStepChanged(Recipe.Step step, int stepIndex) {
        handler.removeCallbacksAndMessages(null);
        SoundEffects.stopLoop(); // the blender / sizzling stops when the step changes
        dropped.clear();
        droppedTotal = 0;
        stationMessage.setText(null);

        // Keep what's on the station while the station stays the same (e.g. building a quesadilla).
        if (step.station != currentStation) {
            currentStation = step.station;
            PixelArt.setImage(stationImage, step.station.imageRes);
            stationLabel.setText(step.station.label);
            stationItems.removeAllViews();
            stationSprites.clear();
            crackLayer.removeAllViews();
            // A fresh, empty cup / blender / bowl each time we come to it, but not when
            // the last step was already there (e.g. a new stage starting at the same bowl).
            boolean continuing = stepIndex > 0
                    && game.getRecipe().steps[stepIndex - 1].station == step.station;
            if (!continuing) {
                if (step.station == Station.CUP) cupImage.reset();
                if (step.station == Station.BLENDER) blenderImage.reset();
                if (step.station == Station.BOWL) bowlTopView.reset();
                fillEndsAt = 0;
            }
        }

        updateStationObject(step);

        timerText.setVisibility(step.action == Recipe.Action.TIMER ? View.VISIBLE : View.GONE);
        if (step.action == Recipe.Action.TIMER) {
            stationMessage.setText("Press DONE once you hear the timer ding!");
            cookMeat(step.timerSeconds * 1000);
            // Food sizzles in the pan while it cooks.
            if (step.station == Station.PAN) SoundEffects.startLoop(R.raw.sfx_sizzle);
        }
        fillTray(step);

        awaitingSplit = step.splits != null;
        foldedForSplit = false;
        splitWhenVisible = false;
        hinge.stop();

        boolean isFoldStep = step.action == Recipe.Action.FOLD;

        if (isFoldStep) {
            hinge.start();
        }

        if (awaitingSplit) {
            hinge.start();
            // Make sure the fruit is on the station (e.g. after the app was restarted).
            if (!stationSprites.containsKey(step.splits)) {
                stationItems.post(() -> placeOnStation(step.splits,
                        stationItems.getWidth() / 2f, stationItems.getHeight() / 2f));
            }
            stationMessage.setText(R.string.kitchen_fold_to_split);
        }

        game.stopShakeStep();
        //If step is shake, run the shake detector
        boolean isBlenderShake = step.action == Recipe.Action.SHAKE && step.station.imageRes == R.drawable.station_blender;
        boolean isShake = step.action == Recipe.Action.SHAKE;
        boolean isBlender = step.station.imageRes == R.drawable.station_blender;

        setShakeVisuals(isShake, isBlenderShake, step);

        if (isShake) {
            if (isBlenderShake) {
                stationMessage.setText("Blending...");
            } else if (isLettuceShake(step)) {
                stationMessage.setText("Shake the lettuce!");
            } else {
                stationMessage.setText("Shake the bowl!");
            }

            game.startShakeStep(15);
        } else if (isBlender) {
            blenderImage.setVisibility(View.VISIBLE);
        }

        updateTestButton(step);
    }

    // ---- Test controls (turned on in the recipe book's secret settings) ----

    /**
     * Shows the test button for steps it can do: CUT for fold-to-cut steps (the
     * fold-and-reopen), FOLD for plain fold steps, SHAKE for shake steps. Hidden otherwise.
     */
    private void updateTestButton(Recipe.Step step) {
        TextView button = rightPage.findViewById(R.id.testButton);
        if (button == null) return;
        int label = 0;
        if (Settings.testControls(button.getContext())) {
            if (step.splits != null) label = R.string.test_cut;
            else if (step.action == Recipe.Action.FOLD) label = R.string.test_fold;
            else if (step.action == Recipe.Action.SHAKE) label = R.string.test_shake;
        }
        if (label == 0) {
            button.setVisibility(View.GONE);
            return;
        }
        button.setText(label);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> {
            Recipe.Step now = game.getCurrentStep();
            if (now == null) return;
            if (now.splits != null) {
                // As if the phone was folded and opened again.
                if (!awaitingSplit) return;
                foldedForSplit = true;
                requestSplit();
            } else if (now.action == Recipe.Action.FOLD) {
                hinge.stop();
                game.completeCurrentStep();
            } else if (now.action == Recipe.Action.SHAKE) {
                game.simulateShake();
            }
        });
    }

    @Override
    public void onBookStateChanged(BookSpreadView.State state) {
        if (!awaitingSplit) return;
        if (state != BookSpreadView.State.OPEN) {
            // Folded shut or bent half open: that's the "snap".
            foldedForSplit = true;
        } else if (foldedForSplit) {
            // Opened again: show the fruit breaking in half.
            requestSplit();
        }
    }

    //set background for bowl, pan, cup, blender
    private void updateStationObject(Recipe.Step step) {
        if (step == null || step.station == null) return;

        bowlImage.setVisibility(View.GONE);
        bowlTopView.setVisibility(View.GONE);
        blenderImage.setVisibility(View.GONE);
        panImage.setVisibility(View.GONE);
        cupImage.setVisibility(View.GONE);

        int background = step.station.imageRes;

        if (step.station == Station.BOWL) {
            // Bowls are seen from above, so what's put in them shows inside.
            bowlTopView.setVisibility(View.VISIBLE);
        } else if (background == R.drawable.station_blender) {
            blenderImage.setVisibility(View.VISIBLE);
        } else if (background == R.drawable.station_pan) {
            panImage.setVisibility(View.VISIBLE);
        } else if (background == R.drawable.station_cup) {
            cupImage.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onResume() {
        if (splitWhenVisible) {
            splitWhenVisible = false;
            splitFruit();
        }
    }

    @Override
    public void onExit() {
        handler.removeCallbacksAndMessages(null);
        SoundEffects.stopLoop();

        game.stopShakeStep();

        if (hinge != null) hinge.stop();
    }

    // ---- Fold to split ----

    /**
     * Splits now if the game is on screen, otherwise as soon as it comes back.
     */
    private void requestSplit() {
        if (!awaitingSplit) return;
        awaitingSplit = false;
        hinge.stop();
        if (game.isOnScreen()) {
            splitFruit();
        } else {
            splitWhenVisible = true;
        }
    }

    private void splitFruit() {
        Recipe.Step step = game.getCurrentStep();
        if (step == null || step.splits == null) return;

        String item = step.splits;
        String result = step.becomes;
        ImageView sprite = stationSprites.remove(item);
        if (sprite == null) {
            game.completeCurrentStep();
            return;
        }

        // A knife cut, except when peeling or folding (crepe, omelette).
        if (!MixArt.isMix(item) && !result.startsWith("Peeled")) {
            String name = item.toLowerCase(java.util.Locale.US);
            SoundEffects.cut(name.contains("tomato") || name.contains("pepper"));
        }

        int duration;
        if (MixArt.isMix(item)) {
            // Folding what's in the pan (omelette, crepe): what was put on top ends up inside.
            for (ImageView other : stationSprites.values()) {
                other.animate().alpha(0f).setDuration(300).start();
            }
        }
        if (step.frames != null && step.frames.length == 0) {
            // Folding in half: the picture flips over (squashes to nothing and back) and
            // comes back as the folded version.
            duration = 400;
            sprite.setPivotY(sprite.getHeight() / 2f);
            sprite.animate().scaleY(0f).setDuration(duration / 2).withEndAction(() -> {
                sprite.setImageDrawable(FoodArt.ingredient(sprite.getContext(), result));
                sprite.animate().scaleY(1f).setDuration(duration / 2).start();
            }).start();
        } else if (step.frames != null) {
            // Same-size pictures (e.g. the banana being peeled): play them in place.
            duration = SplitAnimation.playPictures(sprite, step.frames);
            // Batter that filled the pan folds into a crepe about half the pan's width.
            if ("Crepe".equals(result)) {
                sprite.animate().scaleX(0.6f).scaleY(0.6f).setDuration(duration).start();
            }
        } else {
            int animRes = FoodArt.openAnimation(sprite.getContext(), item);
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) sprite.getLayoutParams();
            int centerX = params.leftMargin + params.width / 2;
            int centerY = params.topMargin + params.height / 2;
            if (animRes != 0) {
                // The fruit pack's animation and halves are twice as wide as the whole fruit.
                params.width = params.height * 2;
            } else {
                // No animation (e.g. a chocolate bar): the broken picture keeps its own shape,
                // about as big as the whole one was.
                Drawable halves = FoodArt.ingredient(sprite.getContext(), result);
                float aspect = halves.getIntrinsicHeight() > 0
                        ? halves.getIntrinsicWidth() / (float) halves.getIntrinsicHeight() : 1f;
                int longest = Math.round(Math.max(params.width, params.height) * 1.15f);
                params.width = aspect >= 1f ? longest : Math.round(longest * aspect);
                params.height = aspect >= 1f ? Math.round(longest / aspect) : longest;
                params.topMargin = clamp(centerY - params.height / 2, 0, stationItems.getHeight() - params.height);
            }
            params.leftMargin = clamp(centerX - params.width / 2, 0, stationItems.getWidth() - params.width);
            sprite.setLayoutParams(params);

            if (animRes != 0) {
                duration = SplitAnimation.play(sprite, animRes);
            } else {
                // A quick snap: a little twist back and forth before it comes apart.
                duration = 240;
                sprite.animate().rotation(-8f).setDuration(80).withEndAction(() ->
                        sprite.animate().rotation(8f).setDuration(80).withEndAction(() ->
                                sprite.animate().rotation(0f).setDuration(80).start()
                        ).start()
                ).start();
            }
        }
        stationMessage.setText(null);

        handler.postDelayed(() -> {
            sprite.setImageDrawable(FoodArt.ingredient(sprite.getContext(), result));
            sprite.setContentDescription(result);
            stationSprites.put(result, sprite);
            showMessage(R.string.kitchen_nice);
            handler.postDelayed(game::completeCurrentStep, NEXT_STEP_DELAY_MS);
        }, duration);
    }

    // ---- Left side: ingredient tiles ----

    /**
     * The tile picture for an item. Things you made show where they are: the smoothie in
     * the blender, whisked eggs / batter / juice in the bowl. Everything else uses its picture.
     */
    private Drawable tileArt(String name) {
        Recipe recipe = game.getRecipe();
        if (name.equals("Smoothie") && recipe.smoothieColor() != 0) {
            return BlenderView.picture(tray.getContext(), recipe.smoothieColor());
        }
        if (MixArt.isMix(name)) return BowlView.mixPicture(tray.getContext(), name);
        return FoodArt.ingredient(tray.getContext(), name);
    }

    /**
     * Recipe ingredients, plus any in-between food this step needs (e.g. "Batter").
     */
    private void fillTray(Recipe.Step step) {
        List<String> items = new ArrayList<>();
        for (String ingredient : game.getRecipe().ingredients) items.add(ingredient);
        for (String need : step.needs) {
            if (!items.contains(need)) items.add(need);
        }

        tray.removeAllViews();
        tiles.clear();
        LayoutInflater inflater = LayoutInflater.from(tray.getContext());
        for (String name : items) {
            View root = inflater.inflate(R.layout.item_ingredient_tile, tray, false);
            View square = root.findViewById(R.id.tileSquare);
            ((ImageView) root.findViewById(R.id.tileImage)).setImageDrawable(tileArt(name));
            ((TextView) root.findViewById(R.id.tileName)).setText(name);

            TileView tile = new TileView(name, root, square);
            setUpDrag(tile);
            tray.addView(root);
            tiles.add(tile);
        }
        updateTileHighlights();
    }

    /**
     * Gold border on items still needed for this step.
     */
    private void updateTileHighlights() {
        Recipe.Step step = game.getCurrentStep();
        for (TileView tile : tiles) {
            boolean needed = step != null && droppedCount(tile.name) < step.count(tile.name);
            tile.square.setSelected(needed);
        }
    }

    // Drag starts the moment a tile is touched, which feels best for a game.
    @SuppressLint("ClickableViewAccessibility")
    private void setUpDrag(TileView tile) {
        tile.root.setOnTouchListener((v, event) -> {
            if (event.getAction() != MotionEvent.ACTION_DOWN) return false;
            ClipData data = ClipData.newPlainText("ingredient", tile.name);
            tile.square.startDragAndDrop(data, new View.DragShadowBuilder(tile.square), tile.name, 0);
            return true;
        });
    }

    // ---- Right side: dropping on the station ----

    private boolean onDrag(View target, DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                // Only accept our own ingredient drags.
                return event.getLocalState() instanceof String;
            case DragEvent.ACTION_DRAG_ENTERED:
                stationHighlight.setVisibility(View.VISIBLE);
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:
                stationHighlight.setVisibility(View.GONE);
                return true;
            case DragEvent.ACTION_DROP:
                stationHighlight.setVisibility(View.GONE);
                return onDrop((String) event.getLocalState(), target, event.getX(), event.getY());
            default:
                return true;
        }
    }

    /**
     * Returns false to reject the drop (the item flies back to the tray).
     */
    private boolean onDrop(String item, View target, float x, float y) {
        Recipe.Step step = game.getCurrentStep();
        if (step == null) return false;

        if (!step.needs(item)) {
            showMessage(R.string.kitchen_not_needed);
            return false;
        }
        // Some items are needed more than once (e.g. 3 ice cubes).
        if (droppedCount(item) >= step.count(item)) {
            showMessage(R.string.kitchen_already_added);
            return false;
        }

        dropped.put(item, droppedCount(item) + 1);
        droppedTotal++;
        playDropSound(step, item);

        // Dropped nowhere near the target (e.g. right outside the pan): lose a few points.
        target.getLocationOnScreen(screenPos);
        boolean missed = missedTarget(step, screenPos[0] + x, screenPos[1] + y);
        if (missed) {
            game.subtractScore(MISS_PENALTY);
            showMessage(stationMessage.getContext().getString(R.string.kitchen_missed, MISS_PENALTY));
        }
        if (isPouredIntoCup(step, item)) {
            // The drink doesn't sit on the station: the cup fills up instead.
            fillEndsAt = System.currentTimeMillis()
                    + cupImage.fill(game.getRecipe().drinkColor);
        } else if (isCupDrinkStep(step)) {
            // Ice, lemon slice and other mix-ins drop inside the cup.
            cupImage.addMixin(item);
        } else if (item.equals("Eggs") && step.station == Station.BOWL) {
            // The egg cracks over the bowl and the yolk drops in.
            fillEndsAt = System.currentTimeMillis() + crackEgg();
        } else if (step.station == Station.BLENDER) {
            // Fruit drops inside the blender jar.
            blenderImage.addItem(item);
        } else if (isSmoothieBowlStep(step) && item.equals("Smoothie")) {
            // The smoothie spreads out from the middle of the bowl.
            fillEndsAt = System.currentTimeMillis() + bowlTopView.fill(game.getRecipe().bowlColor);
        } else if (step.station == Station.BOWL && BowlContents.isPoured(item)) {
            // Milk and flour spread out in the bowl.
            bowlTopView.pour(item);
        } else if (step.station == Station.PAN && MixArt.isMix(item)) {
            // Whisked eggs / batter spread out to fill the pan.
            fillEndsAt = System.currentTimeMillis() + pourIntoPan(item);
        } else if (step.station == Station.BOWL) {
            // Anything else lands in the bowl where it's dropped.
            target.getLocationOnScreen(screenPos);
            float screenX = screenPos[0] + x;
            float screenY = screenPos[1] + y;
            bowlTopView.getLocationOnScreen(screenPos);
            bowlTopView.addTopping(item, screenX - screenPos[0], screenY - screenPos[1]);
        } else {
            // Drop point is relative to the right side; convert to the station.
            target.getLocationOnScreen(screenPos);
            float screenX = screenPos[0] + x;
            float screenY = screenPos[1] + y;
            stationItems.getLocationOnScreen(screenPos);
            placeOnStation(item, screenX - screenPos[0], screenY - screenPos[1]);
        }
        updateTileHighlights();

        if (droppedTotal == step.needs.length) {
            if (!missed)
                showMessage(R.string.kitchen_nice); // keep "Missed!" showing if the last one missed
            // Let the cup finish filling before moving on.
            long fillLeft = Math.max(0, fillEndsAt - System.currentTimeMillis());
            handler.postDelayed(game::completeCurrentStep, Math.max(NEXT_STEP_DELAY_MS, fillLeft + 300));
        }
        return true;
    }

    /**
     * When the cup filling animation ends (ms clock), or 0.
     */
    private long fillEndsAt = 0;

    /**
     * True for a cup drink's smoothie or juice being poured into the cup.
     */
    private boolean isPouredIntoCup(Recipe.Step step, String item) {
        return isCupDrinkStep(step) && (item.equals("Smoothie") || item.equals("Juice"));
    }

    /**
     * A pouring sound for things that are poured (drinks into the cup, milk/water/broth into
     * a bowl, eggs or batter into the pan, milk/yogurt into the blender), a placing sound for
     * everything else. Eggs make their sound when the yolk lands (see crackEgg).
     */
    private void playDropSound(Recipe.Step step, String item) {
        if (item.equals("Eggs") && step.station == Station.BOWL) return;
        boolean poured = isPouredIntoCup(step, item)
                || (isSmoothieBowlStep(step) && item.equals("Smoothie"))
                || (step.station == Station.BOWL && BowlContents.isPoured(item))
                || (step.station == Station.PAN && MixArt.isMix(item))
                || (step.station == Station.BLENDER && (item.equals("Milk") || item.equals("Yogurt")));
        if (poured)
            SoundEffects.pour(step.station == Station.PAN ? 900 : 1400); // about as long as each pour animation
        else SoundEffects.place();
    }

    /**
     * A step at the cup for a drink recipe: things dropped here go into the cup.
     */
    private boolean isCupDrinkStep(Recipe.Step step) {
        return step.station == Station.CUP && game.getRecipe().isCupDrink();
    }

    /**
     * A step at the bowl for a smoothie bowl: the bowl is shown from above.
     */
    private boolean isSmoothieBowlStep(Recipe.Step step) {
        return step.station == Station.BOWL && game.getRecipe().isSmoothieBowl();
    }

    /**
     * The phone moved (screen directions): things in the blender or bowl slosh along with it.
     */
    public void onPhoneMoved(float x, float y) {
        if (blenderImage != null) blenderImage.onPhoneMoved(x, y);
        if (bowlTopView != null) bowlTopView.slosh(x, y);
    }

    /**
     * Cracks an egg over the bowl: the egg appears over the middle, the yolk lands at a spot
     * in the bowl and stays there (so whisking moves it). Returns how long it takes in ms.
     */
    private long crackEgg() {
        BowlContents bowl = bowlTopView.getContents();
        float[] spot = bowl.landingSpot();
        float[] spotInView = bowlTopView.toView(spot[0], spot[1]);
        float[] middle = bowlTopView.toView(BowlContents.CENTER, BowlContents.CENTER);
        float left = bowlTopView.getLeft(), top = bowlTopView.getTop();

        // The yolk's size when it lands, the same as a yolk topping in the bowl.
        Drawable yolkArt = FoodArt.ingredient(crackLayer.getContext(), "Egg yolk");
        int yolkW = Math.round(30f * bowlTopView.scale());
        int yolkH = yolkW * Math.max(1, yolkArt.getIntrinsicHeight()) / Math.max(1, yolkArt.getIntrinsicWidth());

        return EggCrack.play(crackLayer,
                left + middle[0], top + middle[1] - yolkH,
                left + spotInView[0], top + spotInView[1], yolkW, yolkH,
                () -> {
                    SoundEffects.place();
                    bowlTopView.addToppingAt("Egg yolk", spot[0], spot[1]);
                });
    }

    /**
     * While the timer runs, raw meat in the pan slowly turns from pink to cooked.
     */
    private void cookMeat(int ms) {
        ImageView meat = stationSprites.get(FoodArt.RAW_BEEF);
        if (meat == null) return;
        Drawable raw = FoodArt.ingredient(meat.getContext(), FoodArt.RAW_BEEF);
        Drawable cooked = FoodArt.ingredient(meat.getContext(), FoodArt.COOKED_BEEF);
        android.graphics.drawable.TransitionDrawable cooking =
                new android.graphics.drawable.TransitionDrawable(new Drawable[]{raw, cooked});
        cooking.setCrossFadeEnabled(true);
        meat.setImageDrawable(cooking);
        cooking.startTransition(Math.max(1, ms));
    }

    // The pan picture (500 x 500, seen from above): its cooking surface's middle and size.
    private static final float PAN_ART = 500f, PAN_CENTER_X = 252f, PAN_CENTER_Y = 342f, PAN_RADIUS = 88f;

    /**
     * Pours whisked eggs or batter into the pan: it starts as a small puddle in the middle
     * and spreads out until it fills the pan. Returns how long that takes in ms.
     */
    private long pourIntoPan(String item) {
        float scale = Math.min(panImage.getWidth(), panImage.getHeight()) / PAN_ART;
        float left = panImage.getLeft() + (panImage.getWidth() - PAN_ART * scale) / 2f;
        float top = panImage.getTop() + (panImage.getHeight() - PAN_ART * scale) / 2f;
        float cx = left + PAN_CENTER_X * scale, cy = top + PAN_CENTER_Y * scale;
        int size = Math.round(2 * PAN_RADIUS * scale);

        ImageView puddle = new ImageView(stationItems.getContext());
        puddle.setImageDrawable(PixelArt.crisp(MixArt.disc(stationItems.getContext(), item)));
        puddle.setScaleType(ImageView.ScaleType.FIT_XY);
        puddle.setContentDescription(item);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
        params.leftMargin = Math.round(cx - size / 2f);
        params.topMargin = Math.round(cy - size / 2f);
        stationItems.addView(puddle, params);
        ImageView old = stationSprites.put(item, puddle);
        if (old != null) stationItems.removeView(old);

        long ms = 900;
        puddle.setScaleX(0.2f);
        puddle.setScaleY(0.2f);
        puddle.animate().scaleX(1f).scaleY(1f).setDuration(ms)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
        return ms;
    }

    /**
     * Adds a sprite of the item centered on (x, y) in station coordinates, kept inside
     * the station. Wide art (like halved fruit) gets a wider sprite.
     */
    private void placeOnStation(String item, float x, float y) {
        float density = stationItems.getResources().getDisplayMetrics().density;
        int height = Math.round(DROPPED_ITEM_DP * density);

        Drawable art = FoodArt.ingredient(stationItems.getContext(), item);
        int width = height;
        if (art.getIntrinsicWidth() > art.getIntrinsicHeight() && art.getIntrinsicHeight() > 0) {
            width = height * art.getIntrinsicWidth() / art.getIntrinsicHeight();
        }

        boolean isBase = isBase(item);
        if (isBase) {
            // A tortilla is the base everything else goes on: big and in the middle.
            width = height = Math.round(Math.min(stationItems.getWidth(), stationItems.getHeight()) * BASE_SIZE);
            x = stationItems.getWidth() / 2f;
            y = stationItems.getHeight() / 2f - 8 * density;
        } else {
            // Things put on a tortilla stay on it, leaving its edge showing all round.
            ImageView base = baseSprite();
            if (base != null) {
                FrameLayout.LayoutParams b = (FrameLayout.LayoutParams) base.getLayoutParams();
                // Keep toppings in proportion to the tortilla (wide pictures like the
                // birria beef would otherwise come out much bigger than the rest).
                int longest = Math.max(width, height);
                int maxSide = Math.round(b.width * TOPPING_MAX);
                if (longest > maxSide) {
                    width = width * maxSide / longest;
                    height = height * maxSide / longest;
                }
                float cx = b.leftMargin + b.width / 2f, cy = b.topMargin + b.height / 2f;
                float room = b.width / 2f * (1f - BASE_EDGE) - Math.max(width, height) / 2f;
                float dx = x - cx, dy = y - cy;
                float d = (float) Math.hypot(dx, dy);
                if (d > room && d > 0) {
                    x = cx + dx / d * Math.max(0f, room);
                    y = cy + dy / d * Math.max(0f, room);
                }
            }
        }

        int left = clamp(Math.round(x - width / 2f), 0, stationItems.getWidth() - width);
        int top = clamp(Math.round(y - height / 2f), 0, stationItems.getHeight() - height);

        ImageView sprite = new ImageView(stationItems.getContext());
        sprite.setImageDrawable(art);
        sprite.setContentDescription(item);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height);
        params.leftMargin = left;
        params.topMargin = top;
        // The base always goes underneath, even if it's dropped after the toppings.
        if (isBase) stationItems.addView(sprite, 0, params);
        else stationItems.addView(sprite, params);

        // Same item dropped again on a later step replaces the old one.
        ImageView old = stationSprites.put(item, sprite);
        if (old != null) stationItems.removeView(old);
    }

    /**
     * How big a base (tortilla) is, as a share of the station's width.
     */
    private static final float BASE_SIZE = 0.385f; // 30% smaller than 0.55
    /**
     * The biggest a topping on the base can be (its longer side), as a share of the base's width.
     */
    private static final float TOPPING_MAX = 0.64f; // toppings stay the same size on screen as before
    /**
     * How much of the base's edge is kept clear of toppings, as a share of its radius.
     */
    private static final float BASE_EDGE = 0.15f;

    /**
     * Things that other ingredients are built on top of.
     */
    private static boolean isBase(String item) {
        return item.equals("Tortilla");
    }

    private ImageView baseSprite() {
        for (Map.Entry<String, ImageView> e : stationSprites.entrySet()) {
            if (isBase(e.getKey())) return e.getValue();
        }
        return null;
    }

    private void showMessage(int textRes) {
        showMessage(stationMessage.getContext().getString(textRes));
    }

    private void showMessage(String text) {
        stationMessage.setText(text);
        handler.postDelayed(() -> stationMessage.setText(null), MESSAGE_MS);
    }

    // ---- Missing the target ----

    /**
     * Points lost for dropping something completely off target.
     */
    private static final int MISS_PENALTY = 3;
    /**
     * How far outside the target a drop can land and still count, in dp: about half an
     * item, so it only counts as a miss if the item couldn't be touching the target at all.
     */
    private static final int MISS_SLACK_DP = 40;

    /**
     * True if a drop at this screen point is completely off the step's target: the pan's
     * cooking surface, the bowl, the blender, the cup, or (for the board/plate) the station.
     */
    private boolean missedTarget(Recipe.Step step, float screenX, float screenY) {
        float slack = MISS_SLACK_DP * stationItems.getResources().getDisplayMetrics().density;
        switch (step.station) {
            case PAN: {
                // The round cooking surface of the pan picture.
                float scale = Math.min(panImage.getWidth(), panImage.getHeight()) / PAN_ART;
                float left = (panImage.getWidth() - PAN_ART * scale) / 2f;
                float top = (panImage.getHeight() - PAN_ART * scale) / 2f;
                float[] p = local(panImage, screenX, screenY);
                float d = (float) Math.hypot(p[0] - (left + PAN_CENTER_X * scale), p[1] - (top + PAN_CENTER_Y * scale));
                return d > PAN_RADIUS * scale + slack;
            }
            case BOWL: {
                // The whole bowl, rim included.
                float[] p = local(bowlTopView, screenX, screenY);
                float[] c = bowlTopView.toView(BowlContents.CENTER, BowlContents.CENTER);
                float rim = (BowlContents.SIZE / 2f) * bowlTopView.scale();
                return Math.hypot(p[0] - c[0], p[1] - c[1]) > rim + slack;
            }
            case BLENDER:
                return outside(blenderImage, blenderImage.blenderBounds(), screenX, screenY, slack);
            case CUP:
                return outside(cupImage, cupImage.cupBounds(), screenX, screenY, slack);
            default:
                // Cutting board, plate: anywhere on the station counts.
                return outside(station, new android.graphics.RectF(0, 0, station.getWidth(), station.getHeight()),
                        screenX, screenY, slack);
        }
    }

    /**
     * A screen point in a view's own coordinates.
     */
    private float[] local(View view, float screenX, float screenY) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new float[]{screenX - at[0], screenY - at[1]};
    }

    private boolean outside(View view, android.graphics.RectF bounds, float screenX, float screenY, float slack) {
        float[] p = local(view, screenX, screenY);
        return p[0] < bounds.left - slack || p[0] > bounds.right + slack
                || p[1] < bounds.top - slack || p[1] > bounds.bottom + slack;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, Math.max(min, max)));
    }


    //shaking progress
    public void showShakeProgress(int count, int required) {
        if (shakeProgressBar == null) return;

        //temp testing
        //stationMessage.setText("Shakes: " + count + "/" + required);

        shakeProgressBar.setMax(required);
        shakeProgressBar.setProgress(count);

        // The fruit in the blender turns into smoothie as you shake.
        // The blender runs from the first shake until blending is done (the next step stops it).
        if (blenderShakeActive && count > 0) SoundEffects.startLoop(R.raw.sfx_blender);
        if (blenderShakeActive && required > 0) {
            blenderImage.setBlend(count / (float) required, game.getRecipe().smoothieColor());
        }

        // Whisking in the bowl swirls everything around; at the end it becomes the mix.
        Recipe.Step step = game.getCurrentStep();
        if (step != null && step.station == Station.BOWL && count > 0) {
            bowlTopView.whisk();
            String mix = game.getRecipe().mixName;
            if (count >= required && mix != null) bowlTopView.finishMix(mix);
        }


        if (count > 0) {
            animateShaking();
        }
    }

    //blender animation
    private void animateShaking() {
        View target = blenderShakeActive ? blenderImage : targetShakeImage;

        if (target == null || target.getVisibility() != View.VISIBLE) return;

        target.animate().cancel();

        target.setRotation(0f);

        target.animate().rotation(8f).setDuration(70).withEndAction(() ->
                target.animate().rotation(-8f).setDuration(70).withEndAction(() ->
                        target.animate().rotation(0f).setDuration(70).start()
                ).start()
        ).start();
    }

    //blender/shaking visibility
    private boolean blenderShakeActive = false;
    private void setShakeVisuals(boolean isShake, boolean isBlender, Recipe.Step step) {
        blenderShakeActive = isShake && isBlender;

        //blender only for blender shake steps
        blenderImage.setVisibility(blenderShakeActive ? View.VISIBLE : View.GONE);

        // Bowls show the real (top-down) bowl while shaking, so only other things use this.
        boolean useShakeImage = isShake && !isBlender && step.station != Station.BOWL;
        targetShakeImage.setVisibility(useShakeImage ? View.VISIBLE : View.GONE);

        stationItems.setVisibility(isShake ? View.GONE : View.VISIBLE);

        if (useShakeImage) {
            if (isLettuceShake(step)) {
                targetShakeImage.setImageDrawable(FoodArt.ingredient(targetShakeImage.getContext(), "Lettuce"));
            } else {
                targetShakeImage.setImageResource(R.drawable.bowl);
            }
        }

        shakeProgressBar.setVisibility(isShake ? View.VISIBLE : View.GONE);

        if (isShake) {
            shakeProgressBar.setMax(15);
            shakeProgressBar.setProgress(0);
        } else {
            blenderImage.animate().cancel();
            stationImage.animate().cancel();

            blenderImage.setRotation(0f);
            stationImage.setRotation(0f);

            shakeProgressBar.setProgress(0);
        }
    }

    private boolean isLettuceShake(Recipe.Step step) {
        if (step.text != null && step.text.toLowerCase().contains("lettuce")) {
            return true;
        }

        for (String item : step.needs) {
            if (item.toLowerCase().contains("lettuce")) {
                return true;
            }
        }

        return false;
    }

}