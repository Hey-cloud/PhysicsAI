package org.physicsai.core

import kotlin.math.*

/** Only derived findings and typed numbers leave the adapter. Free text, timestamps and pixels stay out. */
fun Record.researchBrief(): ResearchBrief {
    shot?.takeIf { it.model == Launch.MODEL }?.let {
        val p = Launch(it.speed,it.degrees,it.height,it.gravity)
        return ResearchBrief("Projectile simulation · ${it.model}",OfflineResearch.describe(p),
            "No air drag, spin or wind. A real landing can differ if the launch direction or release height is uncertain.",
            "Horizontal speed is v cos θ. Height at time t is h + v sin θ × t − g t² / 2. The positive landing time gives the horizontal range.",
            "Change only the launch angle. Compare range and peak height at the same starting speed and height.",
            "Measure release height above the landing plane. Measure the launch angle from horizontal and use speed in m/s.",
            "Try a second simulation by entering angle 45 degrees. Then ask for a comparison.",p)
    }
    study?.let {
        val eval = Evaluation(it)
        fun score(type: Predictor) = eval.models.getValue(type)
        val fit = score(Predictor.FIT)
        val base = score(Predictor.LOCK)
        val source = (if (importedStudy) "Imported · unverified · " else "")+
            (if(it.synthetic) "Synthetic example" else "User-reported trials")
        return ResearchBrief("$source · ${it.versionId}",
            "${it.trainEnd} training cases and ${it.test.size} held-out rows. The fitted model led correctly on ${fit.topOne.hits} of ${fit.topOne.total} unique leads. ${eval.outside} rows fell outside the training range.",
            "Small samples, repeated setups and selective labels can distort scores. This retrospective comparison cannot establish a future advantage.",
            "Brier loss sums six squared differences between the probabilities and the observed face indicator. Log loss is minus the natural log of the probability given to the observed face. Lower is better for each.",
            "Fix the model before collecting new trials. Include every outcome, log exclusions and compare both versions on exactly the same cases.",
            "Use the reliability chart to compare average leading probabilities with observed hits. Check the number of cases per bin.",
            "Held-out Brier loss · fitted ${fit.brier.show(4)}, original ${base.brier.show(4)}, frequency ${score(Predictor.HISTORY).brier.show(4)}, uniform ${score(Predictor.UNIFORM).brier.show(4)}. Log loss · fitted ${fit.logLoss.show(4)}, original ${base.logLoss.show(4)}. Smaller losses mean less error on these rows.")
    }
    dice?.let {
        val f = it.forecast
        val status = when {
            f.withheld -> "The simulation withheld its forecast because too few trajectories settled."
            f.leader==null -> "The highest shares are tied."
            else -> "Face ${f.leader} has the largest simulated share. That is not a verified result."
        }
        val outcome = it.result?.let { face -> "User-entered face $face." } ?: "No outcome has been entered."
        return ResearchBrief((if(it.measured) "Recorded cup" else "Practice")+" · ${f.config.model}",
            "${f.resolved} of ${f.config.count} trajectories settled. $status $outcome",
            "Contact, starting orientation and unobserved tilt can change the face. The simulation cannot see inside the cup.",
            "Each simulated trajectory gives a settled face or stays unresolved. The app adds half a count to each face and divides by settled count plus three.",
            "Keep the same die and container. Change only the motion duration, lock each result before reveal and record every outcome.",
            "Measure the inside width, check the initial faces and keep both marks in view. Calibrate in the motion plane.",
            it.score?.let { score -> "One trial has Brier loss ${score.brier.show(4)}. Equal face probabilities give ${(5.0/6).show(4)}. One trial cannot establish performance." })
    }
    track?.let {
        val measurement = Measurement.interval(it,0,it.samples.lastIndex)
        val scale = it.calibration
        val analysis = HorizonStudy.compare(it)
        val comparison = if (analysis.matched == 0) "No windows with matching observations at all three delays."
            else "Retrospective mean error in px for motion / holding still on ${analysis.matched} common windows. "+
                analysis.results.joinToString(". ") { row -> "${row.milliseconds} ms · ${row.maePx.show()} / ${row.stationaryPx.show()}" }
        val position = measurement?.let { m -> "Sampled path ${m.path.show()} ${m.units} in ${m.seconds.show()} s." }
            ?: "No reliable full interval."
        val forecast = it.forecast?.let { f -> "Steady-motion forecast horizon ${f.horizonS.show()} s. Fit residual ${f.rmsPx.show()} px." }
            ?: "No saved forecast."
        return ResearchBrief("Tracked positions · ${it.model}","${it.samples.size} observations. $position $forecast",
            (if (scale==null) "No distance scale. Only pixel measurements are available. " else "Scale assumes a plane parallel to the screen. ")+
                "A small fit residual cannot guarantee correct identity or future direction.",
            "Path length sums distances between successive positions. The short forecast fits a line to recent positions against time.",
            "Move a high-contrast mark at steady speed past a known endpoint. Compare the forecast with a later sample and repeat after changing speed.",
            "Secure the phone. Place a known length beside the target in the same plane. Set the scale again after moving the camera.",comparison)
    }
    ruler?.let {
        val bounds = it.bounds?.let { r -> "Entered bounds give ${r.start.show(4)} to ${r.endInclusive.show(4)} m." }
            ?: "No tap or reference error bounds were entered."
        return ResearchBrief("Planar measurement · ${it.model}","${it.pixels.show(1)} preview pixels give an estimated ${it.length.show(4)} m.",
            "$bounds Perspective and lens distortion can add systematic error.",
            "Length equals pixel separation times reference metres divided by reference pixels.",
            "Measure a second object of known length near the center and near the edge. Compare the discrepancies.",
            "Use a long reference in the same plane. Repeat endpoint taps to estimate placement variation.")
    }
    scene?.let {
        val count = it.bodies.count { b -> b.grams != null }
        return ResearchBrief("Digital twin · ${it.model}",
            "Object count · ${it.bodies.size}. Manual mass entries · $count. Total modeled mass ${it.totalKg.show(5)} kg. Mass center height ${it.center.z.show(1)} mm.",
            "Uniform material and assumed densities can shift the center estimate. Intersections are counted twice. This cannot establish stability.",
            "Mass equals volume times density unless entered manually. The combined center is the mass-weighted mean of all object centers.",
            "Duplicate a body, translate the copy and compare the new mass center. Keep the masses fixed.",
            "Check dimensions in mm. Weigh each body and compare with its estimated mass. Align the reference with the scene X axis.")
    }
    mechanics?.let {
        val data = it.simulate()
        val readings = data.readings.take(3).joinToString(". ") { r -> "${r.name} ${r.value.show(4)} ${r.unit}" }
        val first = it.kind.dials.first()
        return ResearchBrief("${it.kind.label} simulation · ${it.model}","${data.finding} $readings",
            it.kind.scope,methodFor(it.kind),
            "Repeat the simulation with only ${first.label.lowercase()} changed from ${it[first.id].show()} ${first.unit}. Compare the same output each time.",
            "Check the input units. Compare a prediction against an independent measurement before tuning any parameters.",
            mechanics=it)
    }
    collision?.let {
        return ResearchBrief("Disk simulation · ${it.config.model}",
            "${it.config.disks.size} disks, ${it.impacts} counted impacts. Energy changed from ${it.initialEnergyJ.show()} J to ${it.endEnergyJ.show()} J.",
            "Dense contacts, impact ordering and finite time steps can change this result.",
            "Contact impulses change momentum. Restitution scales normal rebound speed. Friction couples sliding to spin.",
            "Repeat the same initial state with a finer integration step. Compare impact times and energy.",
            "Check radii, masses and starting separation. Set gravity and friction to zero for an isolated elastic comparison.")
    }
    gap?.let {
        return ResearchBrief("Hidden-motion model · ${it.input.model}",
            "Gap ${it.input.seconds.show()} s. Simulated 90% radius ${it.summary.radius90.show(1)} px. "+
                if (it.returned==null) "No return included." else "A return sample was included.",
            "This spread describes simulated possibilities. It cannot verify the hidden path or identity.",
            "A particle is a possible future state. Each moves according to a motion assumption. A compatible return can change the relative weights.",
            "Withhold a later observation and compare it against the original estimate before revealing it.",
            "Use a continuous visible prefix and evaluate several noise settings and seeds.")
    }
    return ResearchBrief("No supported numerical record","There is no supported numerical result here.",
        "I do not infer measurements from notes.","Choose a saved simulation or observation.",
        "Open Lab and save a simulation, then ask about its results.","Check that the entry includes a structured measurement.")
}

private fun methodFor(kind: Mechanism) = when (kind) {
    Mechanism.PENDULUM -> "Gravity supplies restoring torque proportional to the sine of the angle. The solver counts crossings to estimate the period."
    Mechanism.SPRING -> "Restoring force is minus stiffness times displacement. Linear damping opposes velocity."
    Mechanism.BOUNCE -> "With equal gravity and no drag, restitution is the square root of rebound height divided by drop height."
    Mechanism.RAMP -> "Static friction has to supply the torque for rolling. If it falls short the contact slides."
    Mechanism.SLIDE -> "On a level surface the friction estimate is initial speed squared divided by twice gravity times stopping distance."
    Mechanism.ROTOR -> "Angular deceleration is braking torque divided by moment of inertia. A solid disk has inertia equal to half its mass times radius squared."
    Mechanism.STACK -> "Compare the projected mass center with the base edge and the required friction with the available friction."
    Mechanism.TOP -> "Gravity changes angular momentum. Steady precession assumes fixed lean and a fixed pivot."
    Mechanism.TANK -> "Ideal outlet speed is the square root of twice gravity times liquid head. The level drops as liquid leaves."
}
