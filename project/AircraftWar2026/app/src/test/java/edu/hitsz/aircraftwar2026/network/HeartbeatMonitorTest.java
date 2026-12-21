package edu.hitsz.aircraftwar2026.network;

import org.junit.Test;
import static org.junit.Assert.*;

public class HeartbeatMonitorTest {
    @Test public void inactiveMonitorDoesNotSendOrTimeout() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        assertFalse(monitor.shouldPing(100_000));
        assertFalse(monitor.isTimedOut(100_000));
        assertFalse(monitor.recordPong("old", 100_000));
    }

    @Test public void firstPingIsDueAfterFiveSeconds() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(1_000);
        assertFalse(monitor.shouldPing(5_999));
        assertTrue(monitor.shouldPing(6_000));
    }

    @Test public void enqueueingPingsDoesNotProveTheConnectionIsAlive() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        assertTrue(monitor.recordPing("p1", 5_000));
        assertFalse(monitor.shouldPing(9_999));
        assertTrue(monitor.recordPing("p2", 10_000));
        assertFalse(monitor.isTimedOut(14_999));
        assertTrue(monitor.isTimedOut(15_000));
        assertFalse(monitor.shouldPing(15_000));
    }

    @Test public void matchingPongMovesTheTimeoutDeadline() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        assertTrue(monitor.recordPong("p1", 5_100));
        assertFalse(monitor.isTimedOut(20_099));
        assertTrue(monitor.isTimedOut(20_100));
    }

    @Test public void unknownPongCannotKeepAConnectionAlive() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        assertFalse(monitor.recordPong("other", 14_000));
        assertTrue(monitor.isTimedOut(15_000));
    }

    @Test public void duplicatePongCannotExtendTheDeadlineTwice() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        assertTrue(monitor.recordPong("p1", 5_100));
        assertFalse(monitor.recordPong("p1", 19_000));
        assertTrue(monitor.isTimedOut(20_100));
    }

    @Test public void validOutstandingPongsCanArriveOutOfOrder() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        monitor.recordPing("p2", 10_000);
        assertTrue(monitor.recordPong("p2", 10_100));
        assertTrue(monitor.recordPong("p1", 11_000));
        assertFalse(monitor.isTimedOut(25_999));
    }

    @Test public void pongCannotReviveAnAlreadyExpiredConnection() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        assertFalse(monitor.recordPong("p1", 15_000));
        assertTrue(monitor.isTimedOut(15_000));
    }

    @Test public void stopCancelsOutstandingRequestsAndTimeouts() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("p1", 5_000);
        monitor.stop();
        assertFalse(monitor.recordPong("p1", 6_000));
        assertFalse(monitor.shouldPing(100_000));
        assertFalse(monitor.isTimedOut(100_000));
    }

    @Test public void newConnectionRejectsOldConnectionPong() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("old", 5_000);
        monitor.start(6_000);
        assertFalse(monitor.recordPong("old", 6_100));
        assertTrue(monitor.recordPing("new", 11_000));
        assertTrue(monitor.recordPong("new", 11_100));
    }

    @Test public void emptyOrReusedRequestIdsAreNotTracked() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        assertFalse(monitor.recordPing(null, 5_000));
        assertFalse(monitor.recordPing(" ", 5_000));
        assertTrue(monitor.recordPing("same", 5_000));
        assertFalse(monitor.recordPing("same", 10_000));
    }

    @Test public void veryOldPingIsRejectedEvenIfNewerPongsKeepConnectionAlive() {
        HeartbeatMonitor monitor = new HeartbeatMonitor();
        monitor.start(0);
        monitor.recordPing("old", 5_000);
        monitor.recordPing("recent", 10_000);
        assertTrue(monitor.recordPong("recent", 10_100));
        monitor.recordPing("new", 15_000);
        assertFalse(monitor.recordPong("old", 20_000));
        assertTrue(monitor.recordPong("new", 20_000));
    }
}
