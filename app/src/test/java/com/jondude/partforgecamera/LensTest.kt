package com.jondude.partforgecamera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LensTest {
    @Test fun scalesTheCalibrationToThePhoto() {
        // A 4080-pixel-wide sensor area with fx 3000 px, saved as a 2040-pixel-wide photo.
        assertEquals(1500.0, Lens.fromCalibration(3000.0, 4080, 2040)!!, 1e-9)
        assertNull(Lens.fromCalibration(0.0, 4080, 2040))
    }

    @Test fun worksFromFocalLengthAndSensorSize() {
        // 6.9 mm lens, 8.16 × 6.12 mm sensor of 4080 × 3060 pixels, all used: 2 µm pixels.
        val f = Lens.fromFocalLength(6.9, 8.16, 6.12, 4080, 3060, 4080, 3060, 4080)!!
        assertEquals(3450.0, f, 1e-6)
        assertNull(Lens.fromFocalLength(0.0, 8.16, 6.12, 4080, 3060, 4080, 3060, 4080))
    }
}
