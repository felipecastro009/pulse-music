package com.wave.music

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MuzoCredentialStoreTest {
    @Test fun keyIsEncryptedAtRestAndRemovedOnClear() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testDir = java.io.File(context.noBackupFilesDir, "muzo-store-test-${System.nanoTime()}").apply { mkdirs() }
        val store = AndroidMuzoCredentialStore(testDir)
        val key = "muzo_live_device_test_123456"
        try {
            store.clear()
            assertEquals(true, store.write(key))
            assertEquals(key, store.read())
            val file = java.io.File(testDir, "muzo-key.bin")
            val raw = file.readBytes()
            assertFalse(String(raw, Charsets.ISO_8859_1).contains(key))
            store.clear()
            assertNull(store.read())
            assertFalse(file.exists())
        } finally {
            store.clear()
            testDir.deleteRecursively()
        }
    }
}
