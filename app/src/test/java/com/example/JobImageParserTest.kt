package com.example

import com.example.data.JobImageReader
import com.example.data.mergeJobDescriptionWithContact
import org.junit.Assert.assertEquals
import org.junit.Test

class JobImageParserTest {

    @Test
    fun mergeJobDescriptionWithContact_appendsMissingEmail() {
        val merged = mergeJobDescriptionWithContact(
            description = "Senior Android Engineer — Remote",
            recruiterEmail = "careers@acme.com",
        )
        assertEquals(
            "Senior Android Engineer — Remote\n\nApply to: careers@acme.com",
            merged,
        )
    }

    @Test
    fun mergeJobDescriptionWithContact_doesNotDuplicateExistingEmail() {
        val original = "Send CV to HR@Acme.com before Friday."
        val merged = mergeJobDescriptionWithContact(
            description = original,
            recruiterEmail = "hr@acme.com",
        )
        assertEquals(original, merged)
    }

    @Test
    fun calculateSampleSize_downscalesOversizedImagesByPowerOfTwo() {
        assertEquals(1, JobImageReader.calculateSampleSize(1200, 900, 1600))
        assertEquals(2, JobImageReader.calculateSampleSize(2400, 1800, 1600))
        assertEquals(4, JobImageReader.calculateSampleSize(4800, 3600, 1600))
    }
}
