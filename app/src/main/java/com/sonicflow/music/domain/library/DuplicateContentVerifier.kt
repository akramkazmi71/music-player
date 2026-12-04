package com.sonicflow.music.domain.library

import java.io.InputStream
import java.security.MessageDigest

object DuplicateContentVerifier {
    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    fun exactGroups(contentHashesBySongId: Map<Long, String>): List<List<Long>> =
        contentHashesBySongId.entries
            .groupBy(Map.Entry<Long, String>::value)
            .values
            .filter { it.size > 1 }
            .map { group -> group.map(Map.Entry<Long, String>::key).sorted() }
            .sortedBy { it.first() }
}
