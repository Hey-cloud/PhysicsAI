package org.physicsai.core

import kotlin.math.*

/** Uniform cube, SI units. World Z is up. Body +Z, -Y, +X are top, front and right.
 * Level square or cylindrical enclosure with a fixed table or attached bottom. Contacts use impulses per kg.
 * I = m * edge² / 6, so mass cancels from motion and scales energy. */
internal class Cube(private val c: DiceConfig, var x: Double, var y: Double, yaw: Double) {
    private val h = c.edgeMm * .0005
    private val half = c.widthMm * .0005
    private val lid = c.heightMm * .001
    private val inertia = 4*h*h/6
    var z = h
    var containmentFailed = false
        private set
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

    private fun hit(i: Int, nx: Double, ny: Double, nz: Double, wallX: Double, wallY: Double,
                    first: Boolean, wallZ: Double = 0.0) {
        val u = rx[i]; val v = ry[i]; val w = rz[i]
        var dx = vx + wy*w - wz*v - wallX
        var dy = vy + wz*u - wx*w - wallY
        var dz = vz + wx*v - wy*u - wallZ
        val approach = -(dx*nx + dy*ny + dz*nz)
        if (approach <= 1e-9) return
        val hard = first && approach > .15
        if (hard) impacts++
        val rn = u*nx + v*ny + w*nz
        val rebound = if (nz > 0) c.baseRebound ?: c.restitution else c.restitution
        val mu = if (nz > 0) c.baseFriction ?: c.friction else c.friction
        val normal = approach * (1 + if (hard) rebound else 0.0) / (1 + (3*h*h-rn*rn)/inertia)
        apply(u,v,w,normal*nx,normal*ny,normal*nz)
        if (mu == 0.0) return
        dx = vx + wy*w - wz*v - wallX
        dy = vy + wz*u - wx*w - wallY
        dz = vz + wx*v - wy*u - wallZ
        val vn = dx*nx + dy*ny + dz*nz
        dx -= vn*nx; dy -= vn*ny; dz -= vn*nz
        val slip = sqrt(dx*dx + dy*dy + dz*dz)
        if (slip <= 1e-9) return
        val rt = (u*dx + v*dy + w*dz)/slip
        val friction = min(mu * normal, slip / (1 + (3*h*h-rt*rt)/inertia))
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
    fun advance(dt: Double, cx: Double, cy: Double, wallX: Double, wallY: Double,
                co: Double = 1.0, si: Double = 0.0, rate: Double = 0.0,
                floor: Double = 0.0, wallZ: Double = 0.0): Boolean {
        x += vx * dt
        y += vy * dt
        z += (vz - .5 * 9.81 * dt) * dt
        vz -= 9.81 * dt
        rotate(dt)
        // Only the containment test uses local axes. Integrate in the inertial frame.
        val turn = !c.round && (co != 1.0 || si != 0.0)
        var ex = 0.0; var ey = 0.0; var ez = 0.0
        for (i in 0..7) {
            ex = max(ex, abs(if (turn) co*rx[i]+si*ry[i] else rx[i]))
            ey = max(ey, abs(if (turn) co*ry[i]-si*rx[i] else ry[i]))
            ez = max(ez, abs(rz[i]))
        }
        val localX = if (turn) co*(x-cx)+si*(y-cy) else x-cx
        val localY = if (turn) co*(y-cy)-si*(x-cx) else y-cy
        val left = cx-half; val right = cx+half
        val near = cy-half; val far = cy+half
        val tol = .000035
        val dx = abs(localX) + ex
        val dy = abs(localY) + ey
        val inside2 = (half-tol)*(half-tol)
        val wall = if (c.round) dx*dx + dy*dy >= inside2 else dx >= half-tol || dy >= half-tol
        if (wall && c.round) {
            if (!fitCylinder(cx,cy)) {
                containmentFailed = true
                return false
            }
        } else if (wall && turn) {
            val u = localX.coerceIn(ex-half,half-ex)
            val v = localY.coerceIn(ey-half,half-ey)
            x = cx + co*u - si*v
            y = cy + si*u + co*v
        } else if (wall) {
            x = x.coerceIn(left+ex,right-ex)
            y = y.coerceIn(near+ey,far-ey)
        }
        val roof = floor + lid
        z = z.coerceIn(floor+ez,roof-ez)
        if (z <= floor+ez+tol || z >= roof-ez-tol || wall) {
            for (pass in 0..3) for (j in 0..7) {
                val i = if (pass % 2 == 0) j else 7-j
                val first = pass == 0
                val u = x + rx[i] - cx
                val v = y + ry[i] - cy
                // Velocity of this contact point on the prescribed rigid enclosure.
                val sx = wallX - rate*v
                val sy = wallY + rate*u
                if (z+rz[i] <= floor+tol) {
                    if (c.closed) hit(i,0.0,0.0,1.0,sx,sy,first,wallZ)
                    else hit(i,0.0,0.0,1.0,0.0,0.0,first)
                }
                if (z+rz[i] >= roof-tol) hit(i,0.0,0.0,-1.0,sx,sy,first,wallZ)
                if (!wall) continue
                if (c.round) {
                    val dist2 = u*u + v*v
                    if (dist2 >= inside2) {
                        val distance = sqrt(dist2)
                        hit(i,-u/distance,-v/distance,0.0,sx,sy,first,wallZ)
                    }
                    continue
                }
                val lx = co*u+si*v
                val ly = co*v-si*u
                if (lx <= -half+tol) hit(i,co,si,0.0,sx,sy,first,wallZ)
                if (lx >= half-tol) hit(i,-co,-si,0.0,sx,sy,first,wallZ)
                if (ly <= -half+tol) hit(i,-si,co,0.0,sx,sy,first,wallZ)
                if (ly >= half-tol) hit(i,si,-co,0.0,sx,sy,first,wallZ)
            }
        }
        val v = speed
        val omega = spin
        hold = if (z <= floor + h + .0005 && alignment >= .998 && v < .012 && omega < 1.0) hold + dt else 0.0
        return v.isFinite() && omega.isFinite() && v*dt < h && omega*dt < .5
    }
}
