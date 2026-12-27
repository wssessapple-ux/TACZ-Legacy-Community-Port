package com.tacz.legacy.client.audio

import com.tacz.legacy.client.sound.GunPackAssetLocator
import net.minecraft.util.ResourceLocation
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.SequenceInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.LinkedHashSet
import java.util.Locale
import java.util.zip.ZipFile

internal object TACZAudioProbe {
    private data class LocatedAudioAsset(
        val packFile: File,
        val assetLocation: ResourceLocation,
        val byteSize: Long?,
    )

    private data class ProbeResult(
        val status: TACZAudioProbeStatus,
        val channels: Int? = null,
        val sampleRate: Int? = null,
        val notes: String? = null,
    )

    @JvmStatic
    fun buildManifest(
        packSources: List<File>,
        audioReferences: Map<ResourceLocation, Set<TACZAudioReference>>,
    ): TACZAudioManifest {
        val entries = LinkedHashMap<ResourceLocation, TACZAudioAssetDescriptor>()
        for ((soundId, references) in audioReferences) {
            entries[soundId] = describeSound(packSources, soundId, references)
        }
        return TACZAudioManifest(entries)
    }

    private fun describeSound(
        packSources: List<File>,
        soundId: ResourceLocation,
        references: Set<TACZAudioReference>,
    ): TACZAudioAssetDescriptor {
        val namespaces = collectPackNamespaces(packSources)
        val candidates = candidateAssetLocations(soundId, namespaces)
        val located = candidates.asSequence()
            .mapNotNull { candidate -> locateAsset(packSources, candidate) }
            .firstOrNull()
            ?: locateAssetByFileName(packSources, soundId, namespaces)

        if (located == null) {
            return TACZAudioAssetDescriptor(
                soundId = soundId,
                assetLocation = null,
                sourcePack = null,
                exists = false,
                byteSize = null,
                probeStatus = TACZAudioProbeStatus.MISSING,
                channels = null,
                sampleRate = null,
                references = references.toList(),
                notes = "No pack asset found for ${candidates.joinToString()}",
            )
        }

        val probe = probeAsset(located)
        return TACZAudioAssetDescriptor(
            soundId = soundId,
            assetLocation = located.assetLocation,
            sourcePack = located.packFile.name,
            exists = true,
            byteSize = located.byteSize,
            probeStatus = probe.status,
            channels = probe.channels,
            sampleRate = probe.sampleRate,
            references = references.toList(),
            notes = probe.notes,
        )
    }

    private fun candidateAssetLocations(soundId: ResourceLocation, crossNamespaces: Set<String>): List<ResourceLocation> {
        val candidates = LinkedHashSet<ResourceLocation>()
        val path = soundId.path.trimStart('/')
        // 裸名（未带 `ns:` 前缀）被 ResourceLocation 默认解析成 minecraft namespace，
        // 此时在已加载各枪包 namespace 下兜底查找同名音源，避免第三方包分段音效被误判 MISSING。
        val bareNamespace = soundId.namespace == "minecraft"

        fun add(ns: String, pathCandidate: String) {
            candidates.add(ResourceLocation(ns, pathCandidate.trimStart('/')))
        }

        fun addAcross(rel: String) {
            add(soundId.namespace, rel)
            if (bareNamespace) {
                crossNamespaces.forEach { add(it, rel) }
            }
        }

        when {
            path.lowercase(Locale.ROOT).endsWith(".ogg") -> addAcross(path)
            path.startsWith("tacz_sounds/") || path.startsWith("sounds/") -> addAcross("$path.ogg")
            else -> {
                addAcross("tacz_sounds/$path.ogg")
                addAcross("sounds/$path.ogg")
            }
        }
        return candidates.toList()
    }

    private fun collectPackNamespaces(packSources: List<File>): Set<String> {
        val namespaces = LinkedHashSet<String>()
        for (packSource in packSources) {
            if (!packSource.exists()) continue
            if (packSource.isDirectory) {
                val assetsDir = packSource.toPath().resolve("assets")
                if (Files.isDirectory(assetsDir)) {
                    runCatching {
                        Files.list(assetsDir).use { dirs ->
                            dirs.filter(Files::isDirectory).forEach { namespaces.add(it.fileName.toString()) }
                        }
                    }
                }
            } else if (packSource.isFile && packSource.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                runCatching {
                    ZipFile(packSource).use { zip ->
                        zip.entries().asSequence().forEach { entry ->
                            val parts = entry.name.split("/")
                            if (parts.size >= 3 && parts[0] == "assets") {
                                namespaces.add(parts[1])
                            }
                        }
                    }
                }
            }
        }
        namespaces.remove("minecraft")
        return namespaces
    }

    private fun locateAsset(packSources: List<File>, assetLocation: ResourceLocation): LocatedAudioAsset? {
        val assetPath = "assets/${assetLocation.namespace}/${assetLocation.path}"
        for (packSource in packSources) {
            if (!packSource.exists()) {
                continue
            }
            if (packSource.isDirectory) {
                val path = packSource.toPath().resolve(assetPath)
                if (Files.isRegularFile(path)) {
                    return LocatedAudioAsset(packSource, assetLocation, runCatching { Files.size(path) }.getOrNull())
                }
                continue
            }
            if (!packSource.isFile || !packSource.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                continue
            }
            runCatching {
                ZipFile(packSource).use { zipFile ->
                    val entry = zipFile.getEntry(assetPath) ?: return@use null
                    LocatedAudioAsset(packSource, assetLocation, entry.size.takeIf { it >= 0L })
                }
            }.getOrNull()?.let { located ->
                return located
            }
        }
        return null
    }

    /**
     * 精确路径都未命中时的兜底：按文件名在各枪包 namespace 的 tacz_sounds / sounds 树下递归查找。
     * 动画/脚本引用常使用裸名（如 `aa12_raise`），而音源实际放在 `<枪型>/<名>.ogg` 嵌套子目录，
     * 扁平候选路径无法覆盖，这里按文件名跨目录匹配，减少嵌套布局导致的误判 MISSING。
     */
    private fun locateAssetByFileName(
        packSources: List<File>,
        soundId: ResourceLocation,
        namespaces: Set<String>,
    ): LocatedAudioAsset? {
        val rawName = soundId.path.trimStart('/').substringAfterLast('/')
        val fileName = if (rawName.lowercase(Locale.ROOT).endsWith(".ogg")) rawName else "$rawName.ogg"
        val soundDirs = listOf("tacz_sounds", "sounds")

        for (packSource in packSources) {
            if (!packSource.exists()) {
                continue
            }
            if (packSource.isDirectory) {
                for (ns in namespaces) {
                    for (dir in soundDirs) {
                        val base = packSource.toPath().resolve("assets/$ns/$dir")
                        if (!Files.isDirectory(base)) continue
                        val hit = runCatching {
                            Files.walk(base).use { stream ->
                                stream.filter { Files.isRegularFile(it) && it.fileName.toString() == fileName }
                                    .findFirst().orElse(null)
                            }
                        }.getOrNull() ?: continue
                        val rel = packSource.toPath().relativize(hit).toString().replace('\\', '/')
                        val loc = ResourceLocation(ns, rel.removePrefix("assets/$ns/"))
                        return LocatedAudioAsset(packSource, loc, runCatching { Files.size(hit) }.getOrNull())
                    }
                }
                continue
            }
            if (!packSource.isFile || !packSource.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                continue
            }
            runCatching {
                ZipFile(packSource).use { zip ->
                    val entry = zip.entries().asSequence().firstOrNull { e ->
                        if (e.isDirectory) return@firstOrNull false
                        val entryName = e.name.substringAfterLast('/')
                        entryName == fileName && namespaces.any { ns ->
                            e.name.startsWith("assets/$ns/tacz_sounds/") || e.name.startsWith("assets/$ns/sounds/")
                        }
                    }
                    entry?.let { zipEntry ->
                        LocatedAudioAsset(packSource, zipEntryToLocation(zipEntry.name), zipEntry.size.takeIf { it >= 0L })
                    }
                }
            }.getOrNull()?.let { located ->
                return located
            }
        }
        return null
    }

    private fun zipEntryToLocation(entryName: String): ResourceLocation {
        val parts = entryName.split("/")
        val ns = parts.getOrNull(1) ?: "minecraft"
        val rest = parts.drop(2).joinToString("/")
        return ResourceLocation(ns, rest)
    }

    private fun probeAsset(located: LocatedAudioAsset): ProbeResult {
        return try {
            val stream = GunPackAssetLocator.openResource(listOf(located.packFile), located.assetLocation)
                ?: return ProbeResult(
                    status = TACZAudioProbeStatus.MISSING,
                    notes = "Located metadata but stream could not be opened",
                )
            stream.use(::probeEncoding)
        } catch (error: Exception) {
            ProbeResult(
                status = TACZAudioProbeStatus.IO_ERROR,
                notes = error.message ?: error.javaClass.simpleName,
            )
        }
    }

    /**
     * 编码探测：区分 Ogg Vorbis（可解码）、Opus-in-Ogg、MP3、空文件与损坏/非 Vorbis 头。
     * 直连 OpenAL 后端只解码 Vorbis，其余状态仅用于诊断与门禁分类，不改变播放能力。
     */
    private fun probeEncoding(stream: InputStream): ProbeResult {
        val head = readExactly(stream, 4)
            ?: return ProbeResult(TACZAudioProbeStatus.EMPTY_FILE, notes = "Empty audio file")

        // ID3v2 标签头 / MPEG 帧同步：MP3，非 Ogg 容器。
        if (head[0].toInt() == 73 && head[1].toInt() == 68 && head[2].toInt() == 51) {
            return ProbeResult(TACZAudioProbeStatus.INVALID_MP3, notes = "ID3-tagged MP3 file")
        }
        if (head[0].toInt() == 255 && (head[1].toInt() and 0xE0) == 0xE0) {
            return ProbeResult(TACZAudioProbeStatus.INVALID_MP3, notes = "MPEG audio frame sync (MP3)")
        }

        // 前 4 字节拼回流，供 Ogg 页解析复用。
        val combined = SequenceInputStream(ByteArrayInputStream(head), stream)
        val packet = readFirstOggPacket(combined)
            ?: return ProbeResult(
                status = TACZAudioProbeStatus.INVALID_OGG_CAPTURE,
                notes = "Could not read initial OGG packet",
            )

        // Opus 头包本身长度不足 30，需先于 Vorbis 长度检查判定，避免被误归为 Vorbis 损坏。
        val opusMagic = packet.copyOfRange(0, 8).toString(StandardCharsets.US_ASCII)
        if (opusMagic == "OpusHead") {
            return ProbeResult(
                status = TACZAudioProbeStatus.INVALID_OPUS_IN_OGG,
                notes = "Opus-in-Ogg (engine decodes Vorbis only)",
            )
        }

        if (packet.size < 30) {
            return ProbeResult(
                status = TACZAudioProbeStatus.INVALID_VORBIS_IDENTIFICATION,
                notes = "Identification packet is too short (${packet.size} bytes)",
            )
        }

        val signature = packet.copyOfRange(1, 7).toString(StandardCharsets.US_ASCII)
        if (packet[0].toInt() != 1 || signature != "vorbis") {
            return ProbeResult(
                status = TACZAudioProbeStatus.INVALID_VORBIS_IDENTIFICATION,
                notes = "Missing Vorbis identification header",
            )
        }

        val channels = packet[11].toInt() and 0xFF
        val sampleRate = readLittleEndianInt(packet, 12)
        if (channels <= 0 || sampleRate <= 0) {
            return ProbeResult(
                status = TACZAudioProbeStatus.INVALID_VORBIS_IDENTIFICATION,
                notes = "Invalid channel/sample-rate header",
            )
        }

        return ProbeResult(
            status = TACZAudioProbeStatus.SUPPORTED_OGG_VORBIS,
            channels = channels,
            sampleRate = sampleRate,
        )
    }

    private fun readFirstOggPacket(stream: InputStream): ByteArray? {
        val packet = ByteArrayOutputStream()
        while (true) {
            val header = readExactly(stream, 27) ?: return null
            if (header[0] != 'O'.code.toByte() || header[1] != 'g'.code.toByte() || header[2] != 'g'.code.toByte() || header[3] != 'S'.code.toByte()) {
                return null
            }

            val pageSegments = header[26].toInt() and 0xFF
            val segmentTable = readExactly(stream, pageSegments) ?: return null
            val bodyLength = segmentTable.sumOf { it.toInt() and 0xFF }
            val body = readExactly(stream, bodyLength) ?: return null

            var offset = 0
            for (segmentSizeByte in segmentTable) {
                val segmentSize = segmentSizeByte.toInt() and 0xFF
                packet.write(body, offset, segmentSize)
                offset += segmentSize
                if (segmentSize < 0xFF) {
                    return packet.toByteArray()
                }
            }
        }
    }

    private fun readExactly(stream: InputStream, length: Int): ByteArray? {
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = stream.read(buffer, offset, length - offset)
            if (read < 0) {
                return null
            }
            offset += read
        }
        return buffer
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}