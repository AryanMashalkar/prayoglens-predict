package com.prayoglens.slm

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.RandomAccessFile

class ModelLocatorTest {
    @TempDir lateinit var dir: File

    private fun file(name: String, mb: Long) = File(dir, name).also { RandomAccessFile(it, "rw").use { f -> f.setLength(mb * 1024 * 1024) } }

    @Test
    fun partialDownloadIsIgnored() {
        file("qwen.litertlm.part", 5)
        assertNull(ModelLocator.find(dir))
    }

    @Test
    fun onlyCompletedLitertlmIsPicked() {
        file("qwen.litertlm.part", 5)
        val done = file("qwen.litertlm", 60)
        assertEquals(done, ModelLocator.find(dir))
    }
}
