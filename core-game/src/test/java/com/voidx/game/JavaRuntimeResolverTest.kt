package com.voidx.game

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class JavaRuntimeResolverTest {
    private val resolver = JavaRuntimeResolver(File("/tmp/none"))

    @Test fun oldVersionsDefaultToJava8() {
        assertEquals(8, resolver.requiredMajor(VersionMeta(id = "b1.7.3")))
    }

    @Test fun usesMajorFromVersionJson() {
        val meta = VersionMeta(id = "1.21", javaVersion = VersionMeta.JavaVersion("java-runtime-delta", 21))
        assertEquals(21, resolver.requiredMajor(meta))
    }
}
