package org.physicsai.lab.device

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import org.opencv.core.Mat
import org.opencv.objdetect.Objdetect
import org.physicsai.core.Checker
import java.io.OutputStream

/** A4 vector artwork. Sizes in millimetres. No raster scaling or camera images. */
internal object CalibrationKit {
    private const val UNIT=72f/25.4f

    private class Sheet(val canvas: Canvas) {
        private val black=Paint().apply { color=Color.BLACK }
        fun rect(x: Float,y: Float,w: Float,h: Float) = canvas.drawRect(x,y,x+w,y+h,black)
        fun line(text: String,x: Float,y: Float,size: Float=4f,bold: Boolean=false) {
            black.isFakeBoldText=bold
            black.textSize=size
            black.isAntiAlias=true
            canvas.drawText(text,x,y,black)
            black.isAntiAlias=false
        }
        fun ruler() {
            rect(55f,254.8f,100f,.4f)
            for (i in 0..10) rect(54.85f+i*10,252f,.3f,6f)
            line("100 mm between outer tick centres. Check with a real ruler.",48f,265f,4f,true)
            line("Print A4 at 100% / Actual size. Turn off Fit, Shrink and borderless expansion.",20f,276f)
        }
        fun marker(id: Int,x: Float,y: Float,side: Float) {
            val bits=Mat()
            try {
                Objdetect.generateImageMarker(dictionary,id,6,bits,1)
                for (row in 0..5) for (col in 0..5) if (bits.get(row,col)[0]<128)
                    rect(x+side*col/6,y+side*row/6,side/6,side/6)
            } finally { bits.release() }
        }
    }
    private val dictionary by lazy { Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50) }

    fun write(output: OutputStream) {
        check(Vision.available)
        val pdf=PdfDocument()
        try {
            fun page(n: Int, draw: Sheet.()->Unit) {
                val page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,n).create())
                try {
                    page.canvas.scale(UNIT,UNIT)
                    Sheet(page.canvas).apply { draw(); ruler() }
                } finally { pdf.finishPage(page) }
            }
            page(1) {
                line("PHYSICSAI    /    01      CAMERA CALIBRATION",15f,22f,6f,true)
                line("9 x 7 squares   /   20 mm each   /   180 x 140 mm overall   /   8 x 6 inside corners",15f,34f)
                for (r in 0..Checker.ROWS) for (c in 0..Checker.COLS) if ((r+c)%2==0)
                    rect(15f+20*c,55f+20*r,20f,20f)
                line("Keep this sheet flat. Do not cut into the white margin.",15f,214f,4.6f,true)
                line("Fix the phone. Move this board across the image and tilt it in both directions.",15f,225f)
                line("Hold it still and show all four outer edges for every capture.",15f,233f)
            }
            page(2) {
                line("PHYSICSAI    /    02      CUP TARGETS",15f,22f,6f,true)
                line("Use one lid target. Leave at least 5 mm of white border on all sides.",15f,33f)
                marker(0,32f,63f,40f)
                marker(1,116f,53f,60f)
                line("LID    ID 0    /    40 mm",30f,125f,4f,true)
                line("TABLE    ID 1    /    60 mm",116f,125f,4f,true)
                line("Optional wider lid. Cut out both codes as a single rigid strip.",15f,149f,4.6f,true)
                marker(2,69f,164f,30f)
                marker(3,111f,164f,30f)
                line("ID 2 + ID 3    /    30 mm sides    /    42 mm between centres",47f,207f)
                line("Centre the single code or the middle of the strip on a flat lid. Do not bend it.",15f,225f)
                line("For table coordinates, secure ID 1 on the table and keep it visible.",15f,234f)
            }
            pdf.writeTo(output)
        } finally { pdf.close() }
    }
}
