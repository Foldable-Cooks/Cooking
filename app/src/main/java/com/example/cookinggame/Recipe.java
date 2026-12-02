package com.example.cookinggame;

import androidx.annotation.DrawableRes;

/**
 * One recipe in the recipe book: its picture, ingredients and the steps
 * the player will perform during gameplay.
 */
public class Recipe {

    /** What the player physically does for a step (shown as a tag in the book). */
    public enum Action {
        TAP("TAP"),
        DRAG("DRAG"),
        FOLD("FOLD"),
        SHAKE("SHAKE"),
        TIMER("TIMER");

        public final String label;

        Action(String label) {
            this.label = label;
        }
    }

    public static class Step {
        /** Which gameplay stage (ASSEMBLY or COOKING) this step is played in. */
        public final Stage stage;
        public final Action action;
        /** The workstation on the right side of the table during this step. */
        public final Station station;
        public final String text;
        /**
         * Items the player must drag onto the station to finish the step.
         * Usually ingredient names; anything else (e.g. "Batter") appears in the
         * tray just for this step. Empty for steps that use another mechanic.
         */
        public final String[] needs;
        /**
         * For fold-to-split steps: the item on the station that breaks in half when
         * the player folds and reopens the phone. It becomes halved(item). Otherwise null.
         */
        public final String splits;
        /** What the split item turns into (e.g. "Halved mango"). Null if nothing splits. */
        public final String becomes;
        /**
         * Optional pictures played in order when the item changes (e.g. a banana being
         * peeled). Null means the fruit's cut-open strip animation, if it has one.
         */
        public final int[] frames;

        public final int timerSeconds;

        public Step(Stage stage, Action action, Station station, String text, String... needs) {
            //this(stage, action, station, text, null, needs);
            this.stage = stage;
            this.action = action;
            this.station = station;
            this.text = text;
            this.splits = null;
            this.becomes = null;
            this.frames = null;
            this.needs = needs;
            // How long a TIMER step should cook for: the timer dings when it's reached.
            this.timerSeconds = action == Action.TIMER ? 12 : 0;
        }

        private Step(Stage stage, Action action, Station station, String text,
                     String splits, String becomes, int[] frames, String[] needs) {
            this.stage = stage;
            this.action = action;
            this.station = station;
            this.text = text;
            this.splits = splits;
            this.becomes = becomes;
            this.frames = frames;
            this.needs = needs;

            this.timerSeconds = 0;
        }

        /** A FOLD step that breaks `item` (already on the station) in half. */
        public static Step split(Stage stage, Station station, String text, String item) {
            return new Step(stage, Action.FOLD, station, text, item, halved(item), null, new String[0]);
        }

        /**
         * A FOLD step that turns `item` (already on the station) into `result` when the
         * phone is folded and reopened, showing `frames` in order on the way.
         */
        public static Step transform(Stage stage, Station station, String text,
                                     String item, String result, int... frames) {
            return new Step(stage, Action.FOLD, station, text, item, result, frames, new String[0]);
        }

        public boolean needs(String item) {
            return count(item) > 0;
        }

        /** How many of this item the step needs (list an item several times to need more than one). */
        public int count(String item) {
            int count = 0;
            for (String need : needs) {
                if (need.equals(item)) count++;
            }
            return count;
        }

        /** True if gameplay can finish this step by itself (drag or fold-to-split). */
        public boolean hasMechanic() {
            return needs.length > 0 || splits != null || action == Action.FOLD || action == Action.SHAKE;
        }
    }

    /** Name of an item after it's been split: "Mango" -> "Halved mango". */
    public static String halved(String item) {
        return "Halved " + item.toLowerCase(java.util.Locale.US);
    }

    public final String id;
    public final String name;
    @DrawableRes
    public final int imageRes;
    public final String[] ingredients;
    public final Step[] steps;
    /** For drinks served in a cup: the drink's color, or 0 if this isn't a cup drink. */
    public int drinkColor = 0;
    /** For cup drinks: the fruit shown at the base of the finished cup (an item name). */
    public String mainFruit;
    /** How wide that fruit is in real life, in cm, so it's drawn to scale next to the cup. */
    public float mainFruitCm;

    /**
     * Makes this a cup drink: it fills the cup in `color`, and its finished picture has
     * `fruit` (about `fruitCm` wide in real life) at the base of the cup.
     */
    public Recipe drink(int color, String fruit, float fruitCm) {
        return drink(color, fruit, fruitCm, 0);
    }

    /** Same, with the fruit moved `shiftPx` cup-art pixels to the right (to overlap the cup less). */
    public Recipe drink(int color, String fruit, float fruitCm, int shiftPx) {
        this.drinkColor = color;
        this.mainFruit = fruit;
        this.mainFruitCm = fruitCm;
        this.mainFruitShiftPx = shiftPx;
        return this;
    }

    /** How far the fruit is moved right on the cover, in pixels of the cup art. */
    public int mainFruitShiftPx;

    public boolean isCupDrink() {
        return drinkColor != 0;
    }

    /** Something served next to the finished dish (e.g. a bowl of consomme), or null. */
    public String servedWith;

    /** The finished picture shows this item next to the dish (bottom right). */
    public Recipe servedWith(String item) {
        this.servedWith = item;
        return this;
    }

    /** What whisking in the bowl turns everything into (e.g. "Whisked eggs"), or null. */
    public String mixName;

    /** Whisking in the bowl turns what's in it into this (see MixArt for its color/picture). */
    public Recipe whisksInto(String mixName) {
        this.mixName = mixName;
        return this;
    }

    /** For smoothie bowls: the smoothie's color, or 0 if this isn't a smoothie bowl. */
    public int bowlColor = 0;
    /** For smoothie bowls: the toppings shown on the recipe cover. */
    public String[] bowlToppings = new String[0];

    /**
     * Makes this a smoothie bowl: the bowl is seen from above, the smoothie spreads out
     * from the middle in `color`, and the cover shows it with these toppings.
     */
    public Recipe smoothieBowl(int color, String... toppings) {
        this.bowlColor = color;
        this.bowlToppings = toppings;
        return this;
    }

    public boolean isSmoothieBowl() {
        return bowlColor != 0;
    }

    /** The color this recipe's blender turns as it blends (0 if it has none). */
    public int smoothieColor() {
        return drinkColor != 0 ? drinkColor : bowlColor;
    }

    public Recipe(String id, String name, @DrawableRes int imageRes,
                  String[] ingredients, Step[] steps) {
        this.id = id;
        this.name = name;
        this.imageRes = imageRes;
        this.ingredients = ingredients;
        this.steps = steps;
    }
}
