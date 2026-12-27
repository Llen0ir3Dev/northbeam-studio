package dev.northbeam.model

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RtmpValidationTest {
    @Test
    fun acceptsManualRtmpAndRtmpsKeys() {
        assertNull(RtmpValidation.validate("Local", "rtmp://127.0.0.1/live", "abc123"))
        assertNull(RtmpValidation.validate("Secure", "rtmps://ingest.example.com/live", "secret"))
    }

    @Test
    fun rejectsInvalidInputs() {
        assertNotNull(RtmpValidation.validate("", "rtmp://host/live", "key"))
        assertNotNull(RtmpValidation.validate("Label", "https://host/live", "key"))
        assertNotNull(RtmpValidation.validate("Label", "rtmp://", "key"))
        assertNotNull(RtmpValidation.validate("Label", "rtmp://host/live", ""))
    }
}
