# RiPlay

<div align="center">
  <img src="./assets/design/latest/app_icon.svg" width="120" height="120" alt="RiPlay Icon"/>
  <h2>RiPlay</h2>
  
<img src="./download-card.svg" />
<br>
<img src="./chart.svg" />

</div>

---

## 🎵 About RiPlay

RiPlay is a powerful, open-source music player designed for music lovers who want complete control over their listening experience. With support for both online and offline content, extensive customization options, and a beautiful interface, RiPlay transforms how you interact with your music collection.

---

## ⚠️ Important Notice

**RiPlay respects your privacy and operates transparently:**
- 🛡️ **No data collection** – Your data stays on your device
<!-- - 🚫 **No download or caching online content** -->
- 🛡️ **For playing online content** – it uses the YouTube Player library as a wrapper around the official [IFrame Player API](https://developers.google.com/youtube/iframe_api_reference) inside a WebView. The WebView is configured with the required HTTP Referer header (using the app's registered application ID) to comply with YouTube API Services requirements.

---

## ✨ Key Features

### 🎧 Music Experience
- Play songs, videos, artists, albums, playlists, and podcasts
- Smart queues (audio/video mixed)
- Listening statistics
- Lyrics support: fetch, display, edit, translate
- Listener level ranking with personal monthly and annual badge
- Blacklist, can ignore artist, album, Song, Playlist, Device folder
- Rewind, your year in music
- Last.fm scrobble integration
- ListenBrainz scrobble integration, also support custom server
- Crossfade (crossfade between songs)
- Cast to another Android device / TV via [RiTune](https://github.com/fast4x/RiTune)
- Cast to UPNP/DLNA compatible devices
- Streaming server, serve your music to any device
- Group session: shared queue on local network with a temporary code/link for guests (web page, no account; propose songs, vote, collaborative skip, host approval)
- Music Assistant Bridge (ONLY FOSS VERSION), serve your music to Music Assistant. Require community [Music Assistant Provider](https://github.com/fast4x/riplay-music-assistant) for RiPlay, install from MA Marketplace 
- ZoundHub, make AI generated music visible

### ⏰ Smart Features
- Sleep timer, stop music when you go to sleep
- Alarm, wake up with your music: schedule a song or a playlist to play at a specific time
- Voice control, control music with voice commands
- Visualizer (microphone permission required)
- Self-closing app scheduling
- Fast Share (direct sharing with installed apps)
- Android Auto support
- Android TV support
- Widget support 

### 🎨 Customization
- Themes
- Audio controls: volume, speed, pitch, normalization, skip silence, bassboost, gapless playback, crossfade


### 🌐 Multilingual Support
- Available in 50+ languages
- Contributions welcome

---

## 🌍 Languages & Translators

**European Languages**  
- **English:** Alejandro Moctezuma, twistios, Smk90, CanIn, koliwan, Glich440, fast4x  
- **Italian:** 32Dexter, Fabio Iotti, agefcgo, CiccioDerole, fast4x  
- **German:** twistqj, nitro4542, twistios, materialred, OlimitLolli, Lolozweipunktnull, Seryoga1984, Conk, siggi1984  
- **French:** Mickael81, esophagusdecency, NEVARLeVrai  
- **Spanish:** MS-PC, Alejandro Moctezuma, Juan Ignacio Tejera, iOSStarWorld, Corotyest, DanielSevillano, Fabian Urra  
- **Portuguese:** Juan Ignacio Tejera, ManuelCoimbra, NEVARLeVrai  
- **Portuguese (Brazilian):** vs-machado, luxdev01, VitoriaLima1802, xSyntheticWave, RegularWater, NEVARLeVrai  
- **Russian:** Michael Müller, HighMode, koliwan, Nebula-Mechanica, Alnoer, kptmx, Crayz310, Vladimir, siggi1984  
- **Ukrainian:** Avin, Michael Müller, NiXT0y, Crayz310  
- **Polish:** Krzysztof, severitysingular, Zduniusz, AntoniNowak, roklc, Adam Kop  
- **Dutch:** BabyBenefactor  
- **Swedish:** sebbe.ekman, Dženan  
- **Norwegian:** Xyrcon  
- **Danish:** cultcats  
- **Finnish:** Smk90, rikalaj  
- **Czech:** ikanakova, JZITNIK-github  
- **Hungarian:**  Mihály Gábor, Zan1456, Ndvok  
- **Romanian:** OrangeZXZ  
- **Greek:** Marinkas  
- **Turkish:** LeonDayi, OpenSoftware-World, abfreeman, 2010furs, Muha Aliss  
- **Catalan:** Adrià Martínez, Aniol, EMC_Translator  
- **Basque:** iazkue  
- **Galician:** zordor, ninjum  
- **Serbian (Cyrillic/Latin):** IvanMaksimovic77  

**Asian Languages**  
- **Chinese Simplified:** benhaotang, SharkChan0622  
- **Chinese Traditional:** YeeTW, SharkChan0622  
- **Japanese:** maboroshin, Mid_Vur_Shaan  
- **Korean:** ZeroZero00, TsyQax  
- **Vietnamese:** teaminh  
- **Hindi:** NikunjKhangwal, Sharunkumar, Th3-C0der  
- **Bangla:** Ann Naser Nabil  
- **Tamil:** Vignesh-p-s  
- **Telugu:** SureshTimma  
- **Malayalam:** chayotic, XDreamist  
- **Sinhala:** VINULA2007  
- **Odia:** redpanda9348, Get100percent  
- **Filipino:** Clyde-Timonera  
- **Indonesian:** luthfialfarabi, teddysulaimanGL, Fausta Ahmad  

**Middle Eastern & African Languages**  
- **Arabic:** ABS zarzis, Ahmad Al Juwaisri  
- **Hebrew:** opcitgv, TheCreeperDuck  
- **Persian:** CUMOON  
- **Afrikaans:** HelloZebra1133  

**Other Languages**  
- **Azerbaijani:** Nizami Səmidov, Notesuree  
- **Bashkir:**  Mihály Gábor, Shilave malay
- **Esperanto:** kefiiris  
- **Estonian:** beez276  
- **Interlingua:** softinterlingua  

---

## 📲 Installation
**What version to use?**
- Full, all features
- Foss, as Full but without check update

<div align="center">
  <table border="0" cellspacing="0" cellpadding="0">
    <tr>
      <td>
        <a href="https://github.com/fast4x/RiPlay/releases/latest" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/getItGithub.png" alt="Download from GitHub" height="80">
        </a>
      </td>
      <td>
        <a href="https://f-droid.org/packages/it.fast4x.riplay" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/getItf-droid.png" alt="Download from F-Droid" height="80">
        </a>
      </td>
      <td>
        <a href="https://apt.izzysoft.de/fdroid/index/apk/it.fast4x.riplay" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/getItIzzyOnDroid.png" alt="Download from IzzyOnDroid" height="80">
        </a>
      </td>
      <td>
        <a href="https://accrescent.app/app/it.fast4x.riplay" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/getItAccrescent.png" alt="Download from Accrescent" height="80">
        </a>
      </td>
      <td>
        <a href="https://www.openapk.net/riplay/it.fast4x.riplay/" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/getItOpenapk.png" alt="Download from OpenAPK" height="80">
        </a>
      </td>
    </tr>
    <tr>
      <td>
        <a href="https://rookieenough.github.io/Orion-Data/app/?id=riplay" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/orion-badge.png" alt="Download from Orion Store" height="45">
        </a>
      </td>
       <td>
        <a href="https://www.opensourceplaystore.com/app/riplay/" target="_blank" rel="noopener noreferrer">
          <img src="./assets/images/opensourceplaystore.png" alt="Download from Opensource Play Store" height="80">
        </a>
      </td>
    </tr>
  </table>
</div>

---

## 📲 Installation on PC
**How to?**
- Simple download from the [latest release](https://github.com/fast4x/RiPlay/releases/latest)


## ❓ Need Help?

- 📖 [Wiki & FAQs](https://github.com/fast4x/RiPlay/wiki/FAQs)  
- 💬 [Telegram Group](https://t.me/riplay_app)  
- 🌐 [Reddit Community](https://www.reddit.com/r/RiMusicApp/)

---

## 🤝 Contributing

- Pull requests welcome under GPL3.0 license  
- Develop new features or fix bugs  
- Translate or improve translations via [Crowdin](https://crowdin.com/project/rimusic/invite?h=f9d75909a48e4b58089a1577ba88651e2929565)

---

## 🙏 Acknowledgments

RiPlay wouldn't be possible without the amazing work of these projects and contributors:

- [RiMusic](https://github.com/fast4x/RiMusic) – Me & contributors  
- [ViMusic](https://github.com/vfsfitvnm/ViMusic) – foundation  
- [Android YouTube Player](https://github.com/PierfrancescoSoffritti/android-youtube-player) – YouTube Iframe Player API wrapper  
- [Ionicons](https://github.com/ionic-team/ionicons) – icons  
- [FlatIcon.com](https://www.flaticon.com/) – icons & stickers  
- [Translator](https://github.com/rebelonion/translator) – Translate library for Kotlin/JVM and Java 
- [KuGou](https://www.kugou.com), [LrcLib](https://lrclib.net), [SimpMusic Lyrics](https://simpmusic.org) – Lyrics providers
- [HypnoticCanvas](https://mikepenz.github.io/HypnoticCanvas/) – shaders for Compose  
- [AudioTag.info](https://audiotag.info) – music recognition API
- [WSABuilds](https://github.com/MustardChef/WSABuilds) - Run Windows Subsystem For Android on your Windows 10 and Windows 11 PC using prebuilt binaries.
- [Waydroid](https://github.com/waydroid/waydroid) - A container-based approach to boot a full Android system on a regular GNU/Linux system like Ubuntu.
- [MusicBrainz](https://musicbrainz.org/) - MusicBrainz is an open music encyclopedia that collects music metadata and makes it available to the public.
- [ListenBrainz](https://listenbrainz.org/) - ListenBrainz keeps track of music you listen to and provides you with insights into your listening habits.
- [ZoundHub](https://github.com/xoundbyte/zoundhub) - We bring together signals associated with AI-generated music so you can make informed choices about the music you support.

---

<div align="center">
 <i> Made with ❤️ by <a href="https://github.com/fast4x">Fast4x</a> </i>
</div>
