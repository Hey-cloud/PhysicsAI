package org.physicsai.lab

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.physicsai.core.*
import org.physicsai.lab.data.Entry
import org.physicsai.lab.data.Draft
import org.physicsai.lab.data.LabDatabase

/** Use only synthetic data in a fresh file. Execute the actual archived Room DDL. */
class MigrationTest {
    private val env = InstrumentationRegistry.getInstrumentation()
    private val context = env.targetContext
    private val name = "synthetic-upgrade-${System.nanoTime()}.db"

    private suspend fun withDatabase(block: suspend (LabDatabase)->Unit) {
        val db = LabDatabase.open(context,name)
        try { block(db) } finally { db.close() }
    }

    private fun legacy(rows: List<Record>,version: Int=1) {
        val path = "org.physicsai.lab.data.LabDatabase/$version.json"
        val doc = env.context.assets.open(path).bufferedReader().use { JSONObject(it.readText()) }
            .getJSONObject("database")
        val create = doc.getJSONArray("entities").getJSONObject(0).getString("createSql")
        context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
            db.execSQL(create.replace("\${TABLE_NAME}","experiments"))
            val indices = doc.getJSONArray("entities").getJSONObject(0).optJSONArray("indices") ?: org.json.JSONArray()
            repeat(indices.length()) {
                db.execSQL(indices.getJSONObject(it).getString("createSql").replace("\${TABLE_NAME}","experiments"))
            }
            val queries = doc.getJSONArray("setupQueries")
            repeat(queries.length()) { db.execSQL(queries.getString(it)) }
            db.beginTransaction()
            try {
                rows.forEach { row ->
                    db.execSQL("INSERT INTO experiments(title,category,createdMs,payload) VALUES(?,?,?,?)",
                        arrayOf<Any>(row.title,row.category,row.createdMs,row.encodeForStorage()))
                }
                db.version=version
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }

    @Test fun upgradePreservesPayloadOrderAndPersistsFavorites() = runBlocking<Unit> {
        val old = Record("Synthetic legacy","Test note",1L,schema=1)
        val scene = Record("Synthetic box","",1L,schema=7,scene=TwinScene(listOf(TwinBody())))
        val study = Record("Synthetic study","",2L,schema=7,
            study=LearningStudy.fit(TrainingPool.example(),Cohort.ALL))
        val rows = listOf(old,scene,study)
        try {
            legacy(rows)
            withDatabase { db ->
                val dao = db.experiments()
                val history = dao.history().first()
                assertEquals(listOf(3L,2L,1L),history.map { it.id })
                assertTrue(history.none { it.favorite })
                assertEquals(1,dao.favorite(2,true))
                assertEquals(0,dao.favorite(99,true))
                assertEquals(4L,dao.save(Entry.from(Record("Next","",3))))
            }
            withDatabase { db ->
                val dao = db.experiments()
                val history = dao.history().first()
                assertEquals(listOf(4L,3L,2L,1L),history.map { it.id })
                assertEquals(2L,history.single { it.favorite }.id)
                for ((i,r) in rows.withIndex()) {
                    val json = requireNotNull(dao.payload(i+1L))
                    assertEquals(r.encodeForStorage(),json)
                    assertEquals(r,Record.read(json))
                }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun v2UpgradeRecoveryAndAtomicSave() = runBlocking<Unit> {
        val note=Record("Synthetic old","",1,schema=8)
        val sample=PhoneSample(10L,1f,2f,3f,3)
        val track=Track(listOf(Observation(10,Point(20.0,25.0),.99,sample,sample)),
            80,80,"Synthetic",null,"Stopped by user",null,phoneSync=true,gyroSync=true,
            frames=listOf(GrayFrame.from(0,2,1,byteArrayOf(1,3))))
        try {
            legacy(listOf(note),2)
            withDatabase { db ->
                val dao=db.experiments()
                assertEquals(note.encodeForStorage(),dao.payload(1))
                assertNull(dao.draft())
                dao.checkpoint(Draft.from(track))
            }
            withDatabase { db ->
                val dao=db.experiments()
                val recovered=requireNotNull(dao.draft()).track()
                assertTrue(recovered.frames.isEmpty())
                assertEquals(track.samples.map { it.copy(phone=null,gyro=null) },recovered.samples)
                assertEquals(Draft.LABEL,recovered.termination)
                assertTrue(runCatching { CupPath.measured(recovered) }.isFailure)
                assertEquals(1,dao.history().first().size)
                val row=Entry.from(Record("Recovered","",3,recovered))
                assertTrue(runCatching { dao.saveAndClear(row.copy(id=1)) }.isFailure)
                assertEquals(recovered,dao.draft()?.track())
                assertEquals(2L,dao.saveAndClear(row))
            }
            withDatabase { db ->
                val dao=db.experiments()
                assertNull(dao.draft())
                assertEquals(Draft.LABEL,Record.read(requireNotNull(dao.payload(2))).track!!.termination)
                assertEquals(note.encodeForStorage(),dao.payload(1))
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun indexedHistoryOnLargeSyntheticJournal() = runBlocking<Unit> {
        try {
            legacy(List(1500) { Record("Synthetic note $it","",it.toLong(),schema=1) })
            withDatabase { db ->
                val dao = db.experiments()
                val before = System.nanoTime()
                assertEquals(1500,dao.history().first().size)
                val opened = System.nanoTime()
                val runs = List(9) {
                    val start = System.nanoTime()
                    assertEquals(1500L,dao.history().first().first().id)
                    System.nanoTime()-start
                }.sorted()
                android.util.Log.i("PhysicsAIBench","Synthetic 1500 rows. Upgrade and first list ${(opened-before)/1000000.0} ms, median of nine warm lists ${runs[4]/1000000.0} ms")
                val sql = db.openHelper.readableDatabase
                val plan = sql.query("EXPLAIN QUERY PLAN SELECT id,title,category,createdMs,favorite FROM experiments ORDER BY createdMs DESC,id DESC")
                plan.use {
                    assertTrue(it.moveToFirst())
                    assertTrue(it.getString(3).contains("index_experiments_createdMs_id"))
                }
            }
        } finally { context.deleteDatabase(name) }
    }
}
