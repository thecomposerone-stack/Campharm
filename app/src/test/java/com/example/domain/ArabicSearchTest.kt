package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicSearchTest {

    @Test
    fun `normalize unifies hamza variants taa marbuta yaa diacritics and tatweel`() {
        assertEquals("انسولين", ArabicSearch.normalize("أنسولين"))
        assertEquals("ايبوبروفين", ArabicSearch.normalize("إيبوبروفين"))
        assertEquals("اسبرين", ArabicSearch.normalize("آسبرين"))
        assertEquals("كبسوله", ArabicSearch.normalize("كبسولة"))
        assertEquals("حمي", ArabicSearch.normalize("حمى"))
        assertEquals("باراسيتامول", ArabicSearch.normalize("بَارَاسِيـتَامُول"))
    }

    @Test
    fun `matches finds Arabic medicine names regardless of hamza or diacritics`() {
        assertTrue(ArabicSearch.matches("أنسولين جلارجين", ArabicSearch.normalize("انسولين")))
        assertTrue(ArabicSearch.matches("أقراص خافضة للحرارة", ArabicSearch.normalize("خافضه للحراره")))
        assertTrue(ArabicSearch.matches("أموكسيسيلين 500", ArabicSearch.normalize("اموكسيسيلين")))
        assertTrue(ArabicSearch.matches("Paracetamol 500", ArabicSearch.normalize("paracetamol")))
        assertFalse(ArabicSearch.matches("أموكسيسيلين 500", ArabicSearch.normalize("فيتامين")))
    }
}
