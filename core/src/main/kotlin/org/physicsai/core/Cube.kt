package org.physicsai.core

import kotlin.math.*

/** Uniform cube, SI units. World Z is up. Body +Z, -Y, +X are top, front and right.
 * A prescribed square or cylindrical cover translates over a fixed floor. Contacts use impulses per kg.
 * I = m * edge² / 6, so mass cancels from motion and scales energy. */
internal class Cube(private val c: DiceConfig, var x: Double, var y: Double, yaw: Double) {
    private val h = c.edgeMm * .0005
    private val half = c.widthMm * .0005
    private val lid = c.heightMm * .001
    private val inertia = 4*h*h/6
    var z = h
    var vx = 0.0
    var vy = 0.0
    var vz = 0.0
    var wx = 0.0
    var wy = 0.0
    var wz = 0.0
    private var a = cos(yaw / 2)
    private var b = 0.0
    private var d = 0.0
    private var e = sin(yaw / 2)
    private val rx = DoubleArray(8)
    private val ry = DoubleArray(8)
    private val rz = DoubleArray(8)
    private var upX = 0.0
    private var upY = 0.0
    private var upZ = 1.0
    private var hold = 0.0
    var impacts = 0
        private set
    val speed get() = sqrt(vx*vx + vy*vy + vz*vz)
    val spin get() = sqrt(wx*wx + wy*wy + wz*wz)
    val energy get() = c.massG * .001 * (9.81 * z + (speed*speed + inertia * spin*spin)/2)
    val alignment get() = maxOf(abs(upX), abs(upY), abs(upZ))
    val upperFace: Int get() {
        val axis = when (alignment) {
            abs(upX) -> if (upX > 0) 1 else -1
            abs(upY) -> if (upY > 0) 2 else -2
            else -> if (upZ > 0) 3 else -3
        }
        return c.pose.face(axis)
    }
    val settled get() = hold >= .12

    private fun rotate(dt: Double) {
        // q' = (0, omega_world) q / 2. Project back onto the unit sphere.
        val s = dt * .5
        val na = a - s * (wx*b + wy*d + wz*e)
        val nb = b + s * (wx*a + wy*e - wz*d)
        val nd = d + s * (wy*a + wz*b - wx*e)
        val ne = e + s * (wz*a + wx*d - wy*b)
        val norm = sqrt(na*na + nb*nb + nd*nd + ne*ne)
        a = na/norm; b = nb/norm; d = nd/norm; e = ne/norm
        val xx = 1-2*(d*d+e*e)
        val xy = 2*(b*d-a*e)
        val xz = 2*(b*e+a*d)
        val yx = 2*(b*d+a*e)
        val yy = 1-2*(b*b+e*e)
        val yz = 2*(d*e-a*b)
        upX = 2*(b*e-a*d)
        upY = 2*(d*e+a*b)
        upZ = 1-2*(b*b+d*d)
        for (i in 0..7) {
            val u = if (i and 1 == 0) -h else h
            val v = if (i and 2 == 0) -h else h
            val w = if (i and 4 == 0) -h else h
            rx[i] = xx*u + xy*v + xz*w
            ry[i] = yx*u + yy*v + yz*w
            rz[i] = upX*u + upY*v + upZ*w
        }
    }

    private fun apply(x: Double, y: Double, z: Double, jx: Double, jy: Double, jz: Double) {
        vx += jx; vy += jy; vz += jz
        wx += (y*jz - z*jy)/inertia
        wy += (z*jx - x*jz)/inertia
        wz += (x*jy - y*jx)/inertia
    }

    private fun hit(i: Int, nx: Double, ny: Double, nz: Double, wallX: Double, wallY: Double, first: Boolean) {
        val u = rx[i]; val v = ry[i]; val w = rz[i]
        var dx = vx + wy*w - wz*v - wallX
        var dy = vy + wz*u - wx*w - wallY
        var dz = vz + wx*v - wy*u
        val approach = -(dx*nx + dy*ny + dz*nz)
        if (approach <= 1e-9) return
        val hard = first && approach > .15
        if (hard) impacts++
        val rn = u*nx + v*ny + w*nz
        val normal = approach * (1 + if (hard) c.restitution else 0.0) / (1 + (3*h*h-rn*rn)/inertia)
        apply(u,v,w,normal*nx,normal*ny,normal*nz)
        if (c.friction == 0.0) return
        dx = vx + wy*w - wz*v - wallX
        dy = vy + wz*u - wx*w - wallY
        dz = vz + wx*v - wy*u
        val vn = dx*nx + dy*ny + dz*nz
        dx -= vn*nx; dy -= vn*ny; dz -= vn*nz
        val slip = sqrt(dx*dx + dy*dy + dz*dz)
        if (slip <= 1e-9) return
        val rt = (u*dx + v*dy + w*dz)/slip
        val friction = min(c.friction * normal, slip / (1 + (3*h*h-rt*rt)/inertia))
        val factor = -friction/slip
        apply(u,v,w,factor*dx,factor*dy,factor*dz)
    }

    // The admissible center is the intersection of eight disks, one per projected corner.
    // Translation is corrected separately from the wall impulse. Never silently accept
    // a failed projection as a valid trajectory.
    private fun fitCylinder(cx: Double, cy: Double): Boolean {
        for (pass in 0..11) {
            var outside = false
            for (k in 0..7) {
                val i = if (pass % 2 == 0) k else 7-k
                val u = x + rx[i] - cx
                val v = y + ry[i] - cy
                val dist2 = u*u + v*v
                if (dist2 <= half*half + 1e-12) continue
                outside = true
                val fraction = 1 - half/sqrt(dist2)
                x -= u*fraction
                y -= v*fraction
            }
            if (!outside) return true
        }
        return false
    }

    internal fun maxRadialExtent(cx: Double, cy: Double) =
        (0..7).maxOf { hypot(x + rx[it] - cx, y + ry[it] - cy) }

    /** False means the bounded numerical model cannot support this path. */
    fun advance(dt: Double, cx: Double, cy: Double, wallX: Double, wallY: Double): Boolean {
        x += vx * dt
        y += vy * dt
        z += (vz - .5 * 9.81 * dt) * dt
        vz -= 9.81 * dt
        rotate(dt)
        var ex = 0.0; var ey = 0.0; var ez = 0.0
        for (i in 0..7) {
            ex = max(ex, abs(rx[i])); ey = max(ey, abs(ry[i])); ez = max(ez, abs(rz[i]))
        }
        val left = cx-half; val right = cx+half
        val near = cy-half; val far = cy+half
        val tol = .000035
        val dx = abs(x-cx) + ex
        val dy = abs(y-cy) + ey
        val inside2 = (half-tol)*(half-tol)
        val wall = if (c.round) dx*dx + dy*dy >= inside2 else dx >= half-tol || dy >= half-tol
        if (wall && c.round) {
            if (!fitCylinder(cx,cy)) return false
        } else if (wall) {
            x = x.coerceIn(left+ex,right-ex)
            y = y.coerceIn(near+ey,far-ey)
        }
        z = z.coerceIn(ez,lid-ez)
        if (z <= ez+tol || z >= lid-ez-tol || wall) {
            for (pass in 0..3) for (j in 0..7) {
                val i = if (pass % 2 == 0) j else 7-j
                val first = pass == 0
                if (z+rz[i] <= tol) hit(i,0.0,0.0,1.0,0.0,0.0,first)
                if (z+rz[i] >= lid-tol) hit(i,0.0,0.0,-1.0,wallX,wallY,first)
                if (!wall) continue
                if (c.round) {
                    val u = x + rx[i] - cx
                    val v = y + ry[i] - cy
                    val dist2 = u*u + v*v
                    if (dist2 >= inside2) {
                        val distance = sqrt(dist2)
                        hit(i,-u/distance,-v/distance,0.0,wallX,wallY,first)
                    }
                    continue
                }
                if (x+rx[i] <= left+tol) hit(i,1.0,0.0,0.0,wallX,wallY,first)
                if (x+rx[i] >= right-tol) hit(i,-1.0,0.0,0.0,wallX,wallY,first)
                if (y+ry[i] <= near+tol) hit(i,0.0,1.0,0.0,wallX,wallY,first)
                if (y+ry[i] >= far-tol) hit(i,0.0,-1.0,0.0,wallX,wallY,first)
            }
        }
        val v = speed
        val omega = spin
        hold = if (z <= h + .0005 && alignment >= .998 && v < .012 && omega < 1.0) hold + dt else 0.0
        return v.isFinite() && omega.isFinite() && v*dt < h && omega*dt < .5
    }
}
