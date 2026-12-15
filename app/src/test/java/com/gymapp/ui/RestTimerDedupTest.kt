package com.gymapp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestTimerDedupTest {

    @Test
    fun shouldNotify_firesOncePerEndMillisAndAgainForNewTimer() {
        val dedup = RestFinishedAlertDedup()
        assertTrue(dedup.shouldNotify(1_700_000_000_000L))
        assertFalse(dedup.shouldNotify(1_700_000_000_000L))
        assertTrue(dedup.shouldNotify(1_700_000_090_000L))
        assertFalse(dedup.shouldNotify(1_700_000_090_000L))
        assertTrue(dedup.shouldNotify(0L))
    }
}
