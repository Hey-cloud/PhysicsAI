package org.physicsai.core

import kotlinx.serialization.Serializable

/** Each registered experiment owns a set of bounded inputs and a versioned solver. */
data class Dial(
    val id: String, val label: String, val unit: String,
    val min: Double, val max: Double, val initial: Double, val precision: Int = 100
)

enum class Mechanism(
    val label: String, val trace: String, val unit: String, val speedUnit: String,
    val scope: String, val dials: List<Dial>
) {
    PENDULUM("Pendulum", "Deflection", "rad", "rad/s",
        "Rigid massless rod and point bob. Released from rest. Drag opposes angular speed. The period comes from simulated crossings.",
        listOf(Dial("length","Rod length","m",.2,3.0,1.0),
            Dial("angle","Release angle","°",2.0,150.0,50.0,1), massDial(), dragDial(), gravityDial())),
    SPRING("Spring", "Displacement", "m", "m/s",
        "Horizontal ideal spring. Displacement is measured from equilibrium. Linear damping removes energy.",
        listOf(Dial("stiffness","Stiffness","N/m",2.0,80.0,18.0,10),
            Dial("extension","Release distance","m",.05,1.0,.45),massDial(),
            Dial("damping","Damping coefficient","N·s/m",0.0,10.0,.4))),
    BOUNCE("Bounce", "Height", "m", "m/s",
        "Estimate restitution from two heights measured from the same contact level. Predict later bounces with that constant ratio. No air resistance or spin.",
        listOf(Dial("drop","Drop height","m",.1,5.0,2.0),
            Dial("rebound","First rebound height","m",0.0,5.0,1.28),massDial(),gravityDial())),
    RAMP("Ramp", "Downhill travel", "m", "m/s",
        "Released from rest on a straight incline. Static friction tests whether rolling is possible. With slip, kinetic friction is 80% of the static value. No rolling resistance.",
        listOf(Dial("shape","Rolling body","",0.0,2.0,0.0,1),
            Dial("slope","Incline","°",1.0,60.0,25.0,1),Dial("length","Ramp length","m",1.0,10.0,4.0,10),
            Dial("radius","Radius","m",.03,.3,.1),frictionDial(),massDial(),gravityDial())),
    SLIDE("Slide", "Travel", "m", "m/s",
        "Use the starting speed and stopping distance of a straight test slide to estimate kinetic friction. Try a new speed on the same level surface. No rolling or other resistance.",
        listOf(Dial("reference","Test speed","m/s",.2,10.0,3.0,10),
            Dial("distance","Test stop distance","m",.1,12.0,2.0,10),
            Dial("speed","New speed","m/s",.1,12.0,4.0,10),massDial(),gravityDial())),
    ROTOR("Rotor", "Rotation", "rad", "rad/s",
        "Uniform solid disk spinning about a fixed center. Constant opposing torque acts until it stops. The angle is cumulative.",
        listOf(Dial("radius","Disk radius","m",.05,.6,.25),massDial(),
            Dial("spin","Initial spin","rad/s",1.0,30.0,12.0,10),
            Dial("torque","Braking torque","N·m",0.0,2.0,.05))),
    STACK("Stack", "Base margin", "m", "",
        "Two equal-size rigid blocks on a slowly tilted surface. The top offset is positive downhill. The sweep ends at the first static limit or the selected tilt. No fall is simulated.",
        listOf(Dial("width","Block width","m",.2,2.0,.8),
            Dial("height","Block height","m",.1,2.0,.6),
            Dial("offset","Upper offset","% of width",-45.0,45.0,15.0,1),
            Dial("ratio","Upper / lower mass","",.1,5.0,1.0,10),
            frictionDial(),Dial("tilt","Target tilt","°",0.0,70.0,45.0,1))),
    TANK("Tank","Level above outlet","m","m/s",
        "Open tank with constant cross section. A small side hole produces a horizontal jet. The coefficient scales flow, not jet speed. Range assumes the current level stays fixed during flight.",
        listOf(Dial("head","Starting level","m",.05,2.0,.8),
            Dial("area","Tank cross section","cm²",100.0,2000.0,400.0,1),
            Dial("hole","Outlet diameter","mm",2.0,14.0,10.0,10),
            Dial("coefficient","Discharge coefficient","",.4,1.0,.62),
            Dial("drop","Outlet above ground","m",.05,2.0,.6),gravityDial())),
    TOP("Top","Precession angle","rad","rad/s",
        "A thin disk on a massless stem with a fixed pivot. Spin is a multiple of the minimum for steady precession. The top view follows the axis, with no wobble or drag.",
        listOf(Dial("radius","Disk radius","cm",1.0,6.0,4.0,10),
            Dial("stem","Pivot to disk center","cm",7.0,20.0,10.0,10),
            Dial("tilt","Lean from vertical","°",5.0,45.0,25.0,1),
            Dial("multiple","Spin over minimum","×",1.0,5.0,2.0,10),massDial(),gravityDial()));

    fun defaults() = dials.associate { it.id to it.initial }
}

private fun massDial() = Dial("mass","Mass","kg",.2,5.0,1.0,10)
private fun gravityDial() = Dial("gravity","Gravity","m/s²",1.0,25.0,9.81)
private fun dragDial() = Dial("drag","Angular damping rate","1/s",.0,2.0,.05)
private fun frictionDial() = Dial("friction","Static friction","",.0,1.5,.4)

@Serializable
data class MechanicsSetup(
    val kind: Mechanism, val parameters: Map<String,Double> = kind.defaults(),
    val model: String = "mechanics/1"
) {
    operator fun get(key: String) = parameters.getValue(key)
    init {
        require(model == "mechanics/1" && parameters.size == kind.dials.size)
        for (dial in kind.dials) require(requireNotNull(parameters[dial.id]) in dial.min..dial.max)
        if (kind == Mechanism.RAMP) require(get("shape") % 1.0 == 0.0)
        if (kind == Mechanism.BOUNCE) require(get("rebound") <= get("drop")) {
            "Use a rebound height no greater than the release height."
        }
    }

    fun simulate(): MechanicsResult = when (kind) {
        Mechanism.PENDULUM, Mechanism.SPRING -> oscillate()
        Mechanism.BOUNCE -> bounce()
        Mechanism.RAMP -> roll()
        Mechanism.SLIDE -> slide()
        Mechanism.ROTOR -> spinDown()
        Mechanism.STACK -> tilt()
        Mechanism.TOP -> precess()
        Mechanism.TANK -> drain()
    }
}

/** The independent coordinate is elapsed seconds, except for the static sweep in radians. */
data class MechanicsFrame(val at: Double, val position: Double, val speed: Double? = null,
    val energy: Double? = null, val rotation: Double? = null, val spin: Double? = null)

data class Reading(val name: String, val value: Double, val unit: String)
data class MechanicsResult(val setup: MechanicsSetup, val finding: String, val readings: List<Reading>,
                           val frames: List<MechanicsFrame>) {
    fun writeCsv(out: Appendable) {
        if (setup.kind == Mechanism.TANK) {
            out.append("time_s,head_m,level_velocity_m_s,volume_l,discharge_l_s,jet_m_s,range_m\r\n")
            for (f in frames) {
                val q = setup.flow(f.position)
                out.append("${f.at},${f.position},${f.speed},${q.litres},${q.outflow},${q.jet},${q.range}\r\n")
            }
            return
        }
        if (setup.kind == Mechanism.TOP) {
            out.append("time_s,precession_rad,precession_rad_s,mechanical_energy_j,axial_spin_rad_s\r\n")
            for (f in frames) out.append("${f.at},${f.position},${f.speed},${f.energy},${f.spin}\r\n")
            return
        }
        if (setup.kind == Mechanism.STACK) {
            out.append("tilt_rad,base_margin_m\r\n")
            frames.forEach { out.append("${it.at},${it.position}\r\n") }
            return
        }
        val variable = when (setup.kind) {
            Mechanism.PENDULUM, Mechanism.ROTOR -> "angle_rad,omega_rad_s"
            else -> "position_m,velocity_m_s"
        }
        out.append("time_s,$variable,mechanical_energy_j,body_rotation_rad,body_spin_rad_s\r\n")
        for (f in frames) {
            out.append(listOf(f.at,f.position,f.speed,f.energy,f.rotation,f.spin)
                .joinToString(",") { it?.toString().orEmpty() }).append("\r\n")
        }
    }
}

internal inline fun timeSeries(duration: Double, frame: (Double) -> MechanicsFrame) =
    List(601) { frame(duration*(it/600.0)) }
