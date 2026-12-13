# Самостоятельная установка TV-APK RUTUBE

Инструкция предназначена для локальной установки на собственный Android TV/TV-приставку. APK подписан локальным ключом, поэтому официальную сборку с другой подписью перед установкой нужно удалить.

## 1. Что выбрать

Основной вариант:

`artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk`

SHA-256: `80c695fa4742f6ef7177e6cfa6bfb7ae77bb3448dfc74b3a3fb830ca55da7d56`

Вариант с удалёнными разрешениями Advertising ID:

`artifacts/RUTUBE-31.22.0-TV-general-local-all-ads-no-ad-id-v3.apk`

SHA-256: `193ab35623f096d4916cb06b7900f7c60ecf06e4aeb8e6acdaa8cf683bf01a54`

Оба файла предназначены для пакета `ru.rutube.app`, версии
`31.22.0.TV-general`, versionCode `412200002` и универсальных ABI.

## 2. Подготовить ADB на Windows

В этом проекте ADB находится по пути:

```powershell
$adb = 'C:\Users\rifma\Documents\Android app family\.tools\android-sdk\platform-tools\adb.exe'
```

Если используется другой SDK, замените путь на свой `platform-tools\adb.exe`.

Проверка:

```powershell
& $adb version
```

## 3. Включить отладку на телевизоре

1. Откройте **Настройки → О телевизоре**.
2. Нажмите по пункту **Сборка** семь раз, пока не появится режим разработчика.
3. В **Параметры разработчика** включите **Отладку по USB** и/или
   **Беспроводную отладку**.
4. Для классического TCP ADB узнайте IP телевизора в сведениях о сети.
   Для Android Wireless Debugging используйте показанные на экране pairing
   port и connect port.

## 4. Подключиться

### USB

Подключите телевизор или приставку кабелем, подтвердите RSA-запрос на экране
и выполните:

```powershell
& $adb devices
```

В списке должен появиться статус `device`, а не `unauthorized`.

### Wi-Fi, классический ADB

```powershell
& $adb connect 192.168.1.50:5555
& $adb devices
```

Замените `192.168.1.50` на IP телевизора. Если порт другой, укажите его.

### Wireless Debugging с pairing

```powershell
& $adb pair 192.168.1.50:37123
# введите pairing code с экрана TV
& $adb connect 192.168.1.50:42817
& $adb devices
```

Порты и код берутся только с экрана телевизора; примерные значения выше не
нужно использовать буквально.

Если подключено несколько устройств, задайте нужный serial:

```powershell
$serial = '192.168.1.50:5555'
& $adb -s $serial devices
```

## 5. Проверить APK до установки

```powershell
$apk = (Resolve-Path '.\artifacts\RUTUBE-31.22.0-TV-general-local-all-ads-v3.apk').Path
Get-FileHash $apk -Algorithm SHA256
```

Сверьте hash с указанным выше. Не устанавливайте файл, если hash не совпал.

## 6. Удалить установленный RUTUBE и установить патч

Команда удаления удаляет приложение и его локальные данные. Авторизация,
кэш и история, не синхронизированные с сервером, могут исчезнуть.

```powershell
& $adb -s $serial uninstall ru.rutube.app
& $adb -s $serial install $apk
```

Если используется USB и serial не задан, можно убрать `-s $serial`.

При успешной установке ADB должен вывести `Success`. Ошибка
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` означает, что официальное приложение не
удалено или осталась сборка с другой подписью.

## 7. Запустить и проверить пакет

```powershell
& $adb -s $serial shell pm path ru.rutube.app
& $adb -s $serial shell dumpsys package ru.rutube.app | Select-String 'versionName|versionCode|signatures'
& $adb -s $serial shell monkey -p ru.rutube.app 1
```

Проверить нужно запуск, вход, открытие ленты, короткое и длинное видео,
перемотку, качество, fullscreen и рекомендации. Фактическое отсутствие
рекламы и стабильность на конкретном контенте пока не объявлены проверенными.

Снять ошибки:

```powershell
& $adb -s $serial logcat -c
& $adb -s $serial shell monkey -p ru.rutube.app 1
& $adb -s $serial logcat -d -v threadtime | Select-String 'FATAL EXCEPTION|AndroidRuntime|ru.rutube.app'
```

## 8. Вернуться на официальное приложение

```powershell
& $adb -s $serial uninstall ru.rutube.app
```

Затем установите официальный APK из RuStore обычным способом или через ADB.
Переустановка поверх локально подписанной сборки без удаления не гарантируется.

## 9. Ограничения

- нужен разблокированный ADB-доступ к собственному TV-устройству;
- локальная подпись не является подписью RuStore;
- OTA-обновления и автообновление официального приложения могут заменить мод;
- split APK этим универсальным файлом не заменяются;
- воспроизведение и 60-минутный прогон расширенного v3-профиля ещё не
  подтверждены на физическом TV.
