# Android TV status / Статус Android TV

## Русский

### Цель

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- оригинальный SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- локально подписанный SHA-256: `714051852fd8c32a3061bd159c70caffc2833300e54130c802ada19ad85621a5`
- оригинальная подпись: `e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9`
- локальная подпись: `ad42b0b99bdcd7d14cc58d48372e8d884434ecff933c3583d7ed3a4220ed8678`
- ABI: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

### Найденный механизм

В TV DEX найден класс playlist `Lyb;`, чья `toString()` содержит `AdvertItemPlaylist`, `preroll`, `midrolls(pp)`, `midrolls(wt)` и `postroll`. Мобильный selector fingerprint в TV-сборке дал ноль совпадений.

TV-специфичный fingerprint нашёл ровно одну ветку: `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;`. В ней ненулевой playlist ведёт к созданию рекламного scheduler `Lp6g;`, а нулевой — к пустой реализации `Lce4;`. Патч вставляет обнуление регистра playlist непосредственно перед этой проверкой. Автоматический патчер отказывается работать при нуле или нескольких совпадениях.

### Сборка

Локально выполнено:

- `./gradlew.bat test jar --no-daemon` — **PASS**;
- probe оригинального TV APK: `Playlists: 1`, `Video selectors: 0`, `TV ad schedule branches: 1` — **PASS**;
- Morphe patch: изменён ровно один класс `Ljl` — **PASS**;
- подпись и выравнивание APK Build Tools 35.0.0 — **PASS**;
- compare original/patched: package, version, versionCode и ABI сохранены; DEX fingerprint сохранился с изменением позиции после вставки — **PASS**.

### Установка и незавершённые проверки

Файл `artifacts/RUTUBE-31.22.0-TV-general-local.apk` создаётся локально и намеренно исключён из Git. На временном Android TV 36 x86_64 эмуляторе установка оригинала и патча прошла, `MainActivity` запустилась в обеих сборках, `FATAL EXCEPTION` приложения после запуска не найден. Подключённого TV-устройства сейчас нет, поэтому **NOT TESTED** остаются авторизация, воспроизведение коротких/длинных видео, перемотка, качество, полноэкранный режим, рекламные паузы, потеря сети и 60-минутный прогон.

## English

### Target

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- original SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- locally signed SHA-256: `714051852fd8c32a3061bd159c70caffc2833300e54130c802ada19ad85621a5`
- original certificate: `e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9`
- local certificate: `ad42b0b99bdcd7d14cc58d48372e8d884434ecff933c3583d7ed3a4220ed8678`
- ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

### Identified mechanism

The TV DEX contains playlist class `Lyb;`; its `toString()` carries `AdvertItemPlaylist`, `preroll`, `midrolls(pp)`, `midrolls(wt)` and `postroll`. The mobile selector fingerprint produced zero matches in the TV build.

A TV-specific fingerprint found exactly one branch in `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;`. A non-null playlist constructs the ad scheduler `Lp6g;`, while the null branch selects the empty implementation `Lce4;`. The patch clears the playlist register immediately before that check and refuses zero or ambiguous matches.

### Build

Executed locally:

- `./gradlew.bat test jar --no-daemon` — **PASS**;
- original TV probe: `Playlists: 1`, `Video selectors: 0`, `TV ad schedule branches: 1` — **PASS**;
- Morphe patch: exactly one class (`Ljl`) changed — **PASS**;
- APK signing and alignment with Build Tools 35.0.0 — **PASS**;
- original/patched compare: package, version, versionCode and ABIs preserved; the fingerprint remains unique after the inserted instruction — **PASS**.

### Installation and pending validation

`artifacts/RUTUBE-31.22.0-TV-general-local.apk` is generated locally and deliberately excluded from Git. On a temporary Android TV 36 x86_64 emulator, both the original and patched APKs installed successfully, `MainActivity` launched in both builds, and no app `FATAL EXCEPTION` was found after launch. No TV device is connected now, so login, playback, seeking, quality, fullscreen, ad pauses, offline behavior and the 60-minute run remain **NOT TESTED**.
