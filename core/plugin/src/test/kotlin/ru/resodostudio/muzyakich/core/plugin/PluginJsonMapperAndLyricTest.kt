package ru.resodostudio.muzyakich.core.plugin

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PluginJsonMapperAndLyricTest {

    @Test
    fun parseSong_normalizesProtocolRelativeArtworkAndUrl() {
        val obj = buildJsonObject {
            put("id", "123")
            put("title", "Test Song")
            put("artist", "Artist")
            put("artwork", "//p1.music.126.net/cover.jpg")
            put("url", "//cdn.example.com/song.mp3")
            put("duration", 180)
        }
        val song = PluginJsonMapper.parseSong(obj, "Netease")
        assertNotNull(song)
        assertEquals("https://p1.music.126.net/cover.jpg", song!!.artworkUri)
        assertEquals("https://cdn.example.com/song.mp3", song.mediaUri)
    }

    @Test
    fun parseAlbumArtistPlaylist_normalizesProtocolRelativeImages() {
        val album = PluginJsonMapper.parseAlbum(
            buildJsonObject {
                put("id", "a1")
                put("title", "Album")
                put("artwork", "//img.example.com/album.jpg")
            },
            "Test",
        )
        assertEquals("https://img.example.com/album.jpg", album?.artwork)

        val artist = PluginJsonMapper.parseArtist(
            buildJsonObject {
                put("id", "ar1")
                put("name", "Singer")
                put("avatar", "//img.example.com/avatar.jpg")
            },
            "Test",
        )
        assertEquals("https://img.example.com/avatar.jpg", artist?.avatar)

        val playlist = PluginJsonMapper.parsePlaylist(
            buildJsonObject {
                put("id", "p1")
                put("title", "Playlist")
                put("artwork", "//img.example.com/playlist.jpg")
            },
            "Test",
        )
        assertEquals("https://img.example.com/playlist.jpg", playlist?.artwork)
    }

    @Test
    fun parseLyricResult_extractsLegacyLrcUrlAndNormalizes() {
        val source = PluginJsonMapper.parseLyricResult(
            """{"lrc":"//cdn.example.com/lyric.lrc","translation":"[00:01.00]你好"}""",
        )
        assertNotNull(source)
        assertEquals("https://cdn.example.com/lyric.lrc", source!!.lrcUrl)
        assertNull(source.rawLrc)
        assertEquals("[00:01.00]你好", source.translation)
    }

    @Test
    fun parseLyricResult_treatsUrlInRawLrcAsRemoteUrl() {
        val source = PluginJsonMapper.parseLyricResult(
            """{"rawLrc":"https://cdn.example.com/song.lrc"}""",
        )
        assertNotNull(source)
        assertEquals("https://cdn.example.com/song.lrc", source!!.lrcUrl)
        assertNull(source.rawLrc)
    }

    @Test
    fun parseLyricResult_parsesPlainStringJsonAndBom() {
        val source = PluginJsonMapper.parseLyricResult(
            """{"rawLrc":"\uFEFF[00:01.00]Hello\r\n[00:05.50]World"}""",
        )
        assertNotNull(source)
        assertEquals(2, source!!.lines.size)
        assertEquals(1000L, source.lines[0].startMs)
        assertEquals("Hello", source.lines[0].original.plainText)
        assertEquals(5500L, source.lines[1].startMs)
        assertEquals("World", source.lines[1].original.plainText)

        val plainString = PluginJsonMapper.parseLyricResult(""""[00:02.00]Direct LRC"""")
        assertNotNull(plainString)
        assertEquals(1, plainString!!.lines.size)
        assertEquals("Direct LRC", plainString.lines[0].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesKuwoSecondsTimestamps() {
        val lrc = """
            [ti:Test]
            [14.2]第一句歌词
            [125.60]第二句歌词
            [0]片头
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(3, lines.size)
        assertEquals(0L, lines[0].startMs)
        assertEquals("片头", lines[0].original.plainText)
        assertEquals(14200L, lines[1].startMs)
        assertEquals("第一句歌词", lines[1].original.plainText)
        assertEquals(125600L, lines[2].startMs)
        assertEquals("第二句歌词", lines[2].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesHoursFormatAndFullWidthBrackets() {
        val lrc = """
            ［01：02：03．45］Long song line
            ［00：05．20］Short line
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(2, lines.size)
        assertEquals(5200L, lines[0].startMs)
        assertEquals("Short line", lines[0].original.plainText)
        // 1 hr = 3600s, 2 min = 120s, 3.45s = 3450ms -> 3723450ms
        assertEquals(3723450L, lines[1].startMs)
        assertEquals("Long song line", lines[1].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesEnhancedLrcWordTags() {
        val lrc = "[00:01.00]<00:01.00>你<00:01.50>好<00:02.00>世<00:02.50>界"
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(1000L, lines[0].startMs)
        assertEquals("你好世界", lines[0].original.plainText)
        val segs = lines[0].original.segments
        assertNotNull(segs)
        assertEquals(4, segs!!.size)
        assertEquals("你", segs[0].text)
        assertEquals(1000L, segs[0].startMs)
        assertEquals(1500L, segs[0].endMs)
        assertEquals("界", segs[3].text)
        assertEquals(2500L, segs[3].startMs)
    }

    @Test
    fun parseLyricResult_parsesVerbatimParenthesisTags() {
        val lrc = "[1000,2000](1000,500,0)你(1500,500,0)好"
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(1000L, lines[0].startMs)
        assertEquals("你好", lines[0].original.plainText)
        val segs = lines[0].original.segments
        assertNotNull(segs)
        assertEquals(2, segs!!.size)
        assertEquals("你", segs[0].text)
        assertEquals(1000L, segs[0].startMs)
        assertEquals(1500L, segs[0].endMs)
    }

    @Test
    fun parseLyricResult_decodesHtmlEntitiesAndFiltersMetadata() {
        val lrc = """
            [ti:Song &amp; Title]
            [ar:Artist &gt; One]
            [t_time:(04:15)]
            [00:02.00]Rock &amp; Roll &#39;N&#39; &quot;Fun&quot;
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(2000L, lines[0].startMs)
        assertEquals("Rock & Roll 'N' \"Fun\"", lines[0].original.plainText)
    }

    @Test
    fun parseLyricResult_pairsInterleavedTranslations() {
        val lrc = """
            [00:10.00]Hello World
            [00:10.00]你好世界
            [00:15.00]How are you
            [00:15.00]你好吗
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":${PluginJsonMapper.json.encodeToString(kotlinx.serialization.serializer(), lrc)}}""")
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(2, lines.size)
        assertEquals(10000L, lines[0].startMs)
        assertEquals("Hello World", lines[0].original.plainText)
        assertEquals("你好世界", lines[0].translation?.plainText)
        assertEquals(15000L, lines[1].startMs)
        assertEquals("How are you", lines[1].original.plainText)
        assertEquals("你好吗", lines[1].translation?.plainText)
    }

    @Test
    fun parseLyricResult_parsesKuwoDataLrclistFormat() {
        val json = """
            {
              "data": {
                "lrclist": [
                  { "time": "14.2", "lineLyric": "Kuwo Line 1" },
                  { "time": "28.5", "lineLyric": "Kuwo Line 2" }
                ]
              }
            }
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult(json)
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(2, lines.size)
        assertEquals(14200L, lines[0].startMs)
        assertEquals("Kuwo Line 1", lines[0].original.plainText)
        assertEquals(28500L, lines[1].startMs)
        assertEquals("Kuwo Line 2", lines[1].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesNeteaseRawLrcObjectFormat() {
        val json = """
            {
              "lrc": {
                "lyric": "[00:01.00]Original Line"
              },
              "tlyric": {
                "lyric": "[00:01.00]Translated Line"
              }
            }
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult(json)
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(1000L, lines[0].startMs)
        assertEquals("Original Line", lines[0].original.plainText)
        assertEquals("Translated Line", lines[0].translation?.plainText)
    }

    @Test
    fun parseLyricResult_parsesDirectNonJsonStringLrc() {
        val nonJson = "[00:03.50]Direct Non-JSON Lyric Line"
        val source = PluginJsonMapper.parseLyricResult(nonJson)
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(3500L, lines[0].startMs)
        assertEquals("Direct Non-JSON Lyric Line", lines[0].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesBase64EncodedLrc() {
        val rawLrc = "[00:04.00]Base64 Lyric Content"
        val base64 = Base64.getEncoder().encodeToString(rawLrc.toByteArray())
        val source = PluginJsonMapper.parseLyricResult(base64)
        assertNotNull(source)
        val lines = source!!.lines
        assertEquals(1, lines.size)
        assertEquals(4000L, lines[0].startMs)
        assertEquals("Base64 Lyric Content", lines[0].original.plainText)
    }

    @Test
    fun parseLyricResult_parsesStructuredLinesWithTopLevelTranslation() {
        val json = """
            {
              "rawLrc": "[00:01.00]你好",
              "translation": "[00:01.00]Hello",
              "lines": [
                {
                  "start": 1000,
                  "end": 3000,
                  "original": [
                    {"start": 1000, "end": 2000, "text": "你"},
                    {"start": 2000, "end": 3000, "text": "好"}
                  ]
                }
              ]
            }
        """.trimIndent()
        val source = PluginJsonMapper.parseLyricResult(json)
        assertNotNull(source)
        assertEquals(1, source!!.lines.size)
        assertEquals("你好", source.lines[0].original.plainText)
        assertEquals("Hello", source.lines[0].translation?.plainText)
        assertTrue(source.lines[0].original.segments?.size == 2)
    }

    @Test
    fun parseLyricResult_handlesPlainUntimedLyrics() {
        val source = PluginJsonMapper.parseLyricResult("""{"rawLrc":"Line one\nLine two"}""")
        assertNotNull(source)
        assertEquals(2, source!!.lines.size)
        assertEquals("Line one", source.lines[0].original.plainText)
        assertEquals(-1L, source.lines[0].startMs)
        assertEquals("Line two", source.lines[1].original.plainText)
        assertEquals(-1L, source.lines[1].startMs)
    }

    @Test
    fun parseLyricResult_handlesNull() {
        assertNull(PluginJsonMapper.parseLyricResult("null"))
        assertNull(PluginJsonMapper.parseLyricResult("   "))
    }
}
