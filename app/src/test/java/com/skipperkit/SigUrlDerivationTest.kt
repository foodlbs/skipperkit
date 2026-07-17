package com.skipperkit

import org.junit.Assert.assertEquals
import org.junit.Test

class SigUrlDerivationTest {
    @Test fun plainUrl_appendsSig() {
        assertEquals(
            "https://host/config.json.sig",
            deriveSigUrl("https://host/config.json"),
        )
    }

    @Test fun urlWithQuery_insertsSigBeforeQuery() {
        assertEquals(
            "https://host/config.json.sig?v=1",
            deriveSigUrl("https://host/config.json?v=1"),
        )
    }

    @Test fun urlWithFragment_insertsSigBeforeFragment() {
        assertEquals(
            "https://host/config.json.sig#top",
            deriveSigUrl("https://host/config.json#top"),
        )
    }

    @Test fun urlWithQueryAndFragment_insertsSigBeforeQuery() {
        assertEquals(
            "https://host/config.json.sig?v=1#top",
            deriveSigUrl("https://host/config.json?v=1#top"),
        )
    }
}
