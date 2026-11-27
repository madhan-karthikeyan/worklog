package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.TimeZone

class SessionReviewTest {
    private fun platform() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    private suspend fun fixture(block: suspend (Repository) -> Unit) {
        val dir = Files.createTempDirectory("worklog-session-review").toFile(); val db = openDatabase(File(dir, "journal.db").path)
        try { val r = Repository(db, platform()); r.initialize(); block(r) } finally { db.close(); dir.deleteRecursively() }
    }
    private suspend fun measured(r: Repository): SessionRow {
        val start = dayBounds(shiftDate(today(), -2)).first + 9 * 3_600_000
        val row = SessionRow(newId(), null, "ENDED", start, start + 50 * 60_000, 30 * 60_000, "old-boot", null, 4, false)
        r.dao.putSession(row)
        r.dao.putInterval(SessionIntervalRow(newId(), row.id, "old-boot", start, 1000, start + 10 * 60_000, 601000, 601000, false))
        r.dao.putInterval(SessionIntervalRow(newId(), row.id, "old-boot", start + 30 * 60_000, 1_801_000, start + 50 * 60_000, 3_001_000, 3_001_000, false))
        return row
    }
    private suspend fun data(r: Repository) = JournalData(sessions = r.dao.sessionList(), intervals = r.dao.intervals(), sessionReviews = r.dao.sessionReviewList())
    @Test fun genuineVersionFiveMigrationAddsOnlyReviewTableAndPreservesTimerAndRawText() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("worklog-v6").toFile(); val file = File(dir, "journal.db")
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/5.json").readText()).jsonObject["database"]!!.jsonObject
        BundledSQLiteDriver().open(file.path).use { c ->
            schema["entities"]!!.jsonArray.forEach { value -> val e = value.jsonObject; val name = e["tableName"]!!.jsonPrimitive.content
                c.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name)); e["indices"]?.jsonArray?.forEach { c.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name)) }
            }
            c.execSQL("INSERT INTO raw_notes VALUES ('n','r',10,20)")
            c.prepare("INSERT INTO raw_revisions VALUES ('r','n',1,?,?,10)").use { it.bindText(1,"  Keep original 🧪\n"); it.bindText(2,sha256("  Keep original 🧪\n")); it.step() }
            c.execSQL("INSERT INTO work_sessions VALUES ('s',NULL,'ENDED',10,2000,1234,'boot',NULL,7,0,NULL,NULL)")
            c.execSQL("INSERT INTO session_intervals VALUES ('i','s','boot',10,100,1244,1334,1334,0)")
            c.execSQL("PRAGMA user_version=5")
        }
        val db = openDatabase(file.path)
        try { assertEquals("  Keep original 🧪\n", db.dao().revision("r")!!.text); assertEquals(1234L, db.dao().session("s")!!.knownActiveMs); assertEquals(7L, db.dao().session("s")!!.revision); assertEquals(1334L, db.dao().intervals().single().endedMono); assertTrue(db.dao().sessionReviewList().isEmpty()) }
        finally { db.close(); dir.deleteRecursively() }
    }
    @Test fun trimmingAcrossAPauseKeepsOnlyRecordedSpansAndPreservesOriginals() = runBlocking<Unit> { fixture { r ->
        val s = measured(r); val original = r.dao.intervals()
        val review = r.reviewSession(s.id, 0, "Fixed missing header", s.startedAt + 35 * 60_000, false)!!
        assertEquals("END_CORRECTION", review.reason)
        assertEquals(15 * 60_000L, data(r).workTimeTotals(localDate(s.startedAt), localDate(s.endedAt!!)).timerMs)
        assertEquals(original, r.dao.intervals()); assertEquals(s, r.dao.session(s.id))
        r.reviewSession(s.id, 1, review.summary, s.startedAt + 20 * 60_000, false)
        assertEquals(10 * 60_000L, data(r).workTimeTotals(localDate(s.startedAt), localDate(s.endedAt)).timerMs)
    } }
    @Test fun exclusionAndRestoreKeepAnAppendOnlyHistoryAndDoNotAddLinkedActivityTime() = runBlocking<Unit> { fixture { r ->
        val s = measured(r)
        r.reviewSession(s.id, 0, "Accidental timer", null, true)
        assertEquals(0L, data(r).workTimeTotals(localDate(s.startedAt), localDate(s.endedAt!!)).timerMs)
        r.reviewSession(s.id, 1, "Reviewed", null, false)
        assertEquals(30 * 60_000L, data(r).workTimeTotals(localDate(s.startedAt), localDate(s.endedAt)).timerMs)
        assertEquals(listOf(2,1), r.dao.sessionReviewList().map { it.sequence }); assertTrue(r.dao.sessionReviewList().last().excluded)
        val snap = snapshotDatabase(r.db); validateSnapshot(snap); r.restoreBackup(snap)
        assertEquals(snap.sessionReviews, r.dao.sessionReviewList()); assertEquals(s, r.dao.session(s.id))
    } }
    @Test fun invalidLiveStaleAndFutureReviewsCannotChangeHistory() = runBlocking<Unit> { fixture { r ->
        val s = measured(r); val original = r.dao.intervals()
        for (cutoff in listOf(s.startedAt - 1, s.endedAt!! + 1, wallTime() + 1000)) assertThrows(IllegalArgumentException::class.java) { runBlocking { r.reviewSession(s.id,0,"",cutoff,false) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.reviewSession(s.id,0,"x".repeat(4001),null,false) } }
        r.reviewSession(s.id,0,"First review",null,false)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.reviewSession(s.id,0,"Stale review",null,true) } }
        val active = r.startSession(null)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.reviewSession(active.id,0,"Live",null,true) } }
        assertEquals(1,r.dao.sessionReviewList().size); assertEquals(original, r.dao.intervals().filter { it.sessionId==s.id })
    } }
    @Test fun concurrentReviewsRequireTheLatestVersion() = runBlocking<Unit> { fixture { r ->
        val s = measured(r)
        val results = coroutineScope { List(2) { index -> async(Dispatchers.Default) { runCatching { r.reviewSession(s.id,0,"Review $index",null,false) }.isSuccess } }.awaitAll() }
        assertEquals(1, results.count { it }); assertEquals(1,r.dao.sessionReviewList().size)
    } }
    @Test fun interruptedFinishAndInvalidRecoveryAreAtomicAndNeverIncludeTheUnknownGap() = runBlocking<Unit> { fixture { r ->
        val start = wallTime()-600_000
        val s = SessionRow(newId(),null,"INTERRUPTED",start,null,60_000,"previous-boot",null,2,true)
        r.dao.putSession(s); r.dao.putInterval(SessionIntervalRow(newId(),s.id,"previous-boot",start,1000,start+60_000,61000,61000,true))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.finishRecoveredSession(s.id,1) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.finishRecoveredSession(s.id,2,start-1) } }
        assertEquals(s,r.dao.currentSession()); assertTrue(r.dao.sessionReviewList().isEmpty())
        r.finishRecoveredSession(s.id,2,start+30_000)
        assertNull(r.dao.currentSession()); assertEquals("ENDED",r.dao.session(s.id)!!.state)
        assertEquals(30_000L,data(r).workTimeTotals(localDate(start),today()).timerMs)
        assertEquals(60_000L,r.dao.session(s.id)!!.knownActiveMs)
    } }
    @Test fun correctedMidnightSessionSplitsAtDateBoundariesAndRejectsInvalidBackupReviews() = runBlocking<Unit> { fixture { r ->
        val start = dayBounds(shiftDate(today(),-1)).first-600_000
        val s = SessionRow(newId(),null,"ENDED",start,start+1_200_000,1_200_000,"old",null,2,false)
        r.dao.putSession(s);r.dao.putInterval(SessionIntervalRow(newId(),s.id,"old",start,1000,start+1_200_000,1_201_000,1_201_000,false))
        val review = r.reviewSession(s.id,0,"",start+900_000,false)!!
        assertEquals(600_000L,data(r).workTimeTotals(localDate(start),localDate(start)).timerMs)
        assertEquals(300_000L,data(r).workTimeTotals(shiftDate(localDate(start),1),shiftDate(localDate(start),1)).timerMs)
        val snap = snapshotDatabase(r.db)
        assertThrows(IllegalArgumentException::class.java) { validateSnapshot(snap.copy(sessionReviews = listOf(review.copy(cutoffAt = s.endedAt!!+1)))) }
        assertThrows(IllegalArgumentException::class.java) { validateSnapshot(snap.copy(sessionReviews = listOf(review,review.copy(id=newId())))) }
    } }
    @Test fun localEndTimeRejectsDstGapsAndAmbiguityInsteadOfChoosingAnOffset() {
        val old = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            assertNull(localTimestamp("2026-03-08","02:30:00")); assertNull(localTimestamp("2026-11-01","01:30:00"))
            assertNotNull(localTimestamp("2026-03-08","03:30:00")); assertNull(localTimestamp("2026-11-26","25:00")); assertNull(localTimestamp("2026-02-30","10:00"))
            assertEquals(23*3_600_000L,dayBounds("2026-03-08").let { it.second-it.first })
            val start = localTimestamp("2026-03-08", "01:30:00")!!; val end = localTimestamp("2026-03-08", "03:30:00")!!
            val s = SessionRow("dst", null, "ENDED", start, end, end-start, "test", null, 2, false)
            val interval = SessionIntervalRow("span", s.id, "test", start, 1000, end, 1000+end-start, 1000+end-start, false)
            val review = SessionReviewRow("r", s.id, 1, "", localTimestamp("2026-03-08","03:00:00"), false, "END_CORRECTION", end)
            assertEquals(30*60_000L,sessionTimeInRange(reviewedIntervals(s,listOf(interval),review),"2026-03-08","2026-03-08"))
        } finally { TimeZone.setDefault(old) }
    }
    @Test fun localBackupArchiveRetainsReviewHistoryAndRestoresEffectiveTime() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("worklog-reviewed-backup").toFile(); val path = File(dir,"journal.db")
        val db = openDatabase(path.path)
        try {
            val r = Repository(db,platform()); r.initialize(); val s = measured(r)
            r.reviewSession(s.id,0,"Reviewed timer",s.startedAt+5*60_000,false)
            val files = JournalFileStore(dir,::openDatabase); val archive = files.createBackup(path)
            val snapshot = files.prepareRestore(archive.inputStream())
            assertEquals(1,snapshot.sessionReviews.size)
            r.reviewSession(s.id,1,"Excluded afterwards",null,true)
            r.restoreBackup(snapshot)
            assertEquals("Reviewed timer",r.dao.sessionReviewList().single().summary)
            assertEquals(5*60_000L,data(r).workTimeTotals(localDate(s.startedAt),localDate(s.endedAt!!)).timerMs)
            assertEquals(s,r.dao.session(s.id))
        } finally { db.close(); dir.deleteRecursively() }
    }
}
