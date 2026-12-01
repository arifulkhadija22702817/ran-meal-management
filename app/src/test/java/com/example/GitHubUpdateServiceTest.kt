package com.example

import com.example.data.service.GitHubUpdateService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GitHubUpdateServiceTest {

    @Test
    fun testExtractVersionCodeFromCiTag() {
        assertEquals(42, GitHubUpdateService.extractVersionCodeFromTag("v1.0.42"))
        assertEquals(7, GitHubUpdateService.extractVersionCodeFromTag("1.0.7"))
        assertEquals(15, GitHubUpdateService.extractVersionCodeFromTag("v15"))
        assertEquals(0, GitHubUpdateService.extractVersionCodeFromTag("release-latest"))
    }

    @Test
    fun testVersionComparison() {
        assertTrue(
            GitHubUpdateService.isRemoteVersionNewer(
                currentVersionCode = 5,
                currentVersionName = "1.0.5",
                remoteVersionCode = 6,
                remoteVersionName = "1.0.6"
            )
        )
        assertFalse(
            GitHubUpdateService.isRemoteVersionNewer(
                currentVersionCode = 6,
                currentVersionName = "1.0.6",
                remoteVersionCode = 6,
                remoteVersionName = "1.0.6"
            )
        )
        assertFalse(
            GitHubUpdateService.isRemoteVersionNewer(
                currentVersionCode = 10,
                currentVersionName = "1.0.10",
                remoteVersionCode = 9,
                remoteVersionName = "1.0.9"
            )
        )
        // Semantic major bump overrides lower CI run number
        assertTrue(
            GitHubUpdateService.isRemoteVersionNewer(
                currentVersionCode = 20,
                currentVersionName = "1.0.20",
                remoteVersionCode = 1,
                remoteVersionName = "2.0.0"
            )
        )
    }

    @Test
    fun testParseReleaseJsonWithApkAndVersionJson() {
        val releaseJson = """
            {
              "tag_name": "v1.0.12",
              "name": "MessMate v1.0.12",
              "body": "Fix meal calculation and add GitHub update gate",
              "html_url": "https://github.com/arifulkhadija22702817/ran-meal-management/releases/tag/v1.0.12",
              "published_at": "2026-11-30T10:00:00Z",
              "draft": false,
              "assets": [
                {
                  "name": "version.json",
                  "browser_download_url": "https://github.com/example/version.json",
                  "size": 48
                },
                {
                  "name": "app-debug.apk",
                  "url": "https://api.github.com/repos/arifulkhadija22702817/ran-meal-management/releases/assets/998877",
                  "browser_download_url": "https://github.com/example/app-debug.apk",
                  "size": 12582912
                }
              ]
            }
        """.trimIndent()

        val versionJson = """{"versionCode":12,"versionName":"1.0.12"}"""
        val parsed = GitHubUpdateService.parseReleaseJson(releaseJson, versionJson)

        assertNotNull(parsed)
        assertEquals("v1.0.12", parsed!!.tagName)
        assertEquals("1.0.12", parsed.versionName)
        assertEquals(12, parsed.versionCode)
        assertEquals("https://github.com/example/app-debug.apk", parsed.apkDownloadUrl)
        assertEquals(
            "https://api.github.com/repos/arifulkhadija22702817/ran-meal-management/releases/assets/998877",
            parsed.apkApiAssetUrl
        )
        assertEquals("app-debug.apk", parsed.apkFileName)
        assertEquals(12582912L, parsed.apkSizeBytes)
        assertEquals("Fix meal calculation and add GitHub update gate", parsed.releaseNotes)
    }

    @Test
    fun testDraftReleaseIsIgnored() {
        val draftJson = """
            {
              "tag_name": "v1.0.99",
              "draft": true,
              "assets": []
            }
        """.trimIndent()

        assertNull(GitHubUpdateService.parseReleaseJson(draftJson))
    }

    @Test
    fun testCommitShaComparison() {
        assertTrue(GitHubUpdateService.isCommitShaNewer("abc1234", "def567890123"))
        assertFalse(GitHubUpdateService.isCommitShaNewer("abc1234", "abc123456789"))
        assertFalse(GitHubUpdateService.isCommitShaNewer("", "def567890123"))
    }

    @Test
    fun testParseFirstReleaseFromArrayAndLatestCommit() {
        val releasesArray = """
            [
              {"tag_name": "v1.0.20", "draft": true, "assets": []},
              {"tag_name": "v1.0.19", "draft": false, "name": "MessMate v1.0.19", "assets": []}
            ]
        """.trimIndent()
        val firstNonDraft = GitHubUpdateService.parseFirstReleaseFromArray(releasesArray)
        assertNotNull(firstNonDraft)
        val parsedRelease = GitHubUpdateService.parseReleaseJson(firstNonDraft!!)
        assertEquals("v1.0.19", parsedRelease?.tagName)

        val commitsArray = """
            [
              {
                "sha": "9f8e7d6c5b4a",
                "html_url": "https://github.com/arifulkhadija22702817/ran-meal-management/commit/9f8e7d6c5b4a",
                "commit": {
                  "message": "Add mandatory GitHub update gate\n\nDetails here",
                  "committer": { "date": "2026-12-01T01:00:00Z" }
                }
              }
            ]
        """.trimIndent()
        val commit = GitHubUpdateService.parseLatestCommitJson(commitsArray)
        assertNotNull(commit)
        assertEquals("9f8e7d6c5b4a", commit!!.sha)
        assertEquals("Add mandatory GitHub update gate", commit.message)
    }

    @Test
    fun testGitHubTokenPersistsAcrossClearCachedUpdate() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        GitHubUpdateService.saveGitHubToken(context, "  ghp_example_readonly_token  ")
        assertEquals("ghp_example_readonly_token", GitHubUpdateService.getGitHubToken(context))

        GitHubUpdateService.clearCachedUpdate(context)
        assertEquals("ghp_example_readonly_token", GitHubUpdateService.getGitHubToken(context))

        GitHubUpdateService.saveGitHubToken(context, "")
        assertEquals("", GitHubUpdateService.getGitHubToken(context))
    }

    @Test
    fun testParseReleaseAtomAndCommitAtomFallback() {
        val repo = "arifulkhadija22702817/ran-meal-management"
        val releaseAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/12345/v1.0.25</id>
                <updated>2026-12-01T10:00:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/$repo/releases/tag/v1.0.25"/>
                <title>MessMate v1.0.25</title>
                <content type="html">&lt;p&gt;Added update tab&lt;/p&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val release = GitHubUpdateService.parseReleaseAtomXml(
            releaseAtom,
            repo,
            """{"versionCode":25,"versionName":"1.0.25"}"""
        )
        assertNotNull(release)
        assertEquals("v1.0.25", release!!.tagName)
        assertEquals(25, release.versionCode)
        assertEquals("1.0.25", release.versionName)
        assertEquals("Added update tab", release.releaseNotes)

        val commitAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Grit::Commit/abcdef1234567890</id>
                <link rel="alternate" type="text/html" href="https://github.com/$repo/commit/abcdef1234567890"/>
                <title>
                  Enable email and in-app update notifications
                </title>
                <updated>2026-12-01T10:05:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()

        val commit = GitHubUpdateService.parseCommitAtomXml(commitAtom, repo)
        assertNotNull(commit)
        assertEquals("abcdef1234567890", commit!!.sha)
        assertEquals("Enable email and in-app update notifications", commit.message)
    }

    @Test
    fun testBaselineCommitShaDetectsNewPushImmediately() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        GitHubUpdateService.clearCachedUpdate(context)
        val firstCheck = GitHubUpdateService.hasCommitChangedSinceBaseline(context, "1111111aaaaaaaa")
        assertFalse(firstCheck)

        val sameCommitCheck = GitHubUpdateService.hasCommitChangedSinceBaseline(context, "1111111aaaaaaaa")
        assertFalse(sameCommitCheck)

        val newPushCheck = GitHubUpdateService.hasCommitChangedSinceBaseline(context, "2222222bbbbbbbb")
        assertTrue(newPushCheck)
    }

    @Test
    fun testArchiveVersionAndSigningDigestValidation() {
        assertFalse(
            GitHubUpdateService.isArchiveVersionAcceptable(
                archiveVersionCode = 5L,
                installedVersionCode = 6L,
                expectedReleaseVersionCode = 7
            )
        )
        assertFalse(
            GitHubUpdateService.isArchiveVersionAcceptable(
                archiveVersionCode = 6L,
                installedVersionCode = 6L,
                expectedReleaseVersionCode = 7
            )
        )
        assertTrue(
            GitHubUpdateService.isArchiveVersionAcceptable(
                archiveVersionCode = 7L,
                installedVersionCode = 6L,
                expectedReleaseVersionCode = 7
            )
        )

        assertTrue(
            GitHubUpdateService.doSigningDigestsMatch(
                setOf("AA:BB:CC"),
                setOf("AA:BB:CC", "DD:EE:FF")
            )
        )
        assertFalse(
            GitHubUpdateService.doSigningDigestsMatch(
                setOf("AA:BB:CC"),
                setOf("11:22:33")
            )
        )
    }

    @Test
    fun testGetDownloadedApkRejectsCorruptOrUnpublishedRelease() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
        val badApk = java.io.File(updatesDir, "messmate-1.0+abc1234.apk")
        badApk.writeText("not-a-zip-apk")

        val commitPendingRelease = com.example.data.service.GitHubReleaseInfo(
            tagName = "commit-abc1234",
            versionName = "1.0+abc1234",
            versionCode = 2,
            releaseTitle = "New Commit",
            releaseNotes = "Push",
            htmlUrl = "https://github.com/example/releases",
            publishedAt = "",
            apkDownloadUrl = null,
            apkFileName = null,
            apkSizeBytes = 0L
        )
        assertNull(GitHubUpdateService.getDownloadedApkIfReady(context, commitPendingRelease))
        GitHubUpdateService.clearDownloadedApks(context)
        assertFalse(badApk.exists())
    }
}
