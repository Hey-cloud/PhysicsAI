package org.physicsai.lab.device

import java.io.BufferedWriter
import java.io.File
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import org.physicsai.core.*

/** One opt-in app-private numeric journal. No image or password enters this file. */
internal class CaptureLog(private val file: File) {
    @Serializable private data class Head(val camera: CameraProfile,val target: Fiducial,val table: Boolean,
        val start: Long,val check: Double?,val patch: LidPatch?,val limit: Int)

    private var out: BufferedWriter?=null
    private var count=0
    private var stamp=0L

    @Synchronized fun begin(profile: CameraProfile,target: Fiducial,table: Boolean,time: Long,
                            check: Double?,patch: LidPatch?,limit: Int) {
        close()
        stamp=time
        count=0
        out=file.bufferedWriter()
        val writer=requireNotNull(out)
        writer.appendLine(Json.encodeToString(Head(profile,target,table,time,check,patch,limit)))
        writer.flush()
    }
    @Synchronized fun append(frame: PoseFrame) {
        val writer=out ?: return
        writer.appendLine(Json.encodeToString(frame))
        if (count++%12==0) writer.flush()
    }
    @Synchronized fun close() {
        val writer=out
        out=null
        writer?.close()
    }
    @Synchronized fun clear(start: Long) {
        if (start==stamp && out==null && file.exists()) check(file.delete())
    }
    @Synchronized fun restore(): CameraStudy? {
        if (!file.isFile) return null
        require(file.length()<=24L*1024*1024)
        file.bufferedReader().use { input ->
            val header=Json.decodeFromString<Head>(input.readLine() ?: return null)
            stamp=header.start
            val frames=ArrayList<PoseFrame>()
            while (frames.size<CupCapture.LIMIT) {
                val line=input.readLine() ?: break
                val frame=try { Json.decodeFromString<PoseFrame>(line) } catch (_: IllegalArgumentException) { break }
                if (frames.isNotEmpty() && frame.ns<=frames.last().ns) break
                frames+=frame
            }
            if (frames.isEmpty()) return null
            return CameraStudy(header.camera,CupCapture(header.target,header.table,stamp,frames,
                "Recovered incomplete recording",if (header.patch==null) CupCapture.MODEL else LidPatch.MODEL,
                header.patch,header.limit),header.check)
        }
    }
}
