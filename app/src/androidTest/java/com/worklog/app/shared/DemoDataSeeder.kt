package com.worklog.app.shared

import android.content.Context
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import java.io.ByteArrayInputStream
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.DayOfWeek
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Explicit user-requested demo only. Refuses to overwrite any existing journal. */
class DemoDataSeeder {
    @Test fun seedThreeMonthsIntoAnEmptyJournalOnly() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val mode = args.getString("demoSeed")
        assumeTrue("Opt-in demo seeding", mode in listOf("REPLACE_WITH_DEMO", "VALIDATE_DEMO"))
        val isolated = mode == "VALIDATE_DEMO"
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val filesRoot = if (isolated) File(app.cacheDir, "demo-validation-" + newId()).apply { mkdirs() } else app.filesDir
        val r = if (!isolated) app.sharedRepository else Repository(openDatabase(app, File(filesRoot, "fixture.db").path), object : PlatformServices {
            override val platformName = "isolated-demo-validation"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("No inference during demo generation")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        })
        r.initialize(); val d = r.dao
        check(d.noteList().isEmpty() && d.projectList().isEmpty() && d.sessionList().isEmpty() && d.manualTimeList().isEmpty()) { "Reset explicitly first; never merge demo data into a real journal." }
        val today = LocalDate.now(); val first = today.minusMonths(3); val zone = ZoneId.systemDefault()
        fun stamp(day: LocalDate, hour: Int, minute: Int = 0) = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        val names = listOf("Data Platform", "Job Prep", "Research Lab", "Worklog Product", "Team Operations", "Portfolio Refresh")
        val tasks = listOf(
            listOf("Build ingestion pipeline", "Validate monthly records", "Document deployment"),
            listOf("Practise SQL joins", "Explore Pandas notebooks", "Prepare mock interviews"),
            listOf("Compare energy datasets", "Review forecasting papers", "Write experiment notes"),
            listOf("Refine capture workflow", "Test journal filters", "Polish accessible layouts"),
            listOf("Plan weekly priorities", "Review support issues", "Document team decisions"),
            listOf("Write portfolio case study", "Refresh landing page", "Archive old showcase"))
        val kinds = listOf("Develop", "Debug", "Research", "Learn", "Testing", "Documentation", "Analysis", "Meeting / Discussion")
        val typeMap = d.workTypeList().associateBy { it.name }
        val tags = d.tags().toMutableList()
        val previousDemoNames = mapOf("demo-sql" to "sql", "demo-backend" to "python", "demo-reading" to "research", "demo-design" to "dashboard", "demo-review" to "testing")
        previousDemoNames.forEach { (oldName, newName) ->
            val old = tags.firstOrNull { it.name.equals(oldName, ignoreCase = true) } ?: return@forEach
            if (tags.any { it.name.equals(newName, ignoreCase = true) }) {
                d.deleteTag(old.id); tags.remove(old)
            } else {
                val renamed = old.copy(name = newName); d.putTag(renamed); tags[tags.indexOf(old)] = renamed
            }
        }
        val demoTags = listOf("sql", "python", "data-quality", "dashboard", "etl", "visualization", "research", "meeting", "bug")
        demoTags.filterNot { name -> tags.any { it.name.equals(name, ignoreCase = true) } }.forEach { tags += TagRow(newId(), it) }
        val projects = names.mapIndexed { i, name -> ProjectRow(newId(), "Demo · " + name, "Fictional demonstration workstream. All records and time are artificial.", "ACTIVE", stamp(first, 8) + i, stamp(first, 8) + i) }
        val items = projects.mapIndexed { i, p -> tasks[i].mapIndexed { j, title -> WorkItemRow(newId(), p.id, title,
            "DEMO: fictional task history for exploring Worklog.", listOf("IN_PROGRESS", "DONE", "BLOCKED", "NOT_STARTED")[(i + j) % 4],
            if (j == 2) today.plusDays(7).toString() else null, "Review the next fictional example.", j == 0 && i < 3, false, stamp(first, 8), stamp(today.minusDays((i + j).toLong()), 16)) } }
        val evidence = mutableListOf<Pair<String, String?>>()
        var noteCount = 0; var sessions = 0; var structured = 0; var manual = 0
        r.db.useWriterConnection { connection -> connection.immediateTransaction {
            projects.forEach { d.putProject(it) }; items.flatten().forEach { d.putWorkItem(it) }; tags.forEach { d.putTag(it) }
            val icons = listOf("Database", "Book", "Science", "Code", "Coffee", "Globe")
            val colors = listOf("477BE4", "C38321", "9C75D8", "159A86", "D27184", "5E9BAF")
            projects.forEachIndexed { i, p ->
                d.putPreference(PreferenceRow("projectIcon:" + p.id, icons[i])); d.putPreference(PreferenceRow("projectColor:" + p.id, colors[i]))
                if (i < 2) d.putPreference(PreferenceRow("pinProject:" + p.id, "true"))
            }
            var day = first; var index = 0
            while (!day.isAfter(today)) {
                val weekend = day.dayOfWeek in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                val slots = if (!weekend) if (index % 4 == 0) 2 else 1 else 0
                repeat(slots) { slot ->
                    val pi = (index / 3 + slot) % projects.size; val p = projects[pi]; val eligible = items[pi].filter { it.status != "NOT_STARTED" }; val task = eligible[(index + slot) % eligible.size]
                    val type = typeMap.getValue(kinds[(index + slot * 3) % kinds.size])
                    val minutes = 35 + (index * 11 + slot * 17) % 86
                    val pauseMinutes = if (index % 3 == 0) 5 + index % 11 else 0
                    val night = index % 29 == 0 && day.isBefore(today)
                    val start = stamp(day, if (night) 23 else if (slot == 0) 9 else 14, if (night) 20 else 10 + index % 20)
                    val active = minutes * 60_000L; val pause = pauseMinutes * 60_000L; val end = start + active + pause
                    if (end > wallTime()) return@repeat
                    val sid = newId(); d.putSession(SessionRow(sid, p.id, "ENDED", start, end, active, "demo-historical", null, 1, false, task.id, type.id)); sessions++
                    val split = if (pause > 0) active / 2 else active
                    d.putInterval(SessionIntervalRow(newId(), sid, "demo-historical", start, 0, start + split, split, split, false))
                    if (pause > 0) d.putInterval(SessionIntervalRow(newId(), sid, "demo-historical", start + split + pause, split + pause, end, active + pause, active + pause, false))
                    repeat(2) { part ->
                        val nid = newId(); val rid = newId(); val at = if (part == 0) start + 10 * 60_000 else end - 2 * 60_000
                        val title = if (part == 0) task.title else listOf("Checked sample results", "Recorded a design decision", "Documented follow-up work", "Reviewed an edge case")[index % 4]
                        val blocker = if ((index + part) % 11 == 0) "DEMO: Waiting for a sample specification before continuing." else ""
                        val raw = "DEMO — fictional work record.\n" + title + " for " + names[pi] + ". " +
                            listOf("Validated a small fixture and wrote down the expected behaviour.", "Compared two approaches and recorded why the simpler option fits.", "Reviewed documentation and added an example for later reference.", "Investigated an edge case and listed checks for the next session.")[(index + part) % 4] + if (blocker.isNotBlank()) "\n" + blocker else ""
                        d.insertNote(RawNoteRow(nid, rid, at, at)); d.insertRevision(RevisionRow(rid, nid, 1, raw, sha256(raw), at))
                        d.putContext(NoteContextRow(nid, p.id, type.id, task.id, sid)); d.putNoteTag(NoteTagRow(nid, tags[(index + part) % tags.size].id)); noteCount++
                        if ((index + part) % 4 != 0) {
                            val aid = newId(); val details = ActivityData(title = "[Demo] " + title, category = type.name, workPerformed = raw,
                                outputs = if (index % 3 == 0) "DEMO: A sample checklist and a short technical note." else "",
                                outcome = if (index % 4 == 0) "DEMO: The sample fixture passed its documented checks." else "",
                                decisions = if (index % 5 == 0) "DEMO: Keep the simpler implementation and revisit after testing." else "",
                                blockers = blocker, nextSteps = if (part == 0) "DEMO: Continue with the next example and record the result." else "",
                                evidence = if (index % 17 == 0) "https://example.invalid/demo/evidence/" + index else "", tags = listOf(tags[(index + part) % tags.size].name), dateBasis = "USER_CONFIRMED")
                            d.putActivity(ActivityRow(aid, rid, null, p.id, localDate(at), worklogJson.encodeToString(details), null, null, false, at, at))
                            d.putMeta(ActivityMetaRow(aid, type.id, pinned = index % 19 == 0, blockerResolved = blocker.isNotBlank() && index % 2 == 0, nextResolved = index % 3 == 0))
                            d.putActivityTag(ActivityTagRow(aid, tags[(index + part) % tags.size].id)); structured++
                        }
                        if (evidence.size < 4 && index % 23 == 0 && part == 0) evidence += nid to p.id
                    }
                }
                if (index % 5 == 0 && stamp(day, 18) < wallTime()) {
                    val pi = index % projects.size; val p = projects[pi]; val eligible = items[pi].filter { it.status != "NOT_STARTED" }; val task = eligible[index % eligible.size]
                    val estimated = index % 3 == 0
                    d.putManualTime(ManualTimeRow(newId(), p.id, task.id, typeMap.getValue(if (estimated) "Research" else "Learn").id,
                        day.toString(), (20L + index % 8 * 5) * 60, if (estimated) "USER_ESTIMATE" else "MANUAL_EXACT",
                        "DEMO: Separate reading/review period; not part of a timer session.", false, stamp(day, 18), stamp(day, 18))); manual++
                }
                if (day.dayOfWeek == DayOfWeek.FRIDAY) d.putReflection(ReflectionRow(weekStart(day.toString()), "WEEK", "DEMO: Reviewed the week's sample work across projects.", "DEMO: Practised documenting evidence and uncertainty.", if (index % 2 == 0) "DEMO: One sample specification is pending." else "", "DEMO: Continue the current examples next week.", stamp(day, 18)))
                day = day.plusDays(1); index++
            }
            d.putProject(projects.last().copy(status = "ARCHIVED", updatedAt = wallTime()))
            items.last().forEach { d.putWorkItem(it.copy(status = "DONE", archived = true)) }
            d.putView(SavedViewRow(newId(), "Demo · This week", worklogJson.encodeToString(JournalFilter(from = weekStart(today.toString()), to = today.toString()))))
            d.putView(SavedViewRow(newId(), "Demo · Learning", worklogJson.encodeToString(JournalFilter(workType = typeMap.getValue("Learn").id))))
            d.putView(SavedViewRow(newId(), "Demo · Open blockers", worklogJson.encodeToString(JournalFilter(blockers = true))))
            d.putPreference(PreferenceRow("demoData", "three-months-v1")); d.putPreference(PreferenceRow("theme", "Dark")); d.putPreference(PreferenceRow("palette", "Default"))
        } }
        val context: Context = app
        val store = JournalFileStore(filesRoot) { openDatabase(context, it) }
        for ((i, pair) in evidence.withIndex()) {
            val contents = "# Fictional Worklog demonstration evidence\n\nExample " + (i + 1) + ": sample validation checklist.\n- Verify input fields\n- Check duplicate handling\n- Record the result\n\nThis is synthetic demonstration data, not real work.\n"
            val bytes: ByteArray
            val extension: String
            val mime: String
            if (i == 1) {
                val document = android.graphics.pdf.PdfDocument()
                val page = document.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(600, 800, 1).create())
                val paint = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; textSize = 19f }
                listOf("DEMO — fictional validation checklist", "", "1. Check required sample fields", "2. Verify duplicate handling", "3. Record the expected fixture output", "", "All values are artificial demonstration examples.").forEachIndexed { line, text -> page.canvas.drawText(text, 40f, 60f + line * 35f, paint) }
                document.finishPage(page)
                val buffer = java.io.ByteArrayOutputStream(); document.writeTo(buffer); document.close()
                bytes = buffer.toByteArray(); extension = "pdf"; mime = "application/pdf"
            } else if (i >= 2) {
                val image = android.graphics.Bitmap.createBitmap(640, 360, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(image); canvas.drawColor(0xffedf3ef.toInt())
                val paint = android.graphics.Paint().apply { color = 0xff20382d.toInt(); textSize = 25f; isAntiAlias = true }
                canvas.drawText("DEMO — fictional sample results", 28f, 45f, paint)
                paint.color = 0xff477be4.toInt()
                listOf(90, 160, 120, 200, 145).forEachIndexed { bar, height -> canvas.drawRect(45f + bar * 108, 290f - height, 105f + bar * 108, 290f, paint) }
                paint.color = 0xff20382d.toInt(); paint.textSize = 18f
                canvas.drawText("Illustration only. Not actual work or measurements.", 28f, 335f, paint)
                val buffer = java.io.ByteArrayOutputStream(); image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, buffer); image.recycle()
                bytes = buffer.toByteArray(); extension = "png"; mime = "image/png"
            } else { bytes = contents.toByteArray(); extension = "md"; mime = "text/markdown" }
            val file = store.importAttachment(ByteArrayInputStream(bytes), "Demo-evidence-" + (i + 1) + "." + extension, mime, null, pair.second)
            d.putAttachment(file.copy(activityId = null, projectId = null, noteId = pair.first, draftId = null))
        }
        r.ensureDraft()
        r.startSession(projects[0].id, workTypeId = typeMap.getValue("Develop").id, workItemId = items[0][0].id)
        validateSnapshot(snapshotDatabase(r.db))
        assertTrue(noteCount >= 120); assertTrue(sessions >= 60); assertTrue(manual >= 15)
        val summary = "{\"demo\":true,\"from\":\"" + first + "\",\"to\":\"" + today + "\",\"projects\":6,\"workItems\":18,\"notes\":" + noteCount + ",\"activities\":" + structured + ",\"historicalSessions\":" + sessions + ",\"activeSessions\":1,\"manualTimes\":" + manual + ",\"attachments\":" + evidence.size + "}"
        File(filesRoot, "demo-summary.json").writeText(summary)
        println(summary)
        if (isolated) { r.db.close(); filesRoot.deleteRecursively() }
    }
}
