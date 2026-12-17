package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class MechanicsTest {
    private fun solve(kind: Mechanism, vararg options: Pair<String,Double>) =
        MechanicsSetup(kind,kind.defaults()+options).simulate()
    private fun MechanicsResult.read(name: String) = readings.single { it.name == name }.value
    private fun constantEnergy(r: MechanicsResult) {
        val e = r.frames.first().energy!!
        assertTrue(r.frames.all { abs(it.energy!! - e) < 1e-6*e })
    }

    @Test fun linearSpringMatchesAnalyticAndDoesNotLoseEnergy() {
        val r = solve(Mechanism.SPRING, "mass" to 2.0, "stiffness" to 32.0, "damping" to .0)
        assertEquals(PI/2,r.read("First full cycle"),1e-7)
        for (f in r.frames) assertEquals(.45*cos(4*f.at),f.position,1e-7)
        constantEnergy(r)
    }

    @Test fun rodPeriodLengthensAtLargeAngles() {
        val small = solve(Mechanism.PENDULUM,"angle" to 2.0,"drag" to .0)
        val large = solve(Mechanism.PENDULUM,"angle" to 120.0,"drag" to .0)
        constantEnergy(large)
        val linear = 2*PI/sqrt(9.81)
        assertEquals(linear,small.read("First full cycle"),.0002)
        assertTrue(large.read("First full cycle") > 1.3*linear)
    }

    @Test fun dampedAndOverdampedCases() {
        for (kind in listOf(Mechanism.PENDULUM,Mechanism.SPRING)) {
            val r = solve(kind)
            assertTrue(r.frames.zipWithNext().all { (a,b) -> a.energy!! + 1e-9 >= b.energy!! })
        }
        val slow = solve(Mechanism.SPRING,"mass" to .2,"stiffness" to 2.0,"damping" to 10.0)
        assertTrue(slow.frames.all { it.position > 0 })
        assertTrue(slow.readings.none { it.name == "Cycle frequency" })
    }

    @Test fun bounceImpulseAndExtremeLimits() {
        val b = solve(Mechanism.BOUNCE,"gravity" to 4.0,"drop" to 2.0,"rebound" to .5)
        assertEquals(.5,b.read("Restitution"))
        assertEquals(1.0,b.read("First impact"))
        assertEquals(6.0,b.read("First normal impulse"))
        assertEquals(.125,b.read("Second rebound"))
        assertTrue(b.frames.all { it.position >= 0 })
        assertEquals(.0,solve(Mechanism.BOUNCE,"rebound" to .0).frames.last().position)
        constantEnergy(solve(Mechanism.BOUNCE,"rebound" to 2.0))
        assertFails { solve(Mechanism.BOUNCE,"rebound" to 3.0) }
    }

    @Test fun sphereCylinderAndHoopOnAnIncline() {
        for ((i,k) in listOf(.4,.5,1.0).withIndex()) {
            val r = solve(Mechanism.RAMP,"shape" to i.toDouble(),"friction" to 1.0,"slope" to 30.0)
            assertEquals(9.81*.5/(1+k),r.read("Acceleration"),1e-10)
            assertEquals(4.0,r.frames.last().position,1e-10)
            assertEquals(.0,r.read("Final slip speed"),1e-10)
            constantEnergy(r)
        }
        val slip = solve(Mechanism.RAMP,"friction" to .0)
        assertEquals(.0,slip.frames.last().spin)
        assertTrue(slip.read("Final slip speed") > 0)
        val rough = solve(Mechanism.RAMP,"friction" to .05)
        assertTrue(rough.frames.last().energy!! < rough.frames.first().energy!!)
    }

    @Test fun slidingDistanceScalesWithSquareOfSpeed() {
        val r = solve(Mechanism.SLIDE,"speed" to 6.0)
        assertEquals(8.0,r.read("Stopping distance"))
        assertEquals(2.25/9.81,r.read("Kinetic friction"),1e-9)
        assertEquals(.0,r.frames.last().speed)
    }

    @Test fun rotorBrakesWithoutReversal() {
        val r = solve(Mechanism.ROTOR)
        assertEquals(7.5,r.read("Time to stop"),1e-10)
        assertEquals(45.0,r.frames.last().position,1e-9)
        assertTrue(r.frames.all { it.speed!! >= 0 })
        constantEnergy(solve(Mechanism.ROTOR,"torque" to 0.0))
    }

    @Test fun stabilityStopsAtFirstContactLimit() {
        val stack = solve(Mechanism.STACK,"width" to .6,"height" to .6,"offset" to 0.0,
            "friction" to 1.0,"tilt" to 60.0)
        assertEquals(atan(.5),stack.frames.last().at,1e-10)
        assertEquals(0.0,stack.frames.last().position,1e-10)
        val overhang = solve(Mechanism.STACK,"offset" to 45.0,"friction" to 1.5)
        assertTrue(overhang.finding.contains("upper tipping"))
        assertTrue(overhang.frames.last().position > 0)
        val slip = solve(Mechanism.STACK,"friction" to .0)
        assertEquals(0.0,slip.frames.single().at)
    }

    @Test fun modulesSerializeAndExportFiniteRowsAtExtremeSettings() {
        for (kind in Mechanism.entries) {
            for (high in listOf(true,false)) {
                val params = kind.dials.associate { it.id to if (high) it.max else it.min }
                val setup = MechanicsSetup(kind,params)
                val r = setup.simulate()
                val record = Record("Synthetic","",1,mechanics = setup)
                assertEquals(r,Record.read(record.encode()).mechanics!!.simulate())
                assertFails { record.copy(schema = 4) }
                assertFails { setup.copy(model = "unknown") }
                val csv = buildString { r.writeCsv(this) }.trimEnd().lines()
                assertEquals(1+r.frames.size,csv.size)
                assertTrue(csv.all { it.split(',').size == csv.first().split(',').size })
                assertTrue(csv.drop(1).flatMap { it.split(',') }.all { it.isEmpty() || it.toDouble().isFinite() })
            }
            assertFails { MechanicsSetup(kind,emptyMap()) }
            assertFails { MechanicsSetup(kind,kind.defaults() + (kind.dials.first().id to Double.NaN)) }
        }
        assertFails { solve(Mechanism.RAMP,"shape" to .5) }
    }
}
