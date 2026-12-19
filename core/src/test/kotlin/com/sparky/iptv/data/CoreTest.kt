package com.sparky.iptv.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Checks of the shared code that run on every build (3.0). */
class CoreTest {
    private fun tmp(name: String) = File.createTempFile("sparky", name).apply { deleteOnExit() }

    @Test
    fun snapshotRoundTrip() {
        val f = tmp(".bin")
        val cats = listOf(Category("1", "US| NEWS"), Category("2", "IN| SPORTS"))
        val chans = (1..5000).map {
            Channel(id = "$it", num = it, name = "Chännel $it ᴴᴰ", logo = if (it % 3 == 0) null else "http://x/$it.png",
                categoryId = "${it % 2 + 1}", epgId = if (it % 5 == 0) null else "epg$it", archiveDays = it % 8)
        }
        Snapshot.writeLive(f, cats, chans)
        val (c2, ch2) = Snapshot.readLive(f)!!
        assertEquals(cats, c2)
        assertEquals(chans, ch2)
    }

    @Test
    fun parsesProviderList() {
        val f = tmp(".json")
        f.writeText("""[{"stream_id":7,"num":"3","name":"US| CNN","stream_icon":"","category_id":"5","epg_channel_id":null,"tv_archive":1,"tv_archive_duration":"7"},
            {"stream_id":"9","num":1,"name":"##### NEWS #####","category_id":"5"}, 42]""")
        val p = Playlist("xtream", "Home", "http://h:80", "u", "p")
        val list = StreamParsers.live(f, XtreamClient(Http.base, p), "ts")
        assertEquals(listOf("9", "7"), list.map { it.id })   // sorted by number
        assertEquals(7, list[1].archiveDays)
        assertTrue(list[0].divider)
    }

    @Test
    fun base64() {
        val b = ByteArray(300) { it.toByte() }
        assertTrue(b.contentEquals(B64.decode(B64.encode(b))))
        assertNull(B64.decode("not base64!"))
    }

    @Test
    fun loginIsStoredThroughTheSecretStore() {
        SecretBox.store = object : SecretStore {
            override fun encrypt(plain: String) = "v1:" + B64.encode(plain.reversed().toByteArray())
            override fun decrypt(stored: String) = String(B64.decode(stored.removePrefix("v1:"))!!).reversed()
        }
        val store = MemoryStore()
        val p = Playlist("xtream", "Home", "http://h:80", "user", "secret")
        Prefs(store).playlist = p
        assertTrue(store.getString("playlist_enc", null)!!.startsWith("v1:"))
        assertNull(store.getString("playlist", null))
        assertEquals(p, Prefs(store).playlist)
    }

    @Test
    fun liveFormatChoice() {
        val prefs = Prefs(MemoryStore())
        prefs.liveFormat = "m3u8"
        assertEquals("m3u8", prefs.effectiveLiveFormat)
        prefs.liveFormatChoice = "ts"
        assertEquals("ts", prefs.effectiveLiveFormat)
    }

    @Test
    fun unknownHostWording() {
        // 3.1.2: the 6 Dec log ("Unable to resolve host … No address associated with hostname").
        val android = java.io.IOException("wrapped",
            java.net.UnknownHostException("Unable to resolve host \"vpn.example.cc\": No address associated with hostname"))
        assertEquals("vpn.example.cc", NetErrors.unknownHost(android))
        assertEquals("vpn.example.cc", NetErrors.unknownHost(java.net.UnknownHostException("vpn.example.cc")))
        assertNull(NetErrors.unknownHost(java.io.IOException("other")))
        assertTrue(NetErrors.describe(android).startsWith("Can't find your provider's server (vpn.example.cc)."))
        assertEquals("Provider didn't respond in time: check your internet connection",
            NetErrors.describe(java.net.SocketTimeoutException("x")))
        assertEquals("HTTP 500", NetErrors.describe(java.io.IOException("HTTP 500")))
    }

    // ---------- 3.2: providers and copying favorites ----------
    @Test
    fun cleansNames() {
        assertEquals("cnn", FavMatch.clean("US: CNN HD"))
        assertEquals("sky sports main event", FavMatch.clean("|UK| Sky Sports Main Event FHD"))
        assertEquals("bbc one", FavMatch.clean("[UK] BBC One 1080p"))
        assertEquals("abc news", FavMatch.clean("US| ABC NEWS"))
        assertEquals("tsn 1", FavMatch.clean("CA - TSN 1 HEVC"))
        assertTrue(FavMatch.quality("ESPN FHD") > FavMatch.quality("ESPN HD"))
        assertTrue(FavMatch.quality("ESPN") > FavMatch.quality("ESPN backup"))
    }

    @Test
    fun matchesFavorites() {
        val src = listOf(
            FavMatch.Item("live:1", "US| CNN HD", "cnn.us"),
            FavMatch.Item("live:2", "UK: BBC One", null),
            FavMatch.Item("live:3", "US| Fox Sports 1 East", null),
            FavMatch.Item("live:4", "US| Nothing Like It", null),
        )
        val dst = listOf(
            FavMatch.Item("live:a", "CNN FHD", "CNN.us"),
            FavMatch.Item("live:b", "CNN HD", "cnn.us"),
            FavMatch.Item("live:c", "|UK| BBC ONE HD", null, "UK"),
            FavMatch.Item("live:c2", "|US| BBC ONE", null, "US"),
            FavMatch.Item("live:d", "US: Fox Sports 1 HD", null),
        )
        val r = FavMatch.match(src, dst).associateBy { it.source }
        assertEquals(FavMatch.How.GUIDE_ID, r["live:1"]!!.how)
        assertEquals("live:a", r["live:1"]!!.target)   // same guide id: the best quality
        assertEquals(FavMatch.How.NAME, r["live:2"]!!.how)
        assertEquals("live:c", r["live:2"]!!.target)   // same name: the same region first
        assertEquals(FavMatch.How.SUGGESTED, r["live:3"]!!.how)
        assertEquals("live:d", r["live:3"]!!.target)
        assertEquals(FavMatch.How.NOT_FOUND, r["live:4"]!!.how)
    }

    @Test
    fun switchesProviders() {
        val dir = java.nio.file.Files.createTempDirectory("prov").toFile()
        val sp = MemoryStore()
        val prefs = Prefs(sp)
        sp.edit().putString("playlist", """{"type":"xtream","name":"Home","url":"http://a.example:80","user":"u","pass":"p"}""")
            .putStringSet("favorites", setOf("live:1")).putString("pos:movie:9", "1,2,3")
            .putString("sub_style", "1,0,1,0,0").putInt("audio_delay_ms", 100).apply()
        File(dir, "snap_live.bin").writeText("A")
        assertTrue(Providers.migrate(prefs, sp))
        assertEquals("a.example", Providers.list(sp).single().name)
        Providers.archiveActive(sp, dir, mapOf("live:1" to FavName("US| CNN", "cnn.us")))
        assertNull(sp.getStringSet("favorites", null))
        assertEquals("1,0,1,0,0", sp.getString("sub_style", null))          // shared keys stay
        assertTrue(!File(dir, "snap_live.bin").exists() && File(dir, "prov_p1/snap_live.bin").exists())
        val a = Providers.archived(sp, "p1")!!
        assertEquals(setOf("live:1"), a.favorites)
        assertEquals("cnn.us", a.names["live:1"]!!.epg)
        assertEquals("1,2,3", a.moviePos["movie:9"])
        Providers.save(sp, Providers.list(sp) + ProviderEntry("p2", "New"))
        Providers.startEmpty(sp, "p2")
        sp.edit().putStringSet("favorites", setOf("live:x")).apply()
        File(dir, "snap_live.bin").writeText("B")
        Providers.archiveActive(sp, dir, emptyMap())
        Providers.activate(sp, dir, "p1")
        prefs.invalidate()
        assertEquals(setOf("live:1"), sp.getStringSet("favorites", null))
        assertEquals(100, sp.getInt("audio_delay_ms", 0))
        assertEquals("u", prefs.playlist!!.user)
        assertEquals("A", File(dir, "snap_live.bin").readText())
        assertEquals("B", File(dir, "prov_p2/snap_live.bin").readText())
        Providers.removeArchived(sp, dir, "p2")
        assertEquals(listOf("p1"), Providers.list(sp).map { it.id })
        assertTrue(!File(dir, "prov_p2").exists())
    }
}
