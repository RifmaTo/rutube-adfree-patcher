# Статический анализ RUTUBE 31.22.0

## Происхождение

На 11 декабря 2026 года официальный каталог RuStore и ответ `backapi.rustore.ru/applicationData/overallInfo/ru.rutube.app` указывают `31.22.0-rustore`, versionCode `312200002`. V2-запрос загрузки для ARM64 и API 37 вернул один универсальный APK с CDN `static.rustore.ru`. SHA-256 APK — `4139bedfb724f067a6d1e5a9ee5f2da7a04926b386534deed32367465af8af2a`. APK Signature Scheme v2 прошла проверку. SHA-256 сертификата `e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9` совпал с полем `signature` RuStore. Манифест содержит `ru.rutube.app`, target SDK 36 и compile SDK 37. Архитектуры — ARM64, ARMv7, x86 и x86_64. [Карточка RuStore](https://www.rustore.ru/catalog/app/ru.rutube.app)

Официальная [карточка Google Play](https://play.google.com/store/apps/details?id=rtb.mobile.android) относится к `rtb.mobile.android`. Для неё обнаружилась сторонняя запись о версии `31.21.0-google`. Оригинал `31.22.0-google` с подтверждаемым происхождением не получен. [История версий Google Play](https://appdashboard.app/app/rtb.mobile.android)

## Инициализация SDK

Apktool 3.0.3 разобрал пять DEX. JADX 1.5.7 завершил декомпиляцию с 505 ошибками. Для изменяемой ветки выводы сверены со Smali.

Манифест указывает `ru.rutube.app.application.RtApp` как Application и регистрирует `AdSdkApplicationBinder`. Binder сохраняет Application в двух полях SDK. В `RtApp.onCreate` видна инициализация на главном потоке и построение ядра `Li6b;` с записью в `Liup;->f`. Это отличается от объявления `Lru/rutube/adsdk/core/internal/b;` в старом патче. Ближайшая запись или чтение булева регистра в большом методе запуска приложения недостаточна для доказательства глобального безопасного отключения.

Исходный патч `ru.rutube.app:disable-ads` из ревизии `68e5da9` рассчитан на `31.14.2-rustore` и `31.17.2-rustore`. Он либо прерывает `AdSdk.initialize`, либо принуждает ветку «уже инициализирован». Локальный патч использует точку выбора расписания ниже по цепочке. [Исходники Basil-AS](https://github.com/Basil-AS/ru-apps-patches/tree/68e5da9)

## Видеореклама и Media3

В сериализации присутствуют `AdSdkAdvertResponseDto`, `AdSdkAdBreakDto`, параметры повтора и элементы URL. В собственном парсере VAST найдены модели `VASTXML`, `VastXmlMediaFile`, трекинг событий и API загрузки. Классы `Lehd;` и `Lfhd;` разбирают маркеры roll и вычисляют время показа. Расписание `Lqh;` хранит pre-roll, mid-roll по позиции и времени просмотра, а также post-roll. Отдельная машина состояний `Ldf;` обновляет `androidx.media3.common.AdPlaybackState`. В ней видны загрузка рекламной группы и обработка ошибок pre-roll и post-roll.

`Lyr;->f(Lqh;Lgs;)Ljava/lang/Object;` принимает расписание. При ненулевом значении создаётся клиентская сессия `Lpuo;` c ExoPlayer. При null штатная сессия `Luk7;` формирует состояние без рекламных групп и передаёт его слушателям. Патч использует эту ветку. Fingerprint ищет четыре строки из представления расписания и проверяет сигнатуру, начальную ветку, регистр параметра и вызов конструктора с ExoPlayer. Требуется ровно одно совпадение обоих поисков.

В исследованной цепочке **mid-roll — CSAI**. Расписание с отдельной загрузкой рекламы и состоянием Media3 существует по крайней мере в этой ветке. Серверную вставку SSAI, присутствие VMAP в сетевом трафике и то, какая цепочка включается для конкретного публичного ролика, статический анализ не устанавливает. Запрос расписания возможен до точки патча. Фактический HTTP-трафик с устройства не захвачен.

## Другие форматы

В DEX есть `AdSdkBannerDto`, `AdSdkAdRuleDto` и `AdSdkConfigDto`. Наличие моделей показывает поддержку баннеров, правил размещения и удалённой конфигурации. Без прослеживания вызывающего кода и тестов эти находки не подтверждают отключение баннеров, полноэкранных объявлений, рекламы в рекомендациях, Shorts или рекламных элементов интерфейса.

Дополнительная трассировка вызовов подтвердила отдельные точки показа. Retrofit
интерфейс `w11`/`fr1` содержит endpoint `api/v1/banner_rules`; его обёртки
`Ly11->b` (TV) и `Lhr1->b` (mobile) вызываются до разбора правил. Feed adapter
`Lru/rutube/rutubecore/ui/adapter/feed/ads/a` создаёт banner view и вызывает
его загрузку; HTML- и native-repository представлены `mn5` и `vn5` (имена
обфусцированы). В mobile recommendation pipeline найдены три branch-проверки
`RecommendationAdBannerItem`: две при сборке списка и одна в renderer
`nk9.invokeSuspend`. Расширенный патч возвращает пустой результат banner rules,
завершает feed adapter и принудительно пропускает эти три ad branches.

В TV найден тот же feed adapter и wrapper `Ly11`, но отдельной
`RecommendationAdBannerItem`-ветки в исполнении не найдено. Поэтому TV-патч
ограничен двумя подтверждёнными entrypoint и in-stream scheduler.

Опциональный патч удаляет `com.google.android.gms.permission.AD_ID` и `android.permission.ACCESS_ADSERVICES_AD_ID`. Он сохраняет разрешение AdServices Attribution. Эффект на доступ к рекламному ID зависит от Android и системных сервисов. Фактический результат следует проверить на устройстве.

## Android TV 31.22.0.TV-general

Официальный универсальный TV APK имеет package `ru.rutube.app`, versionCode `412200002`, SHA-256 `b343412962b9680bceceb6199ef4eb770ed9189aa8df22eb46994177e81d5cbe` и ABI `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`. В TV DEX playlist-модель — `Lyb;`; её строковое представление содержит те же маркеры pre-roll, mid-roll и post-roll. Мобильный fingerprint (`Object`-селектор с двумя параметрами) дал ноль совпадений.

TV-цепочка устроена иначе: в `Ljl;->c(Lya8;Lfy2;)Ljava/lang/Object;` ненулевой playlist ведёт к `Lp6g;-><init>(Ljava/lang/String;Lyb;Landroidx/media3/exoplayer/ExoPlayer;)V`, а нулевой — к пустой реализации `Lce4;`. Управляющая проверка найдена ровно один раз по регистру playlist и регистрам вызова конструктора. TV-патч вставляет обнуление этого регистра непосредственно перед `if-nez`, оставляя остальные классы и ресурсы без изменений.

Для TV расширенный v3 APK имеет SHA-256 `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56`. Подпись локальная, не официальная. Статическая проверка прошла; запуск `MainActivity` на локальном Android TV 36 x86_64 эмуляторе был выполнен для предыдущего video-only профиля, а расширенный v3-профиль ещё не запускался. Воспроизведение видео, авторизация и отсутствие рекламных пауз на конкретном контенте пока не проверялись.
