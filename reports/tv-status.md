# Android TV status / Статус Android TV

## Русский

Официальная TV-сборка была получена и проверена локально:

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- универсальный APK содержит `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

Проверка общей структуры рекламного расписания нашла playlist-модель, но мобильный fingerprint метода выбора видео на TV-версии не дал однозначного совпадения. Поэтому мобильный патч на TV APK не применялся, TV APK не пересобирался и не подписывался. Запуск и воспроизведение TV-версии имеют статус **NOT TESTED**.

Следующий безопасный шаг — отдельный анализ TV DEX/Smali, поиск TV-специфичного селектора и тесты на Android TV. Автоматически менять байткод при нулевом или множественном совпадении запрещено.

## English

The official TV build was obtained and checked locally:

- package: `ru.rutube.app`
- versionName: `31.22.0.TV-general`
- versionCode: `412200002`
- SHA-256: `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe`
- the universal APK contains `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`

The shared ad-playlist structure was found, but the mobile video-selector fingerprint produced no unique match in the TV build. The mobile patch was therefore not applied to the TV APK; no TV APK was rebuilt or signed. TV launch and playback are **NOT TESTED**.

The next safe step is a separate TV DEX/Smali analysis, a TV-specific selector fingerprint, and Android TV playback tests. The patcher must refuse zero or ambiguous matches.
