package edu.hitsz.aircraftwar2026.ranking;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import edu.hitsz.aircraftwar2026.DifficultyActivity;
import edu.hitsz.aircraftwar2026.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.Before;
import org.junit.After;
import androidx.test.platform.app.InstrumentationRegistry;

@RunWith(AndroidJUnit4.class)
public class RankingNavigationTest {
    @Before public void connectTestStore() {
        TestRankingStore store = new TestRankingStore();
        RankingStores.installFactory(context -> store);
    }
    @After public void reset() { RankingStores.resetFactory(); }
    private void waitEmpty(int textId) throws Exception {
        String text = InstrumentationRegistry.getInstrumentation().getTargetContext().getString(textId);
        RankingTestSupport.await(() -> RankingTestSupport.textIs(R.id.rank_empty, text));
    }
    @Test
    public void rankingEntrySwitchesDifficultyAndReturnsToSelection() throws Exception {
        try (ActivityScenario<DifficultyActivity> scenario =
                     ActivityScenario.launch(DifficultyActivity.class)) {
            onView(withId(R.id.button_ranking)).perform(click());
            onView(withId(R.id.rank_normal)).check(matches(isChecked()));
            waitEmpty(R.string.rank_empty_normal);
            onView(withText(R.string.rank_empty_normal)).check(matches(isDisplayed()));
            onView(withId(R.id.rank_easy)).perform(click());
            waitEmpty(R.string.rank_empty_easy);
            onView(withText(R.string.rank_empty_easy)).check(matches(isDisplayed()));
            onView(withId(R.id.rank_hard)).perform(click());
            waitEmpty(R.string.rank_empty_hard);
            onView(withText(R.string.rank_empty_hard)).check(matches(isDisplayed()));
            onView(withId(R.id.button_rank_back)).perform(click());
            onView(withId(R.id.button_easy)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void selectedDifficultySurvivesActivityRecreation() throws Exception {
        try (ActivityScenario<RankingActivity> scenario =
                     ActivityScenario.launch(RankingActivity.class)) {
            onView(withId(R.id.rank_hard)).perform(click());
            scenario.recreate();
            waitEmpty(R.string.rank_empty_hard);
            onView(withId(R.id.rank_hard)).check(matches(isChecked()));
            onView(withText(R.string.rank_empty_hard)).check(matches(isDisplayed()));
        }
    }
}
