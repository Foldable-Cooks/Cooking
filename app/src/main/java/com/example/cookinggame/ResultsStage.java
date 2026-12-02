package com.example.cookinggame;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * RESULTS: shown after the last step.
 * Left page: the finished dish. Right page: score, then back to the recipe book.
 */
public class ResultsStage extends GameStage {

    public ResultsStage(Gameplay game) {
        super(game);
    }

    @Override
    public Stage getType() {
        return Stage.RESULTS;
    }

    @Override
    public int getLeftPageLayout() {
        return R.layout.stage_results_left;
    }

    @Override
    public int getRightPageLayout() {
        return R.layout.stage_results_right;
    }

    @Override
    public void onEnter() {
        Recipe recipe = game.getRecipe();

        PixelArt.setImage(leftPage.findViewById(R.id.resultPlate), R.drawable.station_plate);
        ImageView dishImage = leftPage.findViewById(R.id.resultDishImage);
        if (recipe.isCupDrink()) {
            // The real cup from the kitchen: ice and mix-ins still bob until they settle.
            dishImage.setVisibility(View.GONE);
            CupView cup = leftPage.findViewById(R.id.resultCup);
            cup.setVisibility(View.VISIBLE);
            cup.setContents(game.getCupContents());
            cup.setFruit(recipe.mainFruit, recipe.mainFruitCm, recipe.mainFruitShiftPx);
        } else if (recipe.isSmoothieBowl()) {
            // The real bowl from the kitchen, from above, with the toppings where they were put.
            dishImage.setVisibility(View.GONE);
            leftPage.findViewById(R.id.resultPlate).setVisibility(View.GONE);
            BowlView bowl = leftPage.findViewById(R.id.resultBowl);
            bowl.setVisibility(View.VISIBLE);
            bowl.setContents(game.getBowlContents());
        } else {
            dishImage.setImageDrawable(FoodArt.dish(leftPage.getContext(), recipe));
        }
        ((TextView) leftPage.findViewById(R.id.resultDishName)).setText(recipe.name);

        // PLACEHOLDER score: always 3 stars until there is real scoring.
        //((TextView) rightPage.findViewById(R.id.resultStars)).setText(R.string.results_stars_placeholder);

        int score = game.getScore();

        int stars = calculateStars(score);

        TextView starsView = rightPage.findViewById(R.id.resultStars);
        starsView.setText(getStarsText(stars));

        TextView scoreView = rightPage.findViewById(R.id.resultScore);
        scoreView.setText("Score: " + score + " / 100");

        int steps = recipe.steps.length;
        ((TextView) rightPage.findViewById(R.id.resultSteps)).setText(
                game.getString(R.string.results_steps, steps, steps));

        long seconds = game.getElapsedMillis() / 1000;
        ((TextView) rightPage.findViewById(R.id.resultTime)).setText(
                game.getString(R.string.results_time, (int) (seconds / 60), (int) (seconds % 60)));

        rightPage.findViewById(R.id.cookAgainButton).setOnClickListener(v -> game.cookAgain());
        rightPage.findViewById(R.id.backToRecipesButton).setOnClickListener(v -> game.returnToRecipeBook());
    }

    private int calculateStars(int score) {
        if (score <= 20) {
            return 1;
        }
        else if (score <= 40) {
            return 2;
        }
        else if (score <= 60) {
            return 3;
        }
        else if (score <= 85) {
            return 4;
        }
        else {
            return 5;
        }
    }

    private String getStarsText(int stars) {
        StringBuilder result = new StringBuilder();

        for (int i=0; i < stars; i++) {
            result.append("★");
        }

        for (int i = stars; i < 5; i++){
            result.append("☆");
        }

        return result.toString();
    }
}
