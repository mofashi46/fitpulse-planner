package com.fitpulse.planner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealPhotoStoreTest {

    @Test
    fun sanitizeFileName_acceptsSafeBackupFileNames() {
        assertEquals("meal_1700000000000_abcd1234.jpg", MealPhotoStore.sanitizeFileName("meal_1700000000000_abcd1234.jpg"))
        assertEquals("photo-1.JPG", MealPhotoStore.sanitizeFileName("  photo-1.JPG  "))
    }

    @Test
    fun sanitizeFileName_rejectsTraversalAndUnsafeCharacters() {
        listOf(
            "../../evil.jpg",
            "..",
            ".",
            "",
            "   ",
            "sub/dir.jpg",
            "sub\\dir.jpg",
            ".hidden.jpg",
            "meal 1.jpg",
            "照片.jpg",
            "a\u0000b.jpg",
        ).forEach { raw ->
            assertNull("应拒绝：$raw", MealPhotoStore.sanitizeFileName(raw))
        }
        assertNull(MealPhotoStore.sanitizeFileName(null))
    }

    @Test
    fun sanitizeFileName_boundsLengthTo120Characters() {
        val longName = "a".repeat(200)
        val sanitized = MealPhotoStore.sanitizeFileName(longName)
        assertEquals(120, sanitized?.length)
        assertEquals("a".repeat(120), sanitized)
    }
}