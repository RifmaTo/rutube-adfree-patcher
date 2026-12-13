# Android TV advertising surfaces / Рекламные контуры Android TV

Static analysis of the extracted `31.22.0.TV-general` DEX. This is not a claim
that every surface was observed during playback: runtime playback and network
capture are still **NOT TESTED**.

## Русский

### Подтверждено по байткоду

1. **In-stream video ads (pre/mid/post-roll).** `yb.smali` содержит playlist
   `AdvertItemPlaylist` с полями/описаниями `preroll`, `midrolls(pp)`,
   `midrolls(wt)` и `postroll`. В `jl.smali` ветка
   `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;` выбирает `Lp6g` для ненулевого
   playlist и `Lce4` для пустого. Это текущая точка TV-патча.

2. **VAST/Media3 ad playback.** В DEX остаются `VastApi`,
   `AdGroupVastSequentialLoader` и построение `AdPlaybackState`; `t7.smali`
   содержит обработку ошибок загрузки preroll/postroll. Это отдельный слой от
   selector-ветки и он не удалён из APK.

3. **Баннерные правила и загрузчики.** `w11.smali` содержит Retrofit endpoint
   `api/v1/banner_rules`, а `m6.smali` подключает base URL
   `https://ac.rutube.ru/` и модели `AdSdkAdRuleDto`/`AdSdkBannerDto`.

4. **HTML/native баннеры в ленте.** Найдены реальные пути:
   `rutubecore.ui.adapter.feed.ads.a` создаёт `Lef` и запускает загрузку,
   `mn5.smali` обрабатывает HTML banner repository,
   `vn5.smali` — native banner repository. Модель `ml.smali` формирует
   идентификаторы вида `ads_...`.

5. **Рекламные элементы рекомендаций.**
   `RecommendationItemResponse$RecommendationAdBannerItem` сериализует
   `AdSdkAdRuleDto`; это подтверждает отдельный тип рекламного элемента в
   recommendation API.

6. **Advertising ID.** `qq5.smali`, Google/Huawei advertising-id classes и
   `tgh.smali` получают идентификатор и флаг limit-ad-tracking. Это не сам
   показ рекламы, но отдельный рекламно-аналитический контур. Текущий TV APK
   собран без опционального `--ad-id`, поэтому его отключение в этом артефакте
   не заявляется.

### Не подтверждено статическим анализом

- отдельный app-specific fullscreen/interstitial экран рекламы;
- фактическая серверная SSAI-вставка в медиапоток;
- отдельная TV-ветка рекламы именно для Shorts;
- вызовы AppMetrica ad-revenue адаптеров вне самих библиотечных модулей.

Наличие generic Media3 HLS interstitial parser и упакованных рекламных
адаптеров само по себе не доказывает их использование приложением.

### Вывод по текущему патчу

Расширенный TV-профиль теперь отключает создание in-stream ad scheduler,
получение `banner_rules` и feed HTML/native banner entrypoint. В mobile-профиле
дополнительно пропускаются три однозначные recommendation ad branches. VAST-код
и Advertising ID остаются в обычном варианте APK; для ID есть отдельный
`--ad-id` вариант. Это всё ещё **не является доказательством отсутствия рекламы
в каждом серверном потоке**: SSAI, generic HLS interstitial и отдельный
fullscreen путь не подтверждены runtime-тестом. Удалять весь AdSDK целиком
нельзя — это может сломать обычную выдачу рекомендаций.

## English

### Confirmed by bytecode

1. **In-stream video ads (pre/mid/post-roll).** `yb.smali` contains
   `AdvertItemPlaylist` with `preroll`, `midrolls(pp)`, `midrolls(wt)` and
   `postroll`. In `jl.smali`, `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;` selects
   `Lp6g` for a non-null playlist and `Lce4` for an empty one. This is the
   current TV patch point.
2. **VAST/Media3 ad playback.** `VastApi`, `AdGroupVastSequentialLoader`,
   `AdPlaybackState`, and preroll/postroll load-error handling remain present.
3. **Banner rules/loaders.** `w11.smali` exposes `api/v1/banner_rules`; `m6.smali`
   wires `https://ac.rutube.ru/` and `AdSdkAdRuleDto`/`AdSdkBannerDto`.
4. **HTML/native feed banners.** The feed adapter creates `Lef`; `mn5.smali`
   handles the HTML repository and `vn5.smali` the native repository. `ml.smali`
   creates `ads_...` identifiers.
5. **Recommendation ad items.** `RecommendationAdBannerItem` serializes
   `AdSdkAdRuleDto`.
6. **Advertising ID.** `qq5.smali` and related Google/Huawei classes retrieve
   the advertising ID and limit-ad-tracking flag. This is separate from ad
   playback. The current TV artifact was not built with `--ad-id`.

### Not confirmed statically

No dedicated app-specific fullscreen/interstitial path, actual SSAI insertion,
Shorts-specific TV ad path, or app-level AppMetrica ad-revenue callsite was
proven. Generic library support is not proof of use.

### Current patch scope

The expanded TV profile now prevents construction of the identified in-stream
ad scheduler, banner-rule acquisition and the feed HTML/native banner entry
point. The mobile profile additionally skips three unique recommendation-ad
branches. VAST code and the Advertising ID remain in the regular APK; `--ad-id`
produces a separate variant. This still does **not** prove absence of ads in
every server stream: SSAI, generic HLS interstitial support and a dedicated
fullscreen path were not runtime-confirmed. Removing the whole AdSDK would
risk breaking normal recommendations.
