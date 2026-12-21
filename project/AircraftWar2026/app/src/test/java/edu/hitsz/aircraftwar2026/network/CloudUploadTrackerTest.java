package edu.hitsz.aircraftwar2026.network;

import org.junit.Test;
import static org.junit.Assert.*;

public class CloudUploadTrackerTest {
    @Test public void concurrentClicksDoNotCreateASecondUpload() {
        CloudUploadTracker tracker = new CloudUploadTracker();
        assertEquals(CloudUploadTracker.State.IDLE, tracker.state("key"));
        long token = tracker.begin("key");
        assertTrue(token > 0);
        assertEquals(0, tracker.begin("key"));
        assertEquals(CloudUploadTracker.State.UPLOADING, tracker.state("key"));
    }
    @Test public void confirmedUploadCannotBeResubmittedInSameSession() {
        CloudUploadTracker tracker = new CloudUploadTracker();
        assertTrue(tracker.complete("key", tracker.begin("key"), true));
        assertEquals(CloudUploadTracker.State.UPLOADED, tracker.state("key"));
        assertEquals(0, tracker.begin("key"));
    }
    @Test public void failedUploadCanRetryAndOldCallbackCannotReplaceIt() {
        CloudUploadTracker tracker = new CloudUploadTracker();
        long old = tracker.begin("key");
        assertTrue(tracker.complete("key", old, false));
        assertEquals(CloudUploadTracker.State.FAILED, tracker.state("key"));
        long retry = tracker.begin("key");
        assertTrue(retry > old);
        assertFalse(tracker.complete("key", old, true));
        assertEquals(CloudUploadTracker.State.UPLOADING, tracker.state("key"));
        assertTrue(tracker.complete("key", retry, true));
    }
    @Test public void repeatedCompletionCannotTurnSuccessIntoFailure() {
        CloudUploadTracker tracker = new CloudUploadTracker();
        long token = tracker.begin("key");
        tracker.complete("key", token, true);
        assertFalse(tracker.complete("key", token, false));
        assertEquals(CloudUploadTracker.State.UPLOADED, tracker.state("key"));
    }
    @Test public void serverChangesHaveSeparateUploadStates() {
        CloudUploadTracker tracker = new CloudUploadTracker();
        String old = CloudUploadTracker.key(CloudEndpoint.parse("http://localhost:8080"), "record1");
        String other = CloudUploadTracker.key(CloudEndpoint.parse("http://localhost:8081"), "record1");
        tracker.complete(old, tracker.begin(old), true);
        assertEquals(CloudUploadTracker.State.IDLE, tracker.state(other));
        assertEquals(old, CloudUploadTracker.key(CloudEndpoint.parse("HTTP://LOCALHOST:8080/"), "record1"));
    }
}
