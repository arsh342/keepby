package com.arsh.keepby.domain.automation

import org.junit.Assert.*
import org.junit.Test

class FolderBatchTest {
    @Test fun retriesOnceWithoutBlockingNewFiles() {
        val first = FolderBatch(setOf("old", "busy"), setOf("old"), emptySet())
        assertEquals(listOf("busy"), first.pending)
        first.record("busy", false)
        assertFalse("busy" in first.seen)
        val next = FolderBatch(setOf("busy", "new"), first.seen, first.retry)
        assertEquals(listOf("new", "busy"), next.pending)
        next.record("busy", false)
        next.record("new", true)
        assertEquals(setOf("new", "busy"), next.seen)
        assertTrue(next.retry.isEmpty())
    }

    @Test fun keepsBatchesBoundedAndForgetsRemovedFiles() {
        val keys = (1..14).map { it.toString() }.toSet()
        val batch = FolderBatch(keys, setOf("removed"), setOf("1", "gone"))
        assertEquals(10, batch.pending.size)
        assertFalse("1" in batch.pending)
        assertTrue(batch.seen.isEmpty())
        assertEquals(setOf("1"), batch.retry)
        batch.record("1", true)
        assertTrue(batch.retry.isEmpty())
    }
}
