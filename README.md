# RUTUBE AdFree Patcher

Локальный экспериментальный патчер Morphe для официального Android-приложения RUTUBE. Проект предназначен для личного использования и не распространяет оригинальные или модифицированные APK.

> **Статус / Status:** mobile and Android TV patch sources are available, and both local APK builds are reproducible. TV launch/playback still require device or TV-emulator validation.

## Русский

### Что есть в репозитории

- исходный код патчей Morphe и CLI;
- проверка package ID, versionName, versionCode, SHA-256, подписи и ABI;
- локальная сборка `.mpp`, подпись APK и compatibility-check;
- отчёт reverse engineering и журнал фактически выполненных проверок;
- отдельный Android TV fingerprint, локально подписанный TV APK и его паспорт.

Оригинальные APK, модифицированные APK, ключи подписи, декомпиляции и временные файлы намеренно исключены через `.gitignore`.

### Поддерживаемая мобильная цель

`ru.rutube.app` · `31.22.0-rustore` · versionCode `312200002`.

Патч отключает клиентское расписание pre/mid/post-roll, загрузку banner rules,
рендеринг HTML/native/feed-баннеров и рекламные элементы рекомендаций, если для
каждой точки найден однозначный fingerprint. Опциональный флаг `--ad-id`
удаляет разрешения рекламного идентификатора. VAST/Media3-код остаётся в APK,
а серверные SSAI-вставки и фактическое отсутствие рекламы на конкретном ролике
требуют отдельной проверки. DRM, платный контент, подписки и серверная
авторизация не изменяются.

### Сборка

Нужны JDK 21, Node.js 22+, Android SDK Build Tools 35.0.0 и [Morphe Desktop 2.7.0](https://github.com/MorpheApp/morphe-desktop/releases/tag/v2.7.0). Сохраните JAR Morphe в `tools/morphe.jar` (SHA-256: `7d6a28a58bd772f80646f6c4aa3bf5fae7836ded0702705750a5bd5d6144b583`).

```powershell
./scripts/build.ps1
node --test tests/cli.test.mjs
```

Linux:

```sh
sh ./scripts/build.sh
node --test tests/cli.test.mjs
```

Результат сборки: `build/libs/rutube-adfree-0.1.0.mpp`.

### Локальный патч и установка

1. Получите официальный APK из [RuStore](https://www.rustore.ru/catalog/app/ru.rutube.app) и положите его в `inputs/`, либо запустите `node scripts/download-rustore.mjs`.
2. Проверьте APK: `node cli.mjs check inputs/rustore-1.apk`.
3. Создайте собственный ключ и задайте `RUTUBE_KEYSTORE`, `RUTUBE_STORE_PASS` и при необходимости `RUTUBE_KEY_PASS`; пример команды есть в `scripts/sign.ps1`.
4. Соберите APK:

   ```powershell
   node cli.mjs patch inputs/rustore-1.apk artifacts/rutube-local.apk
   node cli.mjs patch inputs/rustore-1.apk artifacts/rutube-local-no-ad-id.apk --ad-id
   ```

5. Установите на отдельное устройство/эмулятор: `adb install artifacts/rutube-local.apk`. Для варианта с отключённым рекламным ID добавьте `--ad-id` к команде патчинга. Для перехода с официальной подписи требуется удалить официальное приложение; собственный ключ нужно сохранить для обновлений.

### Android TV

Цель: `ru.rutube.app` · `31.22.0.TV-general` · versionCode `412200002`. Для TV
найдены fingerprints ветки `Ljl->c(...)`, banner-rule wrapper и feed-ad adapter;
они отключают video scheduler, получение правил и отображение HTML/native
баннеров. Локальные варианты: `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk`
и `artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-no-ad-id-v3.apk`
(артефакты исключены из Git). Подробности и SHA-256 находятся в
[reports/tv-status.md](reports/tv-status.md) и [reports/tv-ad-surfaces.md](reports/tv-ad-surfaces.md).
Полная инструкция самостоятельной установки через ADB: [INSTALL_TV.md](INSTALL_TV.md).

Установка на TV выполняется тем же способом через `adb install`, но официальную версию с другой подписью нужно удалить. Если устройство использует split APK, сначала нужен отдельный паспорт набора split-файлов.

### Проверки и ограничения

Сводка фактически выполненных тестов находится в [reports/verification.md](reports/verification.md), технический разбор — в [reports/reverse-engineering.md](reports/reverse-engineering.md). Полный 60-минутный прогон и подтверждение отсутствия рекламы на серверных потоках имеют статус **NOT TESTED**. Запуск и воспроизведение TV APK на Android TV пока имеют статус **NOT TESTED**.

## English

### Repository contents

- Morphe patch source and CLI;
- checks for package ID, versionName, versionCode, SHA-256, signing certificate and ABIs;
- reproducible local `.mpp` build, APK signing and compatibility checks;
- reverse-engineering report and a factual verification log;
- Android TV target metadata, the TV-specific fingerprint and the local build status.

Original APKs, modified APKs, signing keys, decompilations and temporary files are deliberately excluded by `.gitignore`.

### Supported mobile target

`ru.rutube.app` · `31.22.0-rustore` · versionCode `312200002`.

The patch disables the client-side pre/mid/post-roll schedule, banner-rule
fetching, HTML/native/feed banner rendering and recommendation ad branches when
an unambiguous fingerprint is found. The optional `--ad-id` flag removes
advertising-ID permissions. VAST/Media3 code remains packaged; SSAI and actual
ad absence on a given stream require runtime validation. DRM, paid content,
subscriptions and server authorization are not modified.

### Build

Requirements: JDK 21, Node.js 22+, Android SDK Build Tools 35.0.0 and [Morphe Desktop 2.7.0](https://github.com/MorpheApp/morphe-desktop/releases/tag/v2.7.0). Put the Morphe JAR at `tools/morphe.jar` (SHA-256: `7d6a28a58bd772f80646f6c4aa3bf5fae7836ded0702705750a5bd5d6144b583`).

```powershell
./scripts/build.ps1
node --test tests/cli.test.mjs
```

On Linux:

```sh
sh ./scripts/build.sh
node --test tests/cli.test.mjs
```

Build output: `build/libs/rutube-adfree-0.1.0.mpp`.

### Local patching and installation

1. Obtain the official APK from [RuStore](https://www.rustore.ru/catalog/app/ru.rutube.app) and place it in `inputs/`, or run `node scripts/download-rustore.mjs`.
2. Verify it with `node cli.mjs check inputs/rustore-1.apk`.
3. Create your own signing key and set `RUTUBE_KEYSTORE`, `RUTUBE_STORE_PASS` and, if needed, `RUTUBE_KEY_PASS`; see `scripts/sign.ps1` for an example.
4. Patch it with `node cli.mjs patch inputs/rustore-1.apk artifacts/rutube-local.apk` (add `--ad-id` for the optional advertising-ID patch).
5. Install on a separate device/emulator using `adb install artifacts/rutube-local.apk`. Switching from the official signature requires uninstalling the official app; keep your private key for future updates.

### Android TV

Target: `ru.rutube.app` · `31.22.0.TV-general` · versionCode `412200002`. The
TV bundle includes the unique `Ljl->c(...)` video-scheduler fingerprint plus
banner-rule/feed-ad surface fingerprints. The locally signed APKs are
`artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk` and the optional
`...-no-ad-id-v3.apk` (artifacts are excluded from Git). See
[reports/tv-status.md](reports/tv-status.md) and
[reports/tv-ad-surfaces.md](reports/tv-ad-surfaces.md). Full ADB installation
steps are in [INSTALL_TV.md](INSTALL_TV.md).

### Verification and limitations

See [reports/verification.md](reports/verification.md) for executed tests and [reports/reverse-engineering.md](reports/reverse-engineering.md) for the analysis. The 60-minute run and server-side ad absence are **NOT TESTED**. TV launch and playback on a real Android TV device/emulator are also **NOT TESTED**.

## License and responsible use

The patch source is GPL-3.0-or-later. Use only APKs obtained lawfully for personal testing. Do not redistribute proprietary application binaries, signing keys or content.
