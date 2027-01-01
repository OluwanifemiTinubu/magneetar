// Monte Carlo harness for the real LocationFilter.kt at repo pin 946b9ace.
// Compiles the production filter source directly (no re-implementation).
// Deterministic RNG so every number in the paper can be reproduced.

import com.magneetar.app.LocationFilter
import java.util.Locale
import java.util.Random
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

const val LAT0 = 7.5
const val LNG0 = 4.5
const val M_PER_DEG_LAT = 111_320.0
val M_PER_DEG_LNG = 111_320.0 * cos(LAT0 * Math.PI / 180.0)

fun toLat(e: Double, n: Double) = LAT0 + n / M_PER_DEG_LAT
fun toLng(e: Double, n: Double) = LNG0 + e / M_PER_DEG_LNG
fun distM(lat: Double, lng: Double, e: Double, n: Double): Double =
    hypot((lat - toLat(e, n)) * M_PER_DEG_LAT, (lng - toLng(e, n)) * M_PER_DEG_LNG)

fun gauss(rng: Random, sigma: Double): Double = rng.nextGaussian() * sigma

fun pct(sorted: DoubleArray, p: Double): Double {
    if (sorted.isEmpty()) return Double.NaN
    val idx = ((sorted.size - 1) * p).toInt()
    return sorted[idx]
}

fun stats(errors: List<Double>): Map<String, Double> {
    val s = errors.toDoubleArray().sortedArray()
    val rmse = sqrt(errors.sumOf { it * it } / errors.size)
    return linkedMapOf(
        "n" to errors.size.toDouble(),
        "rmse_m" to rmse,
        "mean_m" to errors.average(),
        "p50_m" to pct(s, 0.50),
        "p95_m" to pct(s, 0.95),
        "max_m" to s.last(),
    )
}

fun fmt(x: Double) = String.format(Locale.US, "%.3f", x)

fun emit(name: String, m: Map<String, Double>) {
    val body = m.entries.joinToString(", ") { "\"${it.key}\": ${fmt(it.value)}" }
    println("{\"scenario\": \"$name\", $body}")
}

/** Scenario A: straight-line walking at 1.4 m/s, GPS sigma 5 m, 5 % multipath outliers 100-500 m. */
fun scenarioWalk(rng: Random, sigma: Double = 5.0, outlierRate: Double = 0.05, n: Int = 1200) {
    val filter = LocationFilter()
    val v = 1.4 // m/s
    val dt = 3.0 // s
    val rawErr = ArrayList<Double>()
    val filtErr = ArrayList<Double>()
    var rejected = 0
    var outliers = 0
    var outliersAccepted = 0
    var goodRejected = 0
    var movingFixes = 0
    val accuracies = ArrayList<Double>()
    for (i in 0 until n) {
        val t = i * dt
        val te = v * t
        val tn = 0.0
        val isOutlier = rng.nextDouble() < outlierRate && i > 10
        var me = te + gauss(rng, sigma)
        var mn = tn + gauss(rng, sigma)
        var acc = sigma
        if (isOutlier) {
            outliers++
            val ang = rng.nextDouble() * 2 * Math.PI
            val jump = 100.0 + rng.nextDouble() * 400.0
            me += cos(ang) * jump
            mn += kotlin.math.sin(ang) * jump
            acc = 5.0 // lying accuracy (multipath)
        }
        val fix = LocationFilter.Fix(toLat(me, mn), toLng(me, mn), acc.toFloat(), (t * 1000).toLong(), "gps")
        val est = filter.update(fix)!!
        rawErr.add(distM(fix.lat, fix.lng, te, tn))
        filtErr.add(distM(est.lat, est.lng, te, tn))
        accuracies.add(est.accuracyMeters)
        if (est.outlier) {
            rejected++
            if (!isOutlier) goodRejected++
        } else {
            if (isOutlier) outliersAccepted++
            if (i > 10 && est.speedMps > 0.5) movingFixes++
        }
    }
    emit(
        "A_walk_1.4mps_sigma5",
        linkedMapOf<String, Double>()
            .also { m ->
                for ((k, value) in stats(rawErr)) m["raw_$k"] = value
                for ((k, value) in stats(filtErr)) m["filt_$k"] = value
                m["outliers_injected"] = outliers.toDouble()
                m["outliers_accepted"] = outliersAccepted.toDouble()
                m["good_fixes_rejected"] = goodRejected.toDouble()
                m["rejected_total"] = rejected.toDouble()
                m["moving_fixes"] = movingFixes.toDouble()
                m["mean_reported_acc_m"] = accuracies.average()
            }
    )
}

/** Scenario B: parked device, GPS jitter sigma 5 m, 3 s interval, 1 h. */
fun scenarioParked(rng: Random, sigma: Double = 5.0, n: Int = 1200) {
    val filter = LocationFilter()
    val dt = 3.0
    val te = 0.0
    val tn = 0.0
    val rawErr = ArrayList<Double>()
    val filtErr = ArrayList<Double>()
    var stationaryFlags = 0
    val accuracies = ArrayList<Double>()
    // steady-state errors after the first 60 fixes (3 min warm-up)
    val steady = ArrayList<Double>()
    for (i in 0 until n) {
        val t = i * dt
        val me = te + gauss(rng, sigma)
        val mn = tn + gauss(rng, sigma)
        val fix = LocationFilter.Fix(toLat(me, mn), toLng(me, mn), sigma.toFloat(), (t * 1000).toLong(), "gps")
        val est = filter.update(fix)!!
        rawErr.add(distM(fix.lat, fix.lng, te, tn))
        val e = distM(est.lat, est.lng, te, tn)
        filtErr.add(e)
        if (i >= 60) steady.add(e)
        if (est.stationary) stationaryFlags++
        accuracies.add(est.accuracyMeters)
    }
    emit(
        "B_parked_sigma5",
        linkedMapOf<String, Double>()
            .also { m ->
                for ((k, value) in stats(rawErr)) m["raw_$k"] = value
                for ((k, value) in stats(filtErr)) m["filt_$k"] = value
                for ((k, value) in stats(steady)) m["steady_$k"] = value
                m["stationary_flag_fraction"] = stationaryFlags.toDouble() / n
                m["mean_reported_acc_m"] = accuracies.average()
            }
    )
}

/** Scenario C: first fix is a cached GPS-class fix 55 km away; then truthful GPS fixes. */
fun scenarioLyingAnchor(rng: Random, sigma: Double = 8.5, n: Int = 400) {
    val filter = LocationFilter()
    val dt = 3.0
    val offsetM = 55_000.0
    var reanchorFix = -1
    val errs = ArrayList<Double>()
    for (i in 0 until n) {
        val t = i * dt
        val te = 0.0
        val tn = 0.0
        val lie = i == 0
        val me = (if (lie) offsetM else te) + gauss(rng, sigma)
        val mn = tn + gauss(rng, sigma)
        val fix = LocationFilter.Fix(toLat(me, mn), toLng(me, mn), sigma.toFloat(), (t * 1000).toLong(), "gps")
        val est = filter.update(fix)!!
        val e = distM(est.lat, est.lng, te, tn)
        errs.add(e)
        if (reanchorFix < 0 && e < 100.0) reanchorFix = i
    }
    val after = if (reanchorFix >= 0) errs.subList(reanchorFix, errs.size) else emptyList()
    val before = if (reanchorFix >= 0) errs.subList(0, reanchorFix) else errs
    emit(
        "C_lying_first_fix_55km",
        linkedMapOf<String, Double>()
            .also { m ->
                m["reanchor_fix_index"] = reanchorFix.toDouble()
                m["seconds_to_reanchor"] = reanchorFix * dt
                for ((k, value) in stats(before)) m["before_$k"] = value
                for ((k, value) in stats(after)) m["after_$k"] = value
            }
    )
}

/** Scenario D: parked + GPS denied for 16 min (far network fixes, accuracy 300 m, plus NaN glitches). */
fun scenarioGpsDenied(rng: Random, n: Int = 320) {
    val filter = LocationFilter()
    val dt = 3.0
    val te = 0.0
    val tn = 0.0
    // 5 good GPS fixes (15 s) then 16 min of bad network + NaN
    var maxAcc = 0.0
    var nanCount = 0
    var nanRejected = 0
    var finalErr = 0.0
    var anyNonFinite = false
    for (i in 0 until n) {
        val t = i * dt
        if (i < 5) {
            val me = te + gauss(rng, 5.0)
            val mn = tn + gauss(rng, 5.0)
            filter.update(LocationFilter.Fix(toLat(me, mn), toLng(me, mn), 5f, (t * 1000).toLong(), "gps"))
            continue
        }
        val isNan = rng.nextDouble() < 0.05
        val est: LocationFilter.Estimate?
        if (isNan) {
            nanCount++
            est = filter.update(LocationFilter.Fix(Double.NaN, Double.NaN, 5f, (t * 1000).toLong(), "fused"))
            if (est?.outlier == true) nanRejected++
        } else {
            val ang = rng.nextDouble() * 2 * Math.PI
            val jump = 2_000.0 + rng.nextDouble() * 3_000.0
            val me = te + cos(ang) * jump
            val mn = tn + kotlin.math.sin(ang) * jump
            est = filter.update(LocationFilter.Fix(toLat(me, mn), toLng(me, mn), 300f, (t * 1000).toLong(), "network"))
        }
        if (est != null) {
            if (!est.lat.isFinite() || !est.lng.isFinite() || !est.accuracyMeters.isFinite()) anyNonFinite = true
            maxAcc = maxOf(maxAcc, est.accuracyMeters)
            finalErr = distM(est.lat, est.lng, te, tn)
        }
    }
    emit(
        "D_gps_denied_16min",
        linkedMapOf(
            "max_reported_acc_m" to maxAcc,
            "final_pos_error_m" to finalErr,
            "nan_fixes_injected" to nanCount.toDouble(),
            "nan_fixes_rejected" to nanRejected.toDouble(),
            "nonfinite_outputs" to (if (anyNonFinite) 1.0 else 0.0),
        )
    )
}

/** Scenario F: parked device, GPS jitter sigma 5 m, 1 h at 3 s. How long do stationary
 *  flags (speed < 0.8 m/s) hold consecutively? The adaptive cadence switches to 30 s only
 *  after 60 s of CONTINUOUS stationary flags = 20 consecutive fixes at 3 s. */
fun scenarioDebounce(rng: Random, sigma: Double = 5.0, tag: String = "sigma5", n: Int = 1200) {
    val filter = LocationFilter()
    val dt = 3.0
    var run = 0
    var maxRun = 0
    var runs20 = 0
    var flagged = 0
    for (i in 0 until n) {
        val t = i * dt
        val me = gauss(rng, sigma)
        val mn = gauss(rng, sigma)
        val fix = LocationFilter.Fix(toLat(me, mn), toLng(me, mn), sigma.toFloat(), (t * 1000).toLong(), "gps")
        val est = filter.update(fix)!!
        if (est.stationary) {
            flagged++
            run++
            maxRun = maxOf(maxRun, run)
            if (run == 20) runs20++
        } else {
            run = 0
        }
    }
    emit(
        "F_parked_debounce_$tag",
        linkedMapOf(
            "stationary_flag_fraction" to flagged.toDouble() / n,
            "max_consecutive_stationary" to maxRun.toDouble(),
            "windows_completed_60s" to runs20.toDouble(),
            "windows_possible" to ((n - 1) / 20).toDouble(),
        )
    )
}

/** Scenario E: single 500 m cell-tower fix (accuracy 300 m) injected into a parked track. */
fun scenarioCellSpike(rng: Random, sigma: Double = 5.0, n: Int = 200) {
    val filter = LocationFilter()
    val dt = 3.0
    val te = 0.0
    val tn = 0.0
    var preErr = 0.0
    var spikeErr = 0.0
    var spikeOutlier = false
    for (i in 0 until n) {
        val t = i * dt
        val spike = i == 100
        val me = (if (spike) 500.0 else te) + gauss(rng, if (spike) 50.0 else sigma)
        val mn = tn + gauss(rng, if (spike) 50.0 else sigma)
        val fix = LocationFilter.Fix(toLat(me, mn), toLng(me, mn), (if (spike) 300f else sigma.toFloat()), (t * 1000).toLong(), if (spike) "network" else "gps")
        val est = filter.update(fix)!!
        val e = distM(est.lat, est.lng, te, tn)
        if (i == 99) preErr = e
        if (spike) { spikeErr = e; spikeOutlier = est.outlier }
    }
    emit(
        "E_cell_spike_500m",
        linkedMapOf(
            "pre_err_m" to preErr,
            "spike_output_err_m" to spikeErr,
            "spike_rejected" to (if (spikeOutlier) 1.0 else 0.0),
            "position_shift_m" to kotlin.math.abs(spikeErr - preErr),
        )
    )
}

fun main() {
    // Defaults reproduce raw_filter_sim.jsonl exactly (seed 20261231, 20 trials).
    // Set FILTER_SIM_SEED / FILTER_SIM_TRIALS for seed-sensitivity sweeps.
    val seed = System.getenv("FILTER_SIM_SEED")?.toLongOrNull() ?: 20261231L
    val trials = System.getenv("FILTER_SIM_TRIALS")?.toIntOrNull() ?: 20
    println("# FilterSim run seed=$seed pin=946b9ace")
    // 20 Monte Carlo trials per scenario for dispersion
    for (trial in 0 until trials) {
        val rng = Random(seed + trial)
        scenarioWalk(rng)
        scenarioParked(rng)
        scenarioLyingAnchor(rng)
        scenarioGpsDenied(rng)
        scenarioCellSpike(rng)
        scenarioDebounce(rng, 2.5, "sigma2.5")
        scenarioDebounce(rng, 3.5, "sigma3.5")
        scenarioDebounce(rng, 5.0, "sigma5")
        scenarioDebounce(rng, 8.0, "sigma8")
    }
}
