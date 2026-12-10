package com.jondude.partforgecamera

import kotlin.math.max

/** The camera's focal length in pixels, which the tablet needs to tell height from distance. */
object Lens {
    /**
     * From the lens's own calibration: [fx] in pixels of the sensor's active area, [activeLong]
     * pixels along its long side, for a photo [imageLong] pixels along its long side.
     */
    fun fromCalibration(fx: Double, activeLong: Int, imageLong: Int): Double? =
        if (fx > 0 && activeLong > 0 && imageLong > 0) fx * imageLong / activeLong else null

    /**
     * From the focal length in mm and the sensor's physical size: [sensorW] × [sensorH] mm for the
     * whole pixel array of [arrayW] × [arrayH], of which [activeW] × [activeH] is used.
     */
    fun fromFocalLength(focalMm: Double, sensorW: Double, sensorH: Double, arrayW: Int, arrayH: Int, activeW: Int, activeH: Int, imageLong: Int): Double? {
        if (focalMm <= 0 || sensorW <= 0 || sensorH <= 0 || arrayW <= 0 || arrayH <= 0 || imageLong <= 0) return null
        val pxMm = max(sensorW / arrayW, sensorH / arrayH)
        val activeLongMm = max(activeW, activeH) * pxMm
        return if (activeLongMm > 0) focalMm * imageLong / activeLongMm else null
    }
}
