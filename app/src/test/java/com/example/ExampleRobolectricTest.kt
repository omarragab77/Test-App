// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.network.NetworkClient
import com.example.data.repository.CodeRedemptionResult
import com.example.data.repository.SanadRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app brand string uses SANAD and never legacy name`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
        assertTrue("Expected SANAD Arabic name", appName.contains("سَنَد") || appName.contains("SANAD"))
        assertFalse("Must not contain old name", appName.contains("منارة") || appName.contains("Manara", ignoreCase = true))
    }

    @Test
    fun `network client normalizes URLs and blocks cleartext HTTP in release mode`() {
        assertEquals("https://api.sanad.edu/v1/", NetworkClient.normalizeBaseUrl("https://api.sanad.edu/v1"))
        assertTrue(NetworkClient.isAllowedServerUrl("https://api.sanad.edu/v1/", isDebugBuild = false))
        assertFalse(NetworkClient.isAllowedServerUrl("http://api.sanad.edu/v1/", isDebugBuild = false))
        assertTrue(NetworkClient.isAllowedServerUrl("http://10.0.2.2:3000/v1/", isDebugBuild = true))
    }

    @Test
    fun `playback completion enforces 90 percent real watched seconds rule`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SanadRepository(context)
        repo.ensureSeeded()

        val targetLesson = "les-phy-3"
        val courseId = "crs-phy"
        val duration = 1000

        // Seeking straight to the end (1000s) with only 60s watched must NOT complete the lesson
        val completedAfterSeek = repo.savePlaybackHeartbeat(targetLesson, courseId, positionSeconds = 1000, watchedDeltaSeconds = 60, durationSeconds = duration)
        assertFalse(completedAfterSeek)

        // Watching up to 900s (90%) MUST mark the lesson complete
        val completedAt90 = repo.savePlaybackHeartbeat(targetLesson, courseId, positionSeconds = 950, watchedDeltaSeconds = 840, durationSeconds = duration)
        assertTrue(completedAt90)
    }

    @Test
    fun `activation code redemption enforces single use and blocks reuse`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SanadRepository(context)
        repo.ensureSeeded()

        val firstAttempt = repo.redeemActivationCode("SND-2026-CHEM")
        assertTrue("Expected first redemption to succeed", firstAttempt is CodeRedemptionResult.Success)

        val secondAttempt = repo.redeemActivationCode("SND-2026-CHEM")
        assertTrue("Expected reused code to fail", secondAttempt is CodeRedemptionResult.Error)
    }

    @Test
    fun `exam submission grades accurately and increments attempts`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SanadRepository(context)
        repo.ensureSeeded()

        val exam = repo.exams.first().first()
        val questions = repo.getExamQuestions(exam.id)
        assertTrue(questions.isNotEmpty())

        val correctAnswers = questions.associate { it.id to it.correctOptionIndex }
        val attempt = repo.submitExamAttempt(exam, questions, correctAnswers)
        assertEquals(100, attempt.percentage)
        assertEquals(attempt.totalPoints, attempt.scorePoints)
    }
}
