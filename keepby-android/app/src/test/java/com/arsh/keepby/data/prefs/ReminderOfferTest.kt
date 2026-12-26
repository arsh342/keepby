package com.arsh.keepby.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReminderOfferTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun onlyOneSaveCanClaimTheOfferAndDismissalSurvivesRestart() = runBlocking {
        val file = files.root.resolve("reminders.preferences_pb")
        suspend fun withStore(block: suspend (UserPrefsStore) -> Unit) {
            val job = SupervisorJob()
            try {
                val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file }
                block(UserPrefsStore(store))
            } finally {
                job.cancelAndJoin()
            }
        }
        withStore { prefs ->
            val results = List(4) { async { prefs.claimReminderOffer() } }.awaitAll()
            assertEquals(1, results.count { it })
        }
        withStore { prefs -> assertFalse(prefs.claimReminderOffer()) }
    }
}
