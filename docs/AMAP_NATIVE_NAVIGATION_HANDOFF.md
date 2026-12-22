# NeOrbit: нативный островок навигации OriginOS

## Задача

Заменить раскрытие Яндекс Карт через отдельную `NavigationCardActivity` на штатную карточку SystemUI, как у Amap. Пользователь сравнил поведение на Vivo V2502DA: текущая карточка NeOrbit выглядит «нарисованной», тогда как Яндекс Музыка и Amap раскрываются средствами OriginOS. Нажатие на крестик должно скрывать карточку, не останавливая маршрут. Показывать только реальные данные: в уведомлении Яндекс Карт есть стрелка, расстояние до манёвра и направление, но нет ETA и оставшихся минут.

## Устройство и проверенные наблюдения

- Vivo V2502DA, OriginOS 7, Android с SystemUIPlugin по пути `/system/priv-app/SystemUIPlugin/SystemUIPlugin.apk`.
- Amap: пакет `com.autonavi.minimap`; штатное отдельное уведомление с `id=1237`, `tag=VIVO_SUPERX_TAG`, каналом `ROUTE_CHANNEL_ID` при активном маршруте. Есть второе foreground уведомление `id=99910001`.
- Нативный компактный островок Amap на главном экране показывает стрелку и расстояние. Снимок: `build/neorbit-amap-home.png`.
- Раскрытие Яндекс Музыки рисуется поверх верхней части экрана самим SystemUI, без запуска Activity и без затемнения фона. Снимок: `build/neorbit-music-expanded.png`.
- Текущий NeOrbit открывает `com.neorbit.ui.NavigationCardActivity` через `PendingIntent` из островка. Снимки: `build/neorbit-nav-tap.png`, `build/neorbit-nav-improved.png`. Даже после стилизации это остаётся отдельным экраном, что и вызывает жалобу.
- Не удалось достоверно снять раскрытую карточку Amap: во время попытки система открыла экран разрешения микрофона. Нельзя утверждать, что простое нажатие Amap обязательно раскрывает big card; нужно повторить проверку.

## Нативные поля Amap, снятые с активного уведомления

Команда для повторения (экранировать `|` в ключе):

```powershell
$adb = '$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe'
$remote = 'cmd notification get 0\|com.autonavi.minimap\|1237\|VIVO_SUPERX_TAG\|10015'
& $adb -s 10AG3D1GH1004PN shell $remote
```

В `Notification.extras`:

```text
notification.superx.scene       = "NAVIGATION"
notification.superx.template    = 9
notification.superx.displays    = 273
notification.superx.operation   = 1
notification.superx.showNotify  = true
notification.superx.keepScreenOn = true
SUPERX_VALUE                    = "true"

notification.superx.island:
  island.superx.leftTemplate    = 1
  island.superx.rightTemplate   = 5
  island.superx.leftInfo.icon   = Icon(bitmap 160x160)
  island.superx.leftInfo.content = ""
  island.superx.rightInfo       = Bundle (в dumpsys остался parcelled, ~160 байт)

notification.superx.infos:
  notification.superx.infos.dirIcon          = Icon(bitmap 160x160)
  notification.superx.infos.mainHighlightText = "83米" (живое расстояние)
  notification.superx.infos.mainNormalText    = "进入" (инструкция)
  notification.superx.infos.dirSubText        = "无名道路" (улица)
  notification.superx.infos.dirAssistType     = 3
  notification.superx.infos.dirAssistText     = ""
  notification.superx.infos.dirAssistIcon     = Parcelable
  notification.superx.infos.laneList          = List

notification.superx.shortInfos:
  notification.superx.shortInfos.coreInfoShort = "导航中"
  notification.superx.shortInfos.describeShort = "高德地图"
  notification.superx.shortInfos.image         = Icon(bitmap 144x144)
  notification.superx.shortInfos.OriginBImage  = Parcelable
  notification.superx.shortInfos.imageClickResp = PendingIntent

notification.superx.baseInfos:
  notification.superx.baseInfos.title   = "导航中"
  notification.superx.baseInfos.content = "高德地图"
  notification.superx.baseInfos.icon    = Parcelable

notification.superx.capsule = Bundle (в dumpsys остался parcelled, ~708 байт)
notification.superx.clickResp = PendingIntent Amap
```

`SystemUIPlugin` содержит специальный код для `com.autonavi.minimap` и уведомлений с `notification.superx.scene == "NAVIGATION"` в `PluginNotificationListenerImpl.onNotificationPosted`. Также в APK есть `RideGuideInfo` и `CapsuleRideGuideInfoTemplate`, но `RideGuideInfo` выглядит отдельной моделью сервиса для ride guide. Не следует считать её форматом Amap notification без проверки. `SuperXUtils.canShowAtomIslandBigCard` допускает `island.superx.template` от 1 до 7 или другие специальные случаи; у Amap этот ключ в `island` отсутствует. Большая навигационная карточка может создаваться через `notification.superx.template=9` и `notification.superx.infos`.

## Что сейчас делает NeOrbit

- `app/src/main/java/com/neorbit/xposed/hooks/SuperXNotificationHook.java`, метод `handleTaxiDelivery`: определяет активное уведомление `ru.yandex.yandexmaps` по `category=navigation` и `FLAG_ONGOING_EVENT`. Читает `Notification.EXTRA_TITLE` как расстояние, `EXTRA_TEXT` как направление. Создаёт синтетический компактный островок `leftTemplate=101`, `rightTemplate=102`, business `BUSINESS_TAXI` и click `PendingIntent` на `NavigationCardActivity`.
- `app/src/main/java/com/neorbit/ui/NavigationCardActivity.java`: самодельная раскрытая карточка. Для нативного решения её вызов из островка нужно удалить; сам класс/manifest entry можно убрать после перехода.
- `app/src/main/java/com/neorbit/ConfigProvider.java`: временный обмен состоянием маршрута с Activity через `nav_update`/`nav_get`. Он не нужен, если нативный шаблон получает все данные непосредственно через extras; удалить только после проверки.
- `app/src/main/java/com/neorbit/xposed/hooks/NavigationArrowIcon.java`: рисует стрелку манёвра с бейджем Яндекс. Можно переиспользовать как `Icon` для `dirIcon` и левого блока.
- В `SuperXNotificationHook.handleNotificationPosted` сейчас добавлены временные строки `NeOrbit-AmapDiag` для вывода вложенных Bundle Amap в logcat. **Удалить после исследования, до релиза.** На последней попытке лог не появился после перезапуска SystemUI; возможно, новая версия Xposed-кода не подхватилась без перезапуска Zygote/модуля. Не считать отсутствие логов отсутствием полей.

У Яндекс Карт в `dumpsys notification --noredact` активное уведомление `id=2`, `category=navigation`, канал `foreground_notification`; например `android.title="50 м"`, `android.text="Направо"`. Значения `android.progress=0`, `progressMax=0`; ETA и оставшихся минут в стандартных extras нет. Не заполнять эти поля вымышленными значениями.

## Следующие шаги

1. Снять распакованные `notification.superx.island.rightInfo` и `notification.superx.capsule` Amap. Можно использовать Xposed hook до раннего возврата для подлинного островка; проверить, что обновлённый модуль реально загружен. Альтернатива — временный NotificationListenerService с разрешением, либо рутовый диагностический код.
2. Найти класс SystemUIPlugin, который разбирает `notification.superx.template=9`, и выяснить обязательные поля/тип раскрытой карточки и действие на tap. Прежде чем менять Yandex, проверить раскрытие Amap при маршруте вне приложения (на главном экране).
3. Сформировать для Yandex Maps нативный `NAVIGATION` payload из реальных `EXTRA_TITLE`, `EXTRA_TEXT` и `NavigationArrowIcon`, сохранить корректный `PendingIntent` открытия Яндекс Карт. Не копировать китайские строки, ETA или время маршрута.
4. Проверить компактный островок, раскрытие, обновление расстояния, закрытие карточки без завершения маршрута, окончание маршрута, совместную работу с Яндекс Музыкой и отсутствие ошибок SystemUI.
5. Удалить `NeOrbit-AmapDiag` и больше не запускать `NavigationCardActivity` для навигации. Проверить `git diff --check`, собрать APK, установить через ADB (пользователь ранее разрешил установки), при изменении Xposed hook перезапустить SystemUI. Перезапуск SystemUI иногда завершает тестовый маршрут Amap.

## Важное ограничение

Наличие нативного класса и Amap payload доказывает штатную навигационную интеграцию OriginOS, но ещё не доказывает, что можно без дополнительных разрешений подключить к ней `ru.yandex.yandexmaps` через одну мутацию notification extras. Проверить на устройстве и сохранить рабочий компактный островок при неудаче. Не выпускать самодельную Activity как окончательное решение на жалобу пользователя.
