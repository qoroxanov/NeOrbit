# NeOrbit: стеклянные иконки и живое стекло (передача задачи)

## Где работать
- Репозиторий: `C:\Users\qorox\Desktop\NeOrbit`, рабочая копия этой задачи: `C:\Users\qorox\Desktop\NeOrbit-glass`
- Ветка: `feature/oos7-live-glass`, последний коммит по коду `83e90f5`. **Ничего не запушено, без разрешения не пушить.**
- Пакет `com.neorbit` (LSPosed/Vector модуль + приложение), телефон vivo V2502DA, OriginOS 7, лаунчер `com.bbk.launcher2`.

## Главный файл
`app/src/main/java/com/neorbit/xposed/hooks/GlassRealIconsHook.java` — стеклянные иконки на самом рабочем столе (без виджетов).
Включается: «Бета функции» → «Стеклянные иконки приложений» (`oos7_real_icons`), по умолчанию выключено.

Как устроено:
1. `IconManager.getBitmap/getDrawable` (кэш иконок лаунчера) подменяются белым значком: так меняются и миниатюры папок.
2. `ItemIcon.setCompoundDrawables`: у **того же самого** drawable лаунчера меняются только пиксели (`setBitmap`).
3. Настоящее стекло: `View.setMaterial...` + `setMaterialRegion(rect, radius)` на квадрат иконки.
   Прямоугольник: x = `getIconToDrawablePaddingLeft()`, y = `getPaddingTop()`, размер = intrinsic drawable.
4. Значок: свой вектор (`GlassSpec.ownGlyph`: камера, галерея, кошелёк, календарь), иначе monochrome/foreground
   иконки приложения (`GlassSpec.transparentGlyph`), для сплошного квадрата — первая буква названия.

Параметры стекла: `com/neorbit/GlassSpec.java` (по гайду OriginOS Studio / holy3holy, авторство сохранять).

## Грабли (проверено на телефоне)
- **Не заменять drawable объектом другого класса** (лаунчер использует `launcherCommon.util.q0`):
  окно при закрытии сжимается в полоску.
- **Тёмная тема инвертирует цвета рисования**: белое становится чёрным. Писать пиксели (`setPixels`), не `Paint`/`ColorFilter`.
- **После установки APK перезапускать лаунчер ДВА раза** (`su -c 'am force-stop com.bbk.launcher2'`), иначе работает старый код.
- Модуль грузится в лаунчер только при запущенном `vectord` (после перезагрузки телефона поднимать вручную, root временный).
  Телефон не перезагружать без разрешения.
- Отступ сверху брать `getPaddingTop()`, а не `getIconToDrawablePaddingTop()` (возвращает 0).
- Логи лаунчера в logcat не видны; `FileDiag` пишет только при `debug_log_enabled=true`
  в `/data/user_de/0/com.bbk.launcher2/files/neorigin_probe.log`.

## Сборка и установка
```powershell
cd C:\Users\qorox\Desktop\NeOrbit-glass
./gradlew.bat assembleRelease
adb -s 10AG3D1GH1004PN install -r app/build/outputs/apk/release/app-release.apk
```
`mergeDexRelease FAILED` — файл занят, подождать 10 секунд и повторить. Проверять, что в выводе `BUILD SUCCESSFUL`,
иначе установится прошлый APK.

## Что сделано
- Стекло на доке, стеклянные виджеты (часы, погода, батарея, календарь, монитор, заметка, отсчёт, стек, иконка 1×1).
- Иконки: стол, док, открытые папки (живое стекло), миниатюры закрытых папок (белые значки).
- Тонировка иконок и виджетов (`oos7_tint_*`), выбор дизайна Liquid Glass / Material.

## Что осталось
1. **Проверить сворачивание приложений** после `83e90f5` (последняя правка анимацию на видео не проверяла).
   Ещё не проверены открытие/закрытие из папки и из дока.
2. Несколько значков выглядят плохо (капля, два квадратика и т. п.) — нарисовать им свои в `GlassSpec.ownGlyph`.
3. Не проверена плавность листания с двумя десятками стеклянных иконок.
4. Тонировка чужих виджетов на экране не проверялась.
