package com.example.cookinggame;

import com.example.cookinggame.Recipe.Step;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.example.cookinggame.Recipe.Action.DRAG;
import static com.example.cookinggame.Recipe.Action.FOLD;
import static com.example.cookinggame.Recipe.Action.SHAKE;
import static com.example.cookinggame.Recipe.Action.TIMER;
import static com.example.cookinggame.Recipe.halved;
import static com.example.cookinggame.Stage.ASSEMBLY;
import static com.example.cookinggame.Stage.COOKING;
import static com.example.cookinggame.Station.BLENDER;
import static com.example.cookinggame.Station.BOARD;
import static com.example.cookinggame.Station.BOWL;
import static com.example.cookinggame.Station.CUP;
import static com.example.cookinggame.Station.PAN;
import static com.example.cookinggame.Station.PLATE;

/**
 * Every recipe in the book, in page order.
 *
 * Each step: stage, action, station, instruction, then the items to drag onto the
 * station (DRAG steps only). Steps play in order; gameplay switches between the
 * Assembly and Cooking stages whenever a step's stage changes.
 */
public final class Recipes {

    private Recipes() {}

    /** What the banana becomes after it's peeled and cut twice (see peelBanana() below). */
    private static final String CHOPPED_BANANA = "Chopped banana";
    /** What the tomato becomes after it's cut three times (see the taco). */
    private static final String DICED_TOMATO = "Diced tomato";
    /** What the bell pepper becomes after it's cut (see the omelette). */
    private static final String CHOPPED_PEPPER = "Chopped bell pepper";

    public static final List<Recipe> ALL =Collections.unmodifiableList(Arrays.asList(

            new Recipe("omelette", "Omelette", R.drawable.food_omelette,
                    new String[]{"Eggs", "Cheese", "Ham", "Bell pepper"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the bell pepper onto the cutting board.", "Bell pepper"),
                            Step.transform(ASSEMBLY, BOARD, "Fold your phone, then open it to cut the pepper!",
                                    "Bell pepper", CHOPPED_PEPPER, R.drawable.ingredient_chopped_bell_pepper),
                            new Step(ASSEMBLY, DRAG, BOWL, "Drag the eggs into the bowl.", "Eggs"),
                            new Step(ASSEMBLY, SHAKE, BOWL, "Shake your phone to whisk the eggs."),
                            new Step(COOKING, DRAG, PAN, "Drag the whisked eggs into the pan.", "Whisked eggs"),
                            new Step(COOKING, DRAG, PAN, "Drag the cheese, ham and chopped pepper on top.",
                                    "Cheese", "Ham", CHOPPED_PEPPER),
                            // No pictures listed: the eggs fold in half (see MixArt.folded).
                            Step.transform(COOKING, PAN, "Fold your phone, then open it to fold the omelette.",
                                    "Whisked eggs", MixArt.FOLDED_OMELETTE),
                            new Step(COOKING, TIMER, PAN, "Cook until golden when the timer rings."),
                    }).whisksInto("Whisked eggs"),

            new Recipe("crepes", "Crepes", R.drawable.food_crepes,
                    new String[]{"Flour", "Eggs", "Milk", "Butter", "Strawberry"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOWL, "Drag the flour, eggs and milk into the bowl.",
                                    "Flour", "Eggs", "Milk"),
                            new Step(ASSEMBLY, SHAKE, BOWL, "Shake your phone to whisk the batter."),
                            new Step(COOKING, DRAG, PAN, "Drag the butter and batter onto the pan.", "Butter", "Batter"),
                            new Step(COOKING, TIMER, PAN, "Cook until the timer rings."),
                            Step.transform(COOKING, PAN, "Fold your phone, then open it to fold the crepe.",
                                    "Batter", "Crepe", R.drawable.ingredient_crepe),
                            new Step(ASSEMBLY, DRAG, PLATE, "Drag the crepe and strawberries onto the plate.",
                                    "Crepe", "Strawberry"),
                    }).whisksInto("Batter"),

            new Recipe("smoothie", "Smoothie", R.drawable.food_smoothie,
                    new String[]{"Chocolate bar", "Granola bar", "Banana", "Strawberry", "Milk"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the chocolate and granola bars onto the board.",
                                    "Chocolate bar", "Granola bar"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to break the chocolate bar in half!", "Chocolate bar"),
                            Step.split(ASSEMBLY, BOARD, "Fold again to break the granola bar in half!", "Granola bar"),
                            dragBanana(), peelBanana(), cutBananaInHalf(), cutBananaInQuarters(),
                            new Step(ASSEMBLY, DRAG, BLENDER, "Drag everything into the blender.",
                                    halved("Chocolate bar"), halved("Granola bar"), CHOPPED_BANANA, "Strawberry", "Milk"),
                            new Step(COOKING, SHAKE, BLENDER, "Shake your phone to blend!"),
                            new Step(COOKING, DRAG, CUP, "Drag the smoothie into the cup.", "Smoothie"),
                    }).drink(0xFF9C5B3F, "Chocolate bar", 6f), // chocolate; a piece of chocolate bar ~6 cm

            new Recipe("taco", "Taco", R.drawable.food_taco,
                    new String[]{"Tortilla", "Ground beef", "Lettuce", "Tomato", "Cheese", "Water"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the tomato onto the cutting board.", "Tomato"),
                            Step.transform(ASSEMBLY, BOARD, "Fold your phone, then open it to cut the tomato in half!",
                                    "Tomato", "Halved tomato", R.drawable.ingredient_halved_tomato),
                            Step.transform(ASSEMBLY, BOARD, "Fold and open again to cut it into quarters!",
                                    "Halved tomato", "Quartered tomato", R.drawable.ingredient_quartered_tomato),
                            Step.transform(ASSEMBLY, BOARD, "Fold and open once more to dice it!",
                                    "Quartered tomato", DICED_TOMATO, R.drawable.ingredient_diced_tomato),
                            new Step(ASSEMBLY, DRAG, BOWL, "Drag the water and lettuce into the bowl.", "Water", "Lettuce"),
                            new Step(ASSEMBLY, SHAKE, BOWL, "Shake your phone to wash the lettuce."),
                            new Step(COOKING, DRAG, PAN, "Drag the ground beef into the pan.", "Ground beef"),
                            new Step(COOKING, TIMER, PAN, "Cook the beef until the timer rings."),
                            new Step(ASSEMBLY, DRAG, BOARD, "Build the taco: tortilla, cooked beef, lettuce, tomato and cheese.",
                                    "Tortilla", "Cooked beef", "Lettuce", DICED_TOMATO, "Cheese"),
                            new Step(ASSEMBLY, FOLD, BOARD, "Fold your phone to fold the taco."),
                    }),

            new Recipe("birria_quesadilla", "Birria Quesadilla", R.drawable.food_birria_quesadilla,
                    new String[]{"Tortilla", "Birria beef", "Cheese", "Onion & cilantro", "Consomme"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the tortilla onto the cutting board.", "Tortilla"),
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the cheese, birria beef, onion & cilantro onto the tortilla.",
                                    "Cheese", "Birria beef", "Onion & cilantro"),
                            new Step(ASSEMBLY, FOLD, BOARD, "Fold your phone to fold the quesadilla in half."),
                            new Step(COOKING, DRAG, PAN, "Drag the quesadilla onto the hot pan.", "Quesadilla"),
                            new Step(COOKING, TIMER, PAN, "Let it crisp until the timer rings."),
                            new Step(COOKING, DRAG, BOWL, "Drag the consomme into the bowl for dipping. Enjoy!", "Consomme"),
                    }).servedWith("Consomme"),

            // ---- Fruit recipes: fold the phone to break fruit in half ----

            new Recipe("tropical_smoothie", "Tropical Smoothie", R.drawable.ingredient_halved_mango,
                    new String[]{"Mango", "Coconut", "Pineapple", "Banana"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the mango onto the cutting board.", "Mango"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to split the mango in half!", "Mango"),
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the coconut onto the board.", "Coconut"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to crack the coconut open!", "Coconut"),
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the pineapple onto the board.", "Pineapple"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to cut the pineapple in half!", "Pineapple"),
                            dragBanana(), peelBanana(), cutBananaInHalf(), cutBananaInQuarters(),
                            new Step(ASSEMBLY, DRAG, BLENDER, "Drag the mango, coconut, pineapple and banana into the blender.",
                                    halved("Mango"), halved("Coconut"), halved("Pineapple"), CHOPPED_BANANA),
                            new Step(COOKING, SHAKE, BLENDER, "Shake your phone to blend!"),
                            new Step(COOKING, DRAG, CUP, "Drag the smoothie into the cup.", "Smoothie"),
                    }).drink(0xFFFFB02E, halved("Mango"), 8f, 10), // half a mango ~8 cm

            new Recipe("berry_blast", "Berry Blast Smoothie", R.drawable.ingredient_halved_strawberry,
                    new String[]{"Strawberry", "Blueberries", "Raspberries", "Banana", "Yogurt"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the strawberry onto the cutting board.", "Strawberry"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to slice the strawberry in half!", "Strawberry"),
                            dragBanana(), peelBanana(), cutBananaInHalf(), cutBananaInQuarters(),
                            new Step(ASSEMBLY, DRAG, BLENDER, "Drag the berries, banana and yogurt into the blender.",
                                    halved("Strawberry"), "Blueberries", "Raspberries", CHOPPED_BANANA, "Yogurt"),
                            new Step(COOKING, SHAKE, BLENDER, "Shake your phone to blend!"),
                            new Step(COOKING, DRAG, CUP, "Drag the smoothie into the cup.", "Smoothie"),
                    }).drink(0xFFB0245E, "Blueberries", 4f, 8), // a little pile of blueberries ~4 cm

            new Recipe("citrus_sunrise", "Citrus Sunrise Juice", R.drawable.ingredient_halved_orange,
                    new String[]{"Orange", "Grapefruit", "Lemon slice", "Ice"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the orange onto the cutting board.", "Orange"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to cut the orange in half!", "Orange"),
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the grapefruit onto the board.", "Grapefruit"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to cut the grapefruit in half!", "Grapefruit"),
                            new Step(ASSEMBLY, DRAG, BOWL, "Drag the orange and grapefruit halves into the bowl.",
                                    halved("Orange"), halved("Grapefruit")),
                            new Step(COOKING, SHAKE, BOWL, "Shake your phone to squeeze out the juice!"),
                            new Step(COOKING, DRAG, CUP, "Drag the juice, 3 ice cubes and a lemon slice into the cup.",
                                    "Juice", "Ice", "Ice", "Ice", "Lemon slice"),
                    }).drink(0xFFFF8C1A, halved("Orange"), 7.5f, 6) // half an orange ~7.5 cm
                    .whisksInto("Juice"),

            new Recipe("dragon_fruit_bowl", "Dragon Fruit Bowl", R.drawable.ingredient_halved_dragon_fruit,
                    new String[]{"Dragon fruit", "Kiwi", "Banana", "Blueberries", "Granola"},
                    new Step[]{
                            new Step(ASSEMBLY, DRAG, BOARD, "Drag the dragon fruit and kiwi onto the cutting board.",
                                    "Dragon fruit", "Kiwi"),
                            Step.split(ASSEMBLY, BOARD, "Fold your phone to split the dragon fruit!", "Dragon fruit"),
                            Step.split(ASSEMBLY, BOARD, "Fold again to split the kiwi!", "Kiwi"),
                            dragBanana(), peelBanana(), cutBananaInHalf(), cutBananaInQuarters(),
                            new Step(ASSEMBLY, DRAG, BLENDER, "Drag the dragon fruit and banana into the blender.",
                                    halved("Dragon fruit"), CHOPPED_BANANA),
                            new Step(COOKING, SHAKE, BLENDER, "Shake your phone to blend!"),
                            new Step(ASSEMBLY, DRAG, BOWL, "Pour the smoothie into the bowl.", "Smoothie"),
                            new Step(ASSEMBLY, DRAG, BOWL, "Top it with kiwi, blueberries and granola.",
                                    halved("Kiwi"), "Blueberries", "Granola"),
                    }).smoothieBowl(0xFFE0307A, halved("Kiwi"), "Blueberries", "Granola") // dragon fruit pink
    ));

    // ---- Banana: fold and open to peel it, then again to cut it in half, then into quarters ----

    private static Step dragBanana() {
        return new Step(ASSEMBLY, DRAG, BOARD, "Drag the banana onto the cutting board.", "Banana");
    }

    private static Step peelBanana() {
        return Step.transform(ASSEMBLY, BOARD, "Fold your phone, then open it to peel the banana!",
                "Banana", "Peeled banana",
                R.drawable.banana_peeling, R.drawable.ingredient_peeled_banana);
    }

    private static Step cutBananaInHalf() {
        return Step.transform(ASSEMBLY, BOARD, "Fold and open again to cut the banana in half!",
                "Peeled banana", "Halved banana", R.drawable.ingredient_halved_banana);
    }

    private static Step cutBananaInQuarters() {
        return Step.transform(ASSEMBLY, BOARD, "Fold and open once more to cut it into quarters!",
                "Halved banana", CHOPPED_BANANA, R.drawable.ingredient_chopped_banana);
    }

    /** Looks up a recipe by its id, or returns null if there is none. */
    public static Recipe byId(String id) {
        for (Recipe recipe : ALL) {
            if (recipe.id.equals(id)) {
                return recipe;
            }
        }
        return null;
    }
}
