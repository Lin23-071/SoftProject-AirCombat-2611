package edu.hitsz.aircraftwar2026.ranking;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static org.hamcrest.Matchers.anything;
import static org.junit.Assert.*;
import static edu.hitsz.aircraftwar2026.ranking.RankingTestSupport.*;

import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import edu.hitsz.aircraftwar2026.MainActivity;
import edu.hitsz.aircraftwar2026.R;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class RankingWorkflowTest {
    private TestRankingStore store;
    @Before public void connect() {
        store = new TestRankingStore();
        RankingStores.installFactory(context -> store);
    }
    @After public void reset() {
        if (store.saveGate != null) store.saveGate.countDown();
        if (store.loadGate != null) store.loadGate.countDown();
        RankingStores.resetFactory();
    }
    private String string(int id) {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getString(id);
    }
    private RankAdapter adapter() {
        RankingActivity a = resumed(RankingActivity.class);
        return a == null ? null : (RankAdapter) ((ListView) a.findViewById(R.id.rank_list)).getAdapter();
    }
    private void waitCount(int count) throws Exception {
        await(() -> adapter() != null && adapter().getCount() == count
                && !string(R.string.rank_loading).equals(((TextView) resumed(RankingActivity.class)
                .findViewById(R.id.rank_empty)).getText().toString()));
    }
    private void chooseDelete(int position) {
        onData(anything()).inAdapterView(withId(R.id.rank_list)).atPosition(position)
                .onChildView(withId(R.id.item_rank_delete)).perform(click());
    }
    private Intent gameIntent() {
        return new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(), MainActivity.class)
                .putExtra("difficulty", "hard").putExtra("music_on", false);
    }

    @Test public void duplicatesDeleteByIdCancelDoesNothingAndLastDeleteShowsEmpty() throws Exception {
        store.records.put("b", new RankRecord("b", "同名", 900, "normal", 10));
        store.records.put("a", new RankRecord("a", "同名", 900, "normal", 10));
        try (ActivityScenario<RankingActivity> scenario = ActivityScenario.launch(RankingActivity.class)) {
            waitCount(2);
            scenario.onActivity(a -> assertEquals("a", adapter().getItem(0).getRecordId()));
            chooseDelete(1);
            onView(withText(R.string.rank_cancel)).inRoot(isDialog()).perform(click());
            assertEquals(2, store.size());
            chooseDelete(1);
            onView(withText(R.string.rank_delete)).inRoot(isDialog()).perform(click());
            waitCount(1);
            assertTrue(store.records.containsKey("a"));
            assertFalse(store.records.containsKey("b"));
            chooseDelete(0);
            onView(withText(R.string.rank_delete)).inRoot(isDialog()).perform(click());
            await(() -> textIs(R.id.rank_empty, string(R.string.rank_empty_normal)));
            assertEquals(0, store.size());
        }
    }

    @Test public void unavailableAndReadFailureOfferRetryInsteadOfFakeEmptyList() throws Exception {
        RankingStores.resetFactory();
        try (ActivityScenario<RankingActivity> scenario = ActivityScenario.launch(RankingActivity.class)) {
            await(() -> textIs(R.id.rank_empty, string(R.string.rank_load_failed)));
            onView(withId(R.id.button_rank_retry)).check(matches(isDisplayed()));
            store.failLoad = true;
            RankingStores.installFactory(context -> store);
            onView(withId(R.id.button_rank_retry)).perform(click());
            await(() -> textIs(R.id.rank_empty, string(R.string.rank_load_failed)));
            store.failLoad = false;
            onView(withId(R.id.button_rank_retry)).perform(click());
            await(() -> textIs(R.id.rank_empty, string(R.string.rank_empty_normal)));
        }
    }

    @Test public void failedDeletionKeepsRecord() throws Exception {
        store.records.put("a", new RankRecord("a", "保留", 99, "normal", 10));
        store.failDelete = true;
        try (ActivityScenario<RankingActivity> scenario = ActivityScenario.launch(RankingActivity.class)) {
            waitCount(1);
            chooseDelete(0);
            onView(withText(R.string.rank_delete)).inRoot(isDialog()).perform(click());
            await(() -> resumed(RankingActivity.class) != null
                    && !(Boolean) field(resumed(RankingActivity.class), "deleting"));
            assertEquals(1, store.size());
            scenario.onActivity(a -> assertEquals(1, adapter().getCount()));
        }
    }

    @Test public void blankNameIsRejectedAndSaveRetryReusesIdAfterRecreation() throws Exception {
        store.failSave = true;
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(gameIntent())) {
            endGame();
            onView(withId(R.id.score_entry_name)).inRoot(isDialog()).perform(replaceText("   "), closeSoftKeyboard());
            onView(withText(R.string.rank_save)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.score_entry_name)).inRoot(isDialog()).check(matches(hasErrorText(string(R.string.rank_name_required))));
            assertEquals(0, store.saveIds.size());
            onView(withId(R.id.score_entry_name)).inRoot(isDialog()).perform(replaceText("卷"), closeSoftKeyboard());
            onView(withText(R.string.rank_save)).inRoot(isDialog()).perform(click());
            await(() -> dialog(resumed(MainActivity.class)).findViewById(R.id.score_entry_error).getVisibility() == View.VISIBLE);
            String id = store.saveIds.get(0);
            scenario.recreate();
            onView(withId(R.id.score_entry_name)).inRoot(isDialog()).check(matches(withText("卷")));
            store.failSave = false;
            onView(withText(R.string.rank_save)).inRoot(isDialog()).perform(click());
            waitCount(1);
            assertEquals(1, store.size());
            assertEquals(id, store.saveIds.get(1));
            RankRecord record = store.records.get(id);
            assertEquals(321, record.getScore());
            assertEquals("hard", record.getDifficulty());
        }
    }

    @Test public void inFlightSaveSurvivesRotationWithoutSecondWrite() throws Exception {
        store.saveGate = new CountDownLatch(1);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(gameIntent())) {
            endGame();
            onView(withId(R.id.score_entry_name)).inRoot(isDialog()).perform(replaceText("Q"), closeSoftKeyboard());
            onView(withText(R.string.rank_save)).inRoot(isDialog()).perform(click());
            assertTrue(store.saveEntered.await(5, TimeUnit.SECONDS));
            scenario.recreate();
            onView(withText(R.string.rank_saving)).inRoot(isDialog()).check(matches(isNotEnabled()));
            assertEquals(1, store.saveIds.size());
            store.saveGate.countDown();
            waitCount(1);
            assertEquals(1, store.saveIds.size());
        }
    }

    @Test public void staleDifficultyReadCannotOverwriteNewSelection() throws Exception {
        store.loadGate = new CountDownLatch(1);
        store.records.put("n", new RankRecord("n", "普通记录", 900, "normal", 10));
        store.records.put("h", new RankRecord("h", "困难记录", 10, "hard", 10));
        try (ActivityScenario<RankingActivity> scenario = ActivityScenario.launch(RankingActivity.class)) {
            assertTrue(store.loadEntered.await(5, TimeUnit.SECONDS));
            onView(withId(R.id.rank_hard)).perform(click());
            store.loadGate.countDown();
            waitCount(1);
            scenario.onActivity(a -> assertEquals("h", adapter().getItem(0).getRecordId()));
        }
    }

    @Test public void recycledRowResetsHighlightTextAndDeleteTarget() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            AtomicReference<RankRecord> clicked = new AtomicReference<>();
            android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            RankAdapter adapter = new RankAdapter(context, clicked::set);
            adapter.replaceRecords(Arrays.asList(new RankRecord("c", "第三", 40, "normal", 10),
                    new RankRecord("a", "第一", 100, "normal", 10),
                    new RankRecord("b", "第二", 100, "normal", 20)));
            ListView parent = new ListView(context);
            View row = adapter.getView(0, null, parent);
            assertNotEquals(0, ((ColorDrawable) row.getBackground()).getColor());
            View reused = adapter.getView(2, row, parent);
            assertSame(row, reused);
            assertEquals(0, ((ColorDrawable) reused.getBackground()).getColor());
            assertEquals("3", ((TextView) reused.findViewById(R.id.item_rank_position)).getText().toString());
            assertEquals("第三", ((TextView) reused.findViewById(R.id.item_rank_name)).getText().toString());
            reused.findViewById(R.id.item_rank_delete).performClick();
            assertEquals("c", clicked.get().getRecordId());
        });
    }
}
