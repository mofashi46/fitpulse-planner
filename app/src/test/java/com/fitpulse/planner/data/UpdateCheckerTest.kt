package com.fitpulse.planner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val sampleJson = """
        {
          "tag_name": "v1.4.1",
          "name": "FitPulse Android v1.4.1",
          "body": "修复若干问题\n新增训练动作",
          "html_url": "https://github.com/example-fitpulse/fitpulse-android/releases/tag/v1.4.1",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "FitPulse-1.4.1-测试版.apk",
              "browser_download_url": "https://github.com/example-fitpulse/fitpulse-android/releases/download/v1.4.1/FitPulse-1.4.1.apk",
              "size": 18300000
            },
            {
              "name": "FitPulse-Android-v1.4.1-源码.zip",
              "browser_download_url": "https://github.com/example-fitpulse/fitpulse-android/releases/download/v1.4.1/source.zip",
              "size": 400000
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parseLatestRelease_readsCoreFields() {
        val release = UpdateChecker.parseLatestRelease(sampleJson)

        assertEquals("v1.4.1", release.tagName)
        assertEquals("FitPulse Android v1.4.1", release.name)
        assertEquals("修复若干问题\n新增训练动作", release.notes)
        assertEquals("https://github.com/example-fitpulse/fitpulse-android/releases/tag/v1.4.1", release.htmlUrl)
        assertEquals(2, release.assets.size)
        assertEquals("FitPulse-1.4.1-测试版.apk", release.assets[0].name)
        assertEquals(18300000L, release.assets[0].size)
        assertEquals("v1.4.1", release.displayVersion)
    }

    @Test
    fun parseLatestRelease_ignoresUnknownFieldsAndMissingOptionals() {
        val minimal = """{"tag_name":"v2.0.0","extra_field":"ignored"}"""
        val release = UpdateChecker.parseLatestRelease(minimal)

        assertEquals("v2.0.0", release.tagName)
        assertEquals("", release.name)
        assertTrue(release.assets.isEmpty())
        assertEquals("v2.0.0", release.displayVersion)
    }

    @Test
    fun parseLatestRelease_invalidJsonThrowsUpdateCheckException() {
        val invalid = listOf("", "not json", "[]", "{ broken")
        invalid.forEach { raw ->
            var thrown = false
            try {
                UpdateChecker.parseLatestRelease(raw)
            } catch (_: UpdateCheckException) {
                thrown = true
            }
            assertTrue("无效 JSON 应抛出 UpdateCheckException：$raw", thrown)
        }
    }

    @Test
    fun displayVersion_fallsBackToNameThenUnknown() {
        val withName = UpdateChecker.parseLatestRelease("""{"tag_name":"","name":"FitPulse 1.4.1"}""")
        assertEquals("FitPulse 1.4.1", withName.displayVersion)

        val blank = UpdateChecker.parseLatestRelease("""{"tag_name":"","name":""}""")
        assertEquals("未知版本", blank.displayVersion)
    }

    @Test
    fun compareVersions_handlesVPrefixAndDifferentLengths() {
        assertEquals(0, UpdateChecker.compareVersions("1.4.0", "1.4.0"))
        assertEquals(0, UpdateChecker.compareVersions("v1.4.0", "1.4.0"))
        assertEquals(0, UpdateChecker.compareVersions("V1.4", "1.4.0"))
        assertTrue(UpdateChecker.compareVersions("1.4.1", "1.4.0") > 0)
        assertTrue(UpdateChecker.compareVersions("1.4.0", "1.4.1") < 0)
        assertTrue(UpdateChecker.compareVersions("1.10.0", "1.9.9") > 0)
        assertTrue(UpdateChecker.compareVersions("2.0", "1.99.99") > 0)
        assertEquals(0, UpdateChecker.compareVersions("1.4.0-beta", "1.4.0"))
        assertEquals(0, UpdateChecker.compareVersions("1.4.0+5", "1.4.0"))
        assertEquals(0, UpdateChecker.compareVersions("abc", "0.0.0"))
    }

    @Test
    fun isNewerVersion_comparesAgainstCurrentVersion() {
        assertTrue(UpdateChecker.isNewerVersion("v1.4.1", "1.4.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.4.0", "1.4.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.3.9", "1.4.0"))
        assertTrue(UpdateChecker.isNewerVersion("1.5", "1.4.0"))
    }

    @Test
    fun selectApkAsset_picksApkDownloadLink() {
        val release = UpdateChecker.parseLatestRelease(sampleJson)
        val asset = UpdateChecker.selectApkAsset(release)

        assertNotNull(asset)
        assertEquals("FitPulse-1.4.1-测试版.apk", asset!!.name)
        assertTrue(asset.downloadUrl.startsWith("https://"))
        assertTrue(asset.downloadUrl.endsWith(".apk"))
        assertFalse(asset.name.endsWith(".zip"))
    }

    @Test
    fun selectApkAsset_ignoresNonApkAssets() {
        val raw = """
            {
              "tag_name": "v1.4.1",
              "assets": [
                {"name": "源码.zip", "browser_download_url": "https://example.com/source.zip", "size": 100},
                {"name": "说明.md", "browser_download_url": "https://example.com/readme.md", "size": 10},
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt", "size": 5}
              ]
            }
        """.trimIndent()
        val release = UpdateChecker.parseLatestRelease(raw)

        assertNull(UpdateChecker.selectApkAsset(release))
    }

    @Test
    fun selectApkAsset_ignoresNonHttpsDownloadUrl() {
        val raw = """
            {
              "tag_name": "v1.4.1",
              "assets": [
                {"name": "FitPulse.apk", "browser_download_url": "http://example.com/FitPulse.apk", "size": 100},
                {"name": "FitPulse2.apk", "browser_download_url": "file:///sdcard/FitPulse.apk", "size": 100}
              ]
            }
        """.trimIndent()
        val release = UpdateChecker.parseLatestRelease(raw)

        assertNull(UpdateChecker.selectApkAsset(release))
    }

    @Test
    fun selectApkAsset_skipsInsecureApkAndKeepsSecureOne() {
        val raw = """
            {
              "tag_name": "v1.4.1",
              "assets": [
                {"name": "beta.APK", "browser_download_url": "http://example.com/beta.APK", "size": 100},
                {"name": "release.APK", "browser_download_url": "https://example.com/release.APK", "size": 200}
              ]
            }
        """.trimIndent()
        val release = UpdateChecker.parseLatestRelease(raw)
        val asset = UpdateChecker.selectApkAsset(release)

        assertNotNull(asset)
        assertEquals("release.APK", asset!!.name)
        assertEquals("https://example.com/release.APK", asset.downloadUrl)
        assertEquals(200L, asset.size)
    }
}