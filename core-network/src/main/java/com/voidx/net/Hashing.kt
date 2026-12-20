package com.voidx.net

import java.io.File
import java.security.MessageDigest

fun File.sha1(): String {
    val md = MessageDigest.getInstance("SHA-1")
    inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}
