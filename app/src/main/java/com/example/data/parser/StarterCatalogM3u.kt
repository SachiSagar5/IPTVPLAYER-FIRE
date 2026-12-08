package com.example.data.parser

/**
 * Built-in starter M3U playlist containing legitimate, freely hosted open-license HLS & MP4 streams
 * (Mux, Apple, Google/Blender Open Movies) so first-time users can immediately experience Live TV,
 * Movies, and Series playback before or alongside loading their own M3U URLs.
 */
object StarterCatalogM3u {

    const val STARTER_PLAYLIST_NAME = "Starter Open Streams (Public HLS)"
    const val STARTER_SOURCE_URL = "builtin://open-hls-catalog.m3u"

    val SAMPLE_M3U_CONTENT = """
#EXTM3U
#EXTINF:-1 tvg-id="mux.live.1" tvg-chno="101" tvg-type="live" tvg-rating="4K LIVE" group-title="Featured Live" tvg-desc="24/7 Adaptive HLS live cinema showcase stream with multi-bitrate switching.",StreamFlix Cinema Live 4K
https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8

#EXTINF:-1 tvg-id="apple.live.2" tvg-chno="102" tvg-type="live" tvg-rating="LIVE HD" group-title="Featured Live" tvg-desc="High-framerate live broadcast test feed featuring timecode sync and low-latency HLS.",Global Arena Live HD
https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8

#EXTINF:-1 tvg-id="nasa.live.3" tvg-chno="103" tvg-type="live" tvg-rating="LIVE HD" group-title="News & Science" tvg-desc="Continuous space telemetry and orbital Earth observation broadcast stream.",Orbital Science Network
https://test-streams.mux.dev/pts_shift/master.m3u8

#EXTINF:-1 tvg-id="sports.live.4" tvg-chno="104" tvg-type="live" tvg-rating="4K LIVE" group-title="Sports Arena" tvg-desc="Live stadium action and championship highlights broadcast channel.",Apex Sports Arena 1
https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8

#EXTINF:-1 tvg-id="sports.live.5" tvg-chno="105" tvg-type="live" tvg-rating="LIVE HD" group-title="Sports Arena" tvg-desc="Motorsports telemetry, trackside cams, and live race coverage.",Velocity Motorsport TV
https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8

#EXTINF:-1 tvg-id="kids.live.6" tvg-chno="106" tvg-type="live" tvg-rating="G · KIDS" group-title="Kids & Family" tvg-desc="Family-friendly animated shorts and creative storytelling all day long.",Wonderland Kids Live
https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8

#EXTINF:-1 tvg-id="doc.live.7" tvg-chno="107" tvg-type="live" tvg-rating="LIVE HD" group-title="Documentary" tvg-desc="Wildlife expeditions, ocean depths, and architectural wonders in crisp HD.",Terra Documentary HD
https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8

#EXTINF:-1 tvg-id="movie.tears" tvg-type="movie" tvg-rating="PG-13" group-title="Sci-Fi Movies" tvg-director="Ian Hubert" tvg-cast="Derek de Lint (Old Thom), Sergio Hasselbaink (Barley), Rogier Schippers (Captain), Vanja Rukavina (Thom), Denise Rebergen (Celia), Jody Bhe (40%)" tvg-desc="In a futuristic Amsterdam, a group of warriors and scientists gather to stage a crucial event from the past in a desperate attempt to save the world from destructive robots.",Tears of Steel (2012)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4

#EXTINF:-1 tvg-id="movie.sintel" tvg-type="movie" tvg-rating="PG" group-title="Fantasy Movies" tvg-director="Colin Levy" tvg-cast="Halina Reijn (Sintel), Thom Hoffman (Shaman)" tvg-desc="A lonely young woman named Sintel searches across treacherous frozen peaks for a baby dragon she befriended and named Scales.",Sintel (2010)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4

#EXTINF:-1 tvg-id="movie.bbb" tvg-type="movie" tvg-rating="G" group-title="Kids & Family Movies" tvg-director="Sacha Goedegebure" tvg-cast="Ton Roosendaal (Producer), Jan Morgenstern (Composer), Andreas Goralczyk (Art Director)" tvg-desc="A giant, gentle rabbit awakens to a peaceful spring morning until three mischievous forest rodents push his patience too far.",Big Buck Bunny (2008)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4

#EXTINF:-1 tvg-id="movie.elephants" tvg-type="movie" tvg-rating="PG-13" group-title="Sci-Fi Movies" tvg-director="Bassam Kurdali" tvg-cast="Tygo Gernandt (Proog), Cas Jansen (Emo)" tvg-desc="Two strange characters explore a surreal, cavernous mechanical world where reality bends to the imagination of its eccentric guide.",Elephants Dream (2006)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4

#EXTINF:-1 tvg-id="movie.joyrides" tvg-type="movie" tvg-rating="PG" group-title="Action Movies" tvg-desc="High-speed desert drift runs and precision stunt cinematography captured in crisp widescreen.",For Bigger Blazes (2015)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4

#EXTINF:-1 tvg-id="movie.escapes" tvg-type="movie" tvg-rating="PG" group-title="Action Movies" tvg-desc="An exhilarating cross-country escape through mountain passes and neon-lit highways.",For Bigger Escapes (2016)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4

#EXTINF:-1 tvg-id="movie.horror.1" tvg-type="movie" tvg-rating="18+" group-title="Late Night Horror (18+)" tvg-desc="A midnight anthology exploring eerie abandoned broadcasting towers and phantom frequencies. Protected by Parental Controls.",Phantom Frequency (2023)
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4

#EXTINF:-1 tvg-id="series.neo.1" tvg-type="series" tvg-rating="TV-14" group-title="Sci-Fi Originals" tvg-desc="A rogue systems architect discovers an encrypted signal broadcast from an orbital station presumed lost for twenty years.",Neon Horizon S01E01 - Signal Zero
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4

#EXTINF:-1 tvg-id="series.neo.2" tvg-type="series" tvg-rating="TV-14" group-title="Sci-Fi Originals" tvg-desc="Following the coordinates into the lower sector, the crew uncovers a subterranean archive guarded by autonomous drones.",Neon Horizon S01E02 - Ghost Sector
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4

#EXTINF:-1 tvg-id="series.neo.3" tvg-type="series" tvg-rating="TV-14" group-title="Sci-Fi Originals" tvg-desc="With the blackout timer counting down, alliances fracture aboard the relay tower above Neo-Kyoto.",Neon Horizon S01E03 - Crimson Relay
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4

#EXTINF:-1 tvg-id="series.neo.4" tvg-type="series" tvg-rating="TV-14" group-title="Sci-Fi Originals" tvg-desc="Season two opens six months after the orbital collapse as a new transmission ripples across the globe.",Neon Horizon S02E01 - Afterglow
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4

#EXTINF:-1 tvg-id="series.neo.5" tvg-type="series" tvg-rating="TV-14" group-title="Sci-Fi Originals" tvg-desc="An old adversary returns with the decryption key to the final vault.",Neon Horizon S02E02 - The Vault
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4

#EXTINF:-1 tvg-id="series.chron.1" tvg-type="series" tvg-rating="TV-PG" group-title="Drama Series" tvg-desc="Inside the grand library of Aldermere, a young archivist stumbles upon a ledger predicting modern geopolitical shifts.",The Archive Chronicles S01E01 - The Crimson Folio
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4

#EXTINF:-1 tvg-id="series.chron.2" tvg-type="series" tvg-rating="TV-PG" group-title="Drama Series" tvg-desc="A vanished curator leaves a trail of ciphered bookmarks across three European capitals.",The Archive Chronicles S01E02 - Paper Trail
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4

#EXTINF:-1 tvg-id="series.chron.3" tvg-type="series" tvg-rating="TV-PG" group-title="Drama Series" tvg-desc="The truth behind the founding council threatens to bring down the entire institution.",The Archive Chronicles S01E03 - Burning Pages
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4

#EXTINF:-1 tvg-id="series.kids.1" tvg-type="series" tvg-rating="TV-Y" group-title="Kids & Family" tvg-desc="Follow Bunny and friends as they build the ultimate treetop observatory.",Forest Tales S01E01 - Spring Awakening
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4

#EXTINF:-1 tvg-id="series.kids.2" tvg-type="series" tvg-rating="TV-Y" group-title="Kids & Family" tvg-desc="A sudden storm turns the meadow into an obstacle course of teamwork and laughter.",Forest Tales S01E02 - The Great Acorn Race
https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4
""".trimIndent()
}
