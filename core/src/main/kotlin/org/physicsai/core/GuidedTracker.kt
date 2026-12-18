package org.physicsai.core

import java.nio.ByteBuffer
import kotlin.math.*

/** A prediction only chooses where to search. Each returned point requires image evidence. */
interface PointTracker {
    val id: String
    fun start(f: Luma,x: Int,y: Int,ns: Long): Match?
    fun follow(f: Luma,ns: Long): Match?
    fun candidate(f: Luma,centers: List<Point>): Match?
    fun clear() {}
}

/** Single-target, short-baseline check. No references to a borrowed camera buffer survive. */
class GuidedTracker : PointTracker {
    override val id = ID
    private val anchor = Tracker()
    private val reverse = Tracker()
    private var last: Match? = null
    private var previous: Match? = null
    private var lastNs = 0L
    private var interval = 0L
    private var width = 0
    private var height = 0
    private val bytes = ByteArray(49*49)
    private var crop: Luma? = null
    private var center = Match(0,0,1.0)

    override fun clear() {
        anchor.clear()
        dropHistory()
    }

    private fun dropHistory() {
        last=null
        previous=null
        crop=null
        reverse.clear()
        bytes.fill(0)
    }

    private fun accept(f: Luma,m: Match,ns: Long): Match {
        val x0=max(0,m.x-24)
        val y0=max(0,m.y-24)
        val w=min(f.width,m.x+25)-x0
        val h=min(f.height,m.y+25)-y0
        for (j in 0 until h) for (i in 0 until w) bytes[j*49+i]=f[x0+i,y0+j].toByte()
        center=Match(m.x-x0,m.y-y0,1.0)
        crop=Luma(w,h,49,ByteBuffer.wrap(bytes))
        previous=last
        interval=ns-lastNs
        lastNs=ns
        last=m
        return m
    }

    override fun start(f: Luma,x: Int,y: Int,ns: Long): Match? {
        clear()
        if (ns<0) return null
        width=f.width
        height=f.height
        return accept(f,anchor.select(f,x,y) ?: return null,ns)
    }

    override fun follow(f: Luma,ns: Long): Match? {
        val old=last ?: return null
        // Preserve only the anchor for an explicitly requested, unverified return search.
        fun reject(): Match? { dropHistory(); return null }
        if (f.width!=width || f.height!=height || ns<=lastNs || ns-lastNs>Motion.GAP_NS) return reject()
        val before=previous
        val ratio=if (before==null) .0 else min(2.0,(ns-lastNs).toDouble()/interval)
        fun lead(d: Int) = (d*ratio).roundToInt().coerceIn(-32,32)
        val forward=anchor.search(f,old,lead(old.x-(before?.x ?: old.x)),
            lead(old.y-(before?.y ?: old.y))) ?: return reject()
        reverse.select(f,forward.x,forward.y) ?: return reject()
        val back=reverse.search(requireNotNull(crop),center,0,0) ?: return reject()
        if (hypot((back.x-center.x).toDouble(),(back.y-center.y).toDouble())>1.5) return reject()
        return accept(f,forward.copy(score=min(forward.score,back.score)),ns)
    }

    override fun candidate(f: Luma,centers: List<Point>) = anchor.candidate(f,centers)

    companion object { const val ID = "zncc17-guided/1" }
}
