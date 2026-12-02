package com.example

import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioClip
import com.example.data.model.AudioTrackType
import com.example.data.model.FilterPreset
import com.example.data.model.MediaType
import com.example.data.model.TemplateCatalog
import com.example.data.model.TimelineState
import com.example.data.model.TransitionType
import com.example.data.model.VideoClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun timelineState_calculatesDurationsAndClipPositions() {
        val clip1 = VideoClip(
            id = "clip_1",
            uriString = "content://media/1",
            title = "Intro",
            mediaType = MediaType.VIDEO,
            sourceDurationMs = 8000L,
            trimStartMs = 1000L,
            trimEndMs = 5000L,
            speed = 2f,
            transitionIn = TransitionType.ZOOM_IN,
            filterPreset = FilterPreset.CYBER_NEON
        )
        val clip2 = VideoClip(
            id = "clip_2",
            uriString = "content://media/2",
            title = "Outro",
            mediaType = MediaType.IMAGE,
            sourceDurationMs = 3000L,
            trimStartMs = 0L,
            trimEndMs = 3000L,
            speed = 1f
        )
        val audio = AudioClip(
            id = "aud_1",
            title = "Cyber Pulse",
            trackType = AudioTrackType.MUSIC,
            uriString = "file:///audio.wav",
            startTimeMs = 0L,
            durationMs = 10000L,
            trimStartMs = 0L,
            trimEndMs = 8000L
        )

        val timeline = TimelineState(
            clips = listOf(clip1, clip2),
            audioClips = listOf(audio),
            aspectRatio = AspectRatioOption.RATIO_16_9,
            masterFilter = FilterPreset.CINEMA_TEAL
        )

        assertEquals(2000L, clip1.effectiveDurationMs)
        assertEquals(5000L, timeline.totalVideoDurationMs)
        assertEquals(8000L, timeline.totalDurationMs)
        assertEquals(2000L, timeline.clipStartTimeMs("clip_2"))

        val hit = timeline.clipAtTime(2500L)
        assertNotNull(hit)
        assertEquals("clip_2", hit?.first?.id)
        assertEquals(500L, hit?.second)
        assertTrue(TemplateCatalog.allTemplates.size >= 7)
    }
}
