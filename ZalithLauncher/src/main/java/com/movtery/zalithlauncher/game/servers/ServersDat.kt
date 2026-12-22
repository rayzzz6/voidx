/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.game.servers

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/**
 * Minimal reader/writer for Minecraft's uncompressed NBT `servers.dat`, used to keep a featured
 * server at the top of the multiplayer list while preserving every other entry untouched.
 */
object ServersDat {
    private class Nbt(val type: Int, val value: Any)
    private class NbtList(val elementType: Int, val items: MutableList<Any>)

    /**
     * Makes sure [ip] is the first entry. Returns true when the file was changed.
     * If the existing file cannot be parsed it is left alone.
     */
    fun ensureFirst(gameDir: File, ip: String, name: String): Boolean {
        val file = File(gameDir, "servers.dat")
        return runCatching {
            val root: LinkedHashMap<String, Nbt>
            val servers: MutableList<Any>
            if (file.isFile) {
                root = readRoot(file.readBytes())
                val list = root["servers"]?.value as? NbtList
                servers = list?.items?.toMutableList() ?: mutableListOf()
            } else {
                root = LinkedHashMap()
                servers = mutableListOf()
            }

            @Suppress("UNCHECKED_CAST")
            fun ipOf(entry: Any): String? = ((entry as? Map<String, Nbt>)?.get("ip")?.value as? String)

            if (servers.firstOrNull()?.let { ipOf(it)?.equals(ip, true) } == true) return false

            servers.removeAll { ipOf(it)?.equals(ip, true) == true }
            val entry = LinkedHashMap<String, Nbt>()
            entry["ip"] = Nbt(8, ip)
            entry["name"] = Nbt(8, name)
            servers.add(0, entry)
            root["servers"] = Nbt(9, NbtList(10, servers))

            gameDir.mkdirs()
            val tmp = File(gameDir, "servers.dat.voidx_tmp")
            tmp.writeBytes(writeRoot(root))
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }.getOrDefault(false)
    }

    private fun readRoot(bytes: ByteArray): LinkedHashMap<String, Nbt> {
        val input = DataInputStream(bytes.inputStream())
        val type = input.readByte().toInt()
        if (type != 10) throw IOException("Root is not a compound")
        input.readUTF()
        @Suppress("UNCHECKED_CAST")
        return readPayload(input, 10) as LinkedHashMap<String, Nbt>
    }

    private fun writeRoot(root: LinkedHashMap<String, Nbt>): ByteArray {
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        out.writeByte(10)
        out.writeUTF("")
        writePayload(out, 10, root)
        out.flush()
        return bytes.toByteArray()
    }

    private fun readPayload(input: DataInputStream, type: Int): Any = when (type) {
        1 -> input.readByte()
        2 -> input.readShort()
        3 -> input.readInt()
        4 -> input.readLong()
        5 -> input.readFloat()
        6 -> input.readDouble()
        7 -> ByteArray(input.readInt()).also { input.readFully(it) }
        8 -> input.readUTF()
        9 -> {
            val elementType = input.readByte().toInt()
            val size = input.readInt()
            NbtList(elementType, MutableList(size) { readPayload(input, elementType) })
        }
        10 -> {
            val map = LinkedHashMap<String, Nbt>()
            while (true) {
                val t = input.readByte().toInt()
                if (t == 0) break
                val key = input.readUTF()
                map[key] = Nbt(t, readPayload(input, t))
            }
            map
        }
        11 -> IntArray(input.readInt()).also { for (i in it.indices) it[i] = input.readInt() }
        12 -> LongArray(input.readInt()).also { for (i in it.indices) it[i] = input.readLong() }
        else -> throw IOException("Unknown NBT tag $type")
    }

    @Suppress("UNCHECKED_CAST")
    private fun writePayload(out: DataOutputStream, type: Int, value: Any) {
        when (type) {
            1 -> out.writeByte((value as Byte).toInt())
            2 -> out.writeShort((value as Short).toInt())
            3 -> out.writeInt(value as Int)
            4 -> out.writeLong(value as Long)
            5 -> out.writeFloat(value as Float)
            6 -> out.writeDouble(value as Double)
            7 -> { val a = value as ByteArray; out.writeInt(a.size); out.write(a) }
            8 -> out.writeUTF(value as String)
            9 -> {
                val list = value as NbtList
                val elementType = if (list.items.isEmpty() && list.elementType == 0) 10 else list.elementType
                out.writeByte(elementType)
                out.writeInt(list.items.size)
                list.items.forEach { writePayload(out, elementType, it) }
            }
            10 -> {
                (value as Map<String, Nbt>).forEach { (k, v) ->
                    out.writeByte(v.type)
                    out.writeUTF(k)
                    writePayload(out, v.type, v.value)
                }
                out.writeByte(0)
            }
            11 -> { val a = value as IntArray; out.writeInt(a.size); a.forEach { out.writeInt(it) } }
            12 -> { val a = value as LongArray; out.writeInt(a.size); a.forEach { out.writeLong(it) } }
            else -> throw IOException("Unknown NBT tag $type")
        }
    }
}
