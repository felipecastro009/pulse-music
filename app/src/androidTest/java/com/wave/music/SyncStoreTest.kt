package com.wave.music

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncStoreTest {
    @Test fun outboxCoalescesLastIntentAndPersistsAcrossDatabaseReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "sync-store-test-${System.nanoTime()}.db"
        val first = SyncOutboxRow(
            accountScope = "test-scope",
            kind = SyncKind.LIKE,
            targetId = "video-1",
            value = "true",
            createdAtMs = 1_000L
        )
        val db = Room.databaseBuilder(context, LocalLibrary::class.java, name).build()
        try {
            val dao = db.syncDao()
            dao.insertOutbox(first)
            dao.cancelPending("test-scope", SyncKind.LIKE, "video-1")
            dao.insertOutbox(first.copy(value = "false", createdAtMs = 1_001L))
            assertEquals(1, dao.countPending("test-scope"))
            assertEquals("false", dao.pendingFor("test-scope", SyncKind.LIKE, "video-1")?.value)
            val due = dao.nextDue("test-scope", 1_002L)
            assertEquals("false", due?.value)
            dao.putMeta(SyncMetaRow("test-scope", lastSuccessAtMs = 1_003L))
        } finally {
            db.close()
        }
        val reopened = Room.databaseBuilder(context, LocalLibrary::class.java, name).build()
        try {
            val row = reopened.syncDao().nextDue("test-scope", 1_004L)
            assertEquals("false", row?.value)
            assertEquals(1_003L, reopened.syncDao().meta("test-scope")?.lastSuccessAtMs)
        } finally {
            reopened.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun reorderPreservesOccurrenceIdentityAndUpdatesPositions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, LocalLibrary::class.java).build()
        try {
            val dao = db.dao()
            val id = dao.createPlaylistWithTracks("Sync", listOf("A", "B", "A", "C"))
            val before = dao.entries(id).first()
            assertEquals(listOf(0, 1, 2, 3), before.map { it.position })
            val reversed = before.reversed()
            dao.reorderEntries(id, reversed)
            val after = dao.entries(id).first()
            assertEquals(before.map { it.id }.reversed(), after.map { it.id })
            assertEquals(listOf(0, 1, 2, 3), after.map { it.position })
            assertEquals(listOf("C", "A", "B", "A"), after.map { it.snapshot })
        } finally {
            db.close()
        }
    }

    @Test fun perAccountSyncPreferencesAreIsolatedAndLegacyHistoryIsFallback() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "sync-prefs-test-${System.nanoTime()}"
        val prefs = context.getSharedPreferences(name, 0)
        try {
            assertNull(SyncPreferences.autoDecision(prefs, "scope-a"))
            SyncPreferences.setAuto(prefs, "scope-a", true)
            assertTrue(SyncPreferences.autoDecision(prefs, "scope-a") == true)
            assertNull(SyncPreferences.autoDecision(prefs, "scope-b"))
            assertFalse(SyncPreferences.historyEnabled(prefs, "scope-a"))
            prefs.edit().putBoolean("sync_history_enabled", true).commit()
            assertTrue(SyncPreferences.historyEnabled(prefs, "scope-a"))
            SyncPreferences.setHistory(prefs, "scope-a", false)
            assertFalse(SyncPreferences.historyEnabled(prefs, "scope-a"))
            assertTrue(SyncPreferences.historyEnabled(prefs, "scope-b"))
            SyncPreferences.markPreviewSeen(prefs, "scope-a")
            assertTrue(SyncPreferences.previewSeen(prefs, "scope-a"))
            assertFalse(SyncPreferences.previewSeen(prefs, "scope-b"))
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun outboxQueriesAndCancellationAreIsolatedPerAccount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, LocalLibrary::class.java).build()
        try {
            val dao = db.syncDao()
            dao.insertOutbox(SyncOutboxRow(accountScope = "account-a", kind = SyncKind.LIKE, targetId = "v1", value = "true", createdAtMs = 1_000L))
            dao.insertOutbox(SyncOutboxRow(accountScope = "account-b", kind = SyncKind.LIKE, targetId = "v2", value = "true", createdAtMs = 1_000L))
            assertEquals("v1", dao.nextDue("account-a", 2_000L)?.targetId)
            assertEquals("v2", dao.nextDue("account-b", 2_000L)?.targetId)
            dao.cancelPendingKind("account-a", SyncKind.LIKE)
            assertEquals(0, dao.countPending("account-a"))
            assertEquals(1, dao.countPending("account-b"))
            assertEquals("v2", dao.nextDue("account-b", 2_000L)?.targetId)
        } finally {
            db.close()
        }
    }
}
