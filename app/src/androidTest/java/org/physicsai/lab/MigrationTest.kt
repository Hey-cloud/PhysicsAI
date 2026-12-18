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

    private fun legacy(rows: List<Record>) {
        val path = "org.physicsai.lab.data.LabDatabase/1.json"
        val doc = env.context.assets.open(path).bufferedReader().use { JSONObject(it.readText()) }
            .getJSONObject("database")
        val create = doc.getJSONArray("entities").getJSONObject(0).getString("createSql")
        context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
            db.execSQL(create.replace("\${TABLE_NAME}","experiments"))
            val queries = doc.getJSONArray("setupQueries")
            repeat(queries.length()) { db.execSQL(queries.getString(it)) }
            db.beginTransaction()
            try {
                rows.forEach { row ->
                    db.execSQL("INSERT INTO experiments(title,category,createdMs,payload) VALUES(?,?,?,?)",
                        arrayOf<Any>(row.title,row.category,row.createdMs,row.encodeForStorage()))
                }
                db.version=1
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
