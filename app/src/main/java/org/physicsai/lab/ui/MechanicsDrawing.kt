package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import kotlin.math.*

@Composable
internal fun MechanicsDiagram(run: MechanicsResult,f: MechanicsFrame) {
    val s = run.setup
    Canvas(Modifier.fillMaxWidth().height(155.dp).semantics {
        contentDescription = "${s.kind.label} diagram. ${s.kind.trace} ${f.position.f(3)} ${s.kind.unit}."
    }) {
        val w = size.width
        val h = size.height
        val line = 2.dp.toPx()
        val pale = Mint.copy(.38f)
        val ball = min(12.dp.toPx(),size.minDimension*.075f)
        fun rail(a: Offset,b: Offset) = drawLine(pale,a,b,line,StrokeCap.Round)
        when (s.kind) {
            Mechanism.TANK -> {
                val start = s["head"]
                val level = f.position
                val drop = s["drop"]
                val ground = h*.94f
                val bottom = ground - (h*.81*drop/(drop+start)).toFloat()
                val surface = bottom - (h*.81*level/(drop+start)).toFloat()
                val left = w*.05f
                val hole = w*.38f
                rail(Offset(0f,ground),Offset(w,ground))
                drawRect(Mint.copy(.36f),Offset(left,surface),Size(hole-left,bottom-surface))
                drawLine(Mint,Offset(left,surface),Offset(hole,surface),line)
                drawLine(Color.White,Offset(left,h*.06f),Offset(left,bottom),line)
                drawLine(Color.White,Offset(left,bottom),Offset(hole,bottom),line)
                drawLine(Color.White,Offset(hole,h*.06f),Offset(hole,bottom-line),line)
                if (level > 0) {
                    val range = (w*.56*sqrt(level/start)).toFloat()
                    val jet = Path().apply {
                        moveTo(hole,bottom)
                        for (i in 1..48) {
                            val u = i/48f
                            lineTo(hole+range*u,bottom+(ground-bottom)*u*u)
                        }
                    }
                    drawPath(jet,Mint,style = Stroke(line))
                    drawCircle(Apricot,ball*.35f,Offset(hole+range,ground))
                }
            }
            Mechanism.TOP -> {
                val lean = Math.toRadians(s["tilt"])
                val length = size.minDimension*.44f/(s["stem"]+s["radius"]).toFloat()
                val sweep = (s["stem"]*sin(lean)*length).toFloat()
                val r = s["radius"].toFloat()*length
                val axis = center + Offset(cos(f.position).toFloat(),-sin(f.position).toFloat())*sweep
                drawCircle(pale,sweep,style = Stroke(line))
                rotate(-Math.toDegrees(f.position).toFloat(),axis) {
                    val half = r*cos(lean).toFloat()
                    val corner = axis-Offset(half,r)
                    val disk = Size(2*half,2*r)
                    drawOval(Mint.copy(.55f),corner,disk)
                    drawOval(Mint,corner,disk,style = Stroke(line))
                }
                drawLine(Apricot,center,axis,line)
                drawCircle(Color.White,ball*.35f)
                drawCircle(Apricot,ball*.3f,axis)
            }
            Mechanism.PENDULUM -> {
                val angle = Math.toRadians(s["angle"])
                val rise = max(0.0,-cos(angle))
                val length = min((w/2-ball*1.25), (h-2.5*ball)/(1+rise)).toFloat()
                val origin = Offset(center.x,ball+(rise*length).toFloat())
                val tip = origin+Offset(sin(f.position).toFloat(),cos(f.position).toFloat())*length
                rail(origin,origin+Offset(0f,length))
                rail(origin-Offset(ball*2,0f),origin+Offset(ball*2,0f))
                val diameter = Size(length*2,length*2)
                drawArc(pale,90f-Math.toDegrees(angle).toFloat(),s["angle"].toFloat()*2,
                    false,origin-Offset(length,length),diameter,style = Stroke(line*.7f))
                drawLine(Mint,origin,tip,line)
                drawCircle(Color.White,ball*.38f,origin)
                drawCircle(Apricot,ball,tip)
            }
            Mechanism.SPRING -> {
                val end = center.x+(w*.29*f.position/s["extension"]).toFloat()
                rail(Offset(line,center.y-3*ball),Offset(line,center.y+3*ball))
                rail(Offset(center.x,ball),Offset(center.x,h-ball))
                rail(Offset(0f,center.y+ball),Offset(w,center.y+ball))
                val path = Path().apply {
                    moveTo(line,center.y)
                    for (i in 1..23) lineTo((end-ball)*i/24,center.y+(if (i%2 == 0) -ball else ball)*.7f)
                    lineTo(end-ball,center.y)
                }
                drawPath(path,Mint,style = Stroke(line*.8f))
                drawRect(Apricot,Offset(end-ball,center.y-ball),Size(ball*2,ball*2))
            }
            Mechanism.BOUNCE -> {
                val y = h-ball*1.5f-(f.position/s["drop"]*(h-3*ball)).toFloat()
                val x = ball+((w-2*ball)*f.at/run.frames.last().at).toFloat()
                rail(Offset(0f,h-ball*.5f),Offset(w,h-ball*.5f))
                // Abscissa is time in this height plot, never horizontal translation.
                drawCircle(Apricot,ball,Offset(center.x,y))
                rail(Offset(0f,ball*1.5f),Offset(w,ball*1.5f))
                drawCircle(Mint,line,Offset(x,h-ball*.5f))
            }
            Mechanism.ROTOR -> {
                val radius = size.minDimension*.42f
                drawCircle(pale,radius)
                drawCircle(Mint,radius,style = Stroke(line))
                for (i in 0..11) {
                    val a = PI*i/6
                    val d = Offset(cos(a).toFloat(),sin(a).toFloat())
                    rail(center+d*radius*.86f,center+d*radius)
                }
                val pointer = center+Offset(cos(f.position).toFloat(),-sin(f.position).toFloat())*radius*.82f
                drawLine(Apricot,center,pointer,line*2,StrokeCap.Round)
                drawCircle(Color.White,ball*.46f)
            }
            Mechanism.RAMP,Mechanism.SLIDE -> {
                val ramp = s.kind == Mechanism.RAMP
                val a = if (ramp) Math.toRadians(s["slope"]) else 0.0
                val d = Offset(cos(a).toFloat(),sin(a).toFloat())
                val length = min((w-ball*4)/d.x,(h-ball*4)/max(.01f,d.y))
                val start = center-d*(length/2)+Offset(0f,ball)
                rail(start,start+d*length)
                val p = start+d*(length*f.position/run.frames.last().position).toFloat()
                if (ramp) {
                    val middle = p+Offset(d.y,-d.x)*ball
                    val theta = requireNotNull(f.rotation)
                    drawCircle(Apricot,ball,middle)
                    if (s["shape"] == 2.0) drawCircle(Ink,.72f*ball,middle)
                    drawLine(Ink,middle,middle+Offset(sin(theta).toFloat(),-cos(theta).toFloat())*ball,line)
                    drawCircle(Color.White,ball*.2f,middle+Offset(sin(theta).toFloat(),-cos(theta).toFloat())*ball)
                } else drawRect(Apricot,p-Offset(ball,2*ball),Size(2*ball,2*ball))
            }
            Mechanism.STACK -> {
                val b = s.geometry()
                val scale = (size.minDimension*.41/hypot(b.width*.95,b.height)).toFloat()
                val bw = b.width.toFloat()*scale
                val bh = b.height.toFloat()*scale
                val shift = b.offset.toFloat()*scale
                val base = center+Offset(0f,bh)
                val dot = base+Offset(b.centerX.toFloat(),-b.centerY.toFloat())*scale
                rotate(Math.toDegrees(f.at).toFloat(),center) {
                    rail(base-Offset(w*.44f,0f),base+Offset(w*.44f,0f))
                    drawRect(Mint,base-Offset(bw/2,bh),Size(bw,bh))
                    drawRect(Apricot,base-Offset(bw/2-shift,2*bh),Size(bw,bh))
                    val reach = (b.centerY*scale/cos(f.at)).toFloat()
                    val ground = dot+Offset(sin(f.at).toFloat(),cos(f.at).toFloat())*reach
                    drawLine(Ink,dot,ground,line*2)
                    drawLine(Color.White,dot,ground,line)
                    drawCircle(Ink,ball*.6f,dot)
                    drawCircle(Color.White,ball*.3f,dot)
                    drawCircle(Color.White,ball*.28f,ground)
                }
            }
        }
    }
}

@Composable
internal fun MechanicsPlot(run: MechanicsResult,index: Int) {
    val series = run.frames
    val lo = remember(run) { min(0.0,series.minOf { it.position }) }
    val hi = remember(run) { max(0.0,series.maxOf { it.position }) }
    val axis = if (run.setup.kind == Mechanism.STACK) "tilt" else "time"
    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics {
        contentDescription = "${run.setup.kind.trace} versus $axis, range ${lo.f(3)} to ${hi.f(3)} ${run.setup.kind.unit}."
    }) {
        val margin = 5.dp.toPx()
        fun y(n: Double) = margin+((hi-n)/max(1e-12,hi-lo)*(size.height-margin*2)).toFloat()
        fun pt(i: Int) = Offset(margin+(size.width-2*margin)*i/max(1,series.lastIndex),y(series[i].position))
        drawLine(Color.White.copy(.3f),Offset(0f,y(0.0)),Offset(size.width,y(0.0)),1.dp.toPx())
        for (i in 0..4) {
            val x = margin+(size.width-margin*2)*i/4
            drawLine(Color.White.copy(.1f),Offset(x,0f),Offset(x,size.height))
        }
        val line = Path()
        line.moveTo(pt(0).x,pt(0).y)
        for (i in 1..series.lastIndex) {
            val p = pt(i)
            line.lineTo(p.x,p.y)
        }
        drawPath(line,Mint,style = Stroke(1.6.dp.toPx()))
        val cursor = pt(index)
        drawLine(Apricot,Offset(cursor.x,0f),Offset(cursor.x,size.height),1.dp.toPx())
        drawCircle(Apricot,4.dp.toPx(),cursor)
    }
}
