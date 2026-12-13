# Android TV status / Статус Android TV

## Русский

### Цель

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- оригинальный SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- локально подписанный SHA-256 (расширенный v3): `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56`
- оригинальная подпись: `e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9`
- локальная подпись: `ad42b0b99bdcd7d14cc58d48372e8d884434ecff933c3583d7ed3a4220ed8678`
- ABI: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

### Найденный механизм

В TV DEX найден класс playlist `Lyb;`, чья `toString()` содержит `AdvertItemPlaylist`, `preroll`, `midrolls(pp)`, `midrolls(wt)` и `postroll`. Мобильный selector fingerprint в TV-сборке дал ноль совпадений.

TV-специфичный fingerprint нашёл ровно одну ветку: `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;`. В ней ненулевой playlist ведёт к созданию рекламного scheduler `Lp6g;`, а нулевой — к пустой реализации `Lce4;`. Патч вставляет обнуление регистра playlist непосредственно перед этой проверкой. Автоматический патчер отказывается работать при нуле или нескольких совпадениях.

Расширенный профиль также находит ровно один feed-ad adapter
(`Lru/rutube/rutubecore/ui/adapter/feed/ads/a;->c(Le51;)V`) и ровно один
banner-rule wrapper (`Ly11;->b(Ljava/lang/String;Lfy2;)Ljava/lang/Object;`).
Первый завершается до создания баннерного view, второй возвращает пустой
результат до сетевого вызова правил. Отдельной recommendation-ветки в TV DEX
не найдено (`0` совпадений).

### Сборка

Локально выполнено:

- `./gradlew.bat test jar --no-daemon` — **PASS**;
- probe оригинального TV APK: `Playlists: 1`, `Video selectors: 0`, `TV ad schedule branches: 1` — **PASS**;
- Morphe patch: изменены `Ljl`, feed adapter и banner-rule wrapper — **PASS**;
- подпись и выравнивание APK Build Tools 35.0.0 — **PASS**;
- compare original/patched: package, version, versionCode и ABI сохранены; DEX fingerprints остаются однозначными — **PASS**;
- финальный APK `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk`, SHA-256 `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56` — **PASS**;
- вариант с `--ad-id` `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-no-ad-id-v3.apk`, SHA-256 `193ab35623f096d4916cb06b7900f7c60ecf06e4aeb8e6acdaa8cf683bf01a54` — **PASS**.

### Установка и незавершённые проверки

Файл `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk` создаётся локально и намеренно исключён из Git. На физическом TV `MiTV-MOSR1` по ADB удалена установленная версия `31.11.0.TV-general`, установлен `31.22.0.TV-general`, `MainActivity` выведена на передний план; после запуска `FATAL EXCEPTION` приложения не найден — **PASS**. **NOT TESTED** остаются авторизация, воспроизведение коротких/длинных видео, перемотка, качество, полноэкранный режим, рекламные паузы, потеря сети и 60-минутный прогон.

## English

### Target

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- original SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- locally signed SHA-256 (expanded v3): `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56`
- original certificate: `e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9`
- local certificate: `ad42b0b99bdcd7d14cc58d48372e8d884434ecff933c3583d7ed3a4220ed8678`
- ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

### Identified mechanism

The TV DEX contains playlist class `Lyb;`; its `toString()` carries `AdvertItemPlaylist`, `preroll`, `midrolls(pp)`, `midrolls(wt)` and `postroll`. The mobile selector fingerprint produced zero matches in the TV build.

A TV-specific fingerprint found exactly one branch in `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;`. A non-null playlist constructs the ad scheduler `Lp6g;`, while the null branch selects the empty implementation `Lce4;`. The patch clears the playlist register immediately before that check and refuses zero or ambiguous matches.

The expanded profile also finds exactly one feed-ad adapter
(`Lru/rutube/rutubecore/ui/adapter/feed/ads/a;->c(Le51;)V`) and exactly one
banner-rule wrapper (`Ly11;->b(Ljava/lang/String;Lfy2;)Ljava/lang/Object;`).
The former returns before creating the banner view; the latter returns an empty
result before the network rule call. No separate recommendation branch was
found in the TV DEX (`0` matches).

### Build

Executed locally:

- `./gradlew.bat test jar --no-daemon` — **PASS**;
- original TV probe: `Playlists: 1`, `Video selectors: 0`, `TV ad schedule branches: 1` — **PASS**;
- Morphe patch: `Ljl`, the feed adapter and the banner-rule wrapper changed — **PASS**;
- APK signing and alignment with Build Tools 35.0.0 — **PASS**;
- original/patched compare: package, version, versionCode and ABIs preserved; fingerprints remain unique — **PASS**;
- final APK `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk`, SHA-256 `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56` — **PASS**;
- `--ad-id` variant `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-no-ad-id-v3.apk`, SHA-256 `193ab35623f096d4916cb06b7900f7c60ecf06e4aeb8e6acdaa8cf683bf01a54` — **PASS**.

### Installation and pending validation

`artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk` is generated locally
and deliberately excluded from Git. On a physical `MiTV-MOSR1` over ADB, the
installed `31.11.0.TV-general` package was removed,
`31.22.0.TV-general` was installed, and `MainActivity` came to the foreground;
no app `FATAL EXCEPTION` was found after launch — **PASS**. Login, playback,
seeking, quality, fullscreen, ad pauses, offline behavior and the 60-minute run
remain **NOT TESTED**.
