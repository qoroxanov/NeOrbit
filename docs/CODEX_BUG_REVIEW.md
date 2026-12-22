# Задание для Codex: проверка багов NeOrbit

Это задание для **ревью без изменений кода**. Сначала найди и опиши проблемы, а правки вноси только после отдельного подтверждения.

## 1. Контекст

- **Проект:** NeOrbit, LSPosed/Xposed-модуль на Java для Android (vivo/iQOO, OriginOS 6/7).
- **Основа:** форк NeOrigin, автор NeFaniZzz. Лицензия — Apache-2.0 (исходный NeOrigin был под NeOrigin Non-Commercial License; перелицензирование согласовано с автором).
- **Версия:** `versionName 1.0.0 alpha`, `versionCode 67`, `applicationId com.neorbit`, `minSdk 28`, `targetSdk 34`.
- **Базовый коммит:** `ff74cea` (NeOrigin 0.6.6). В рабочем дереве много незакоммиченных изменений: они относятся к переименованию пакета в `com.neorbit`, и их не нужно разбирать как «новые баги», если нет признаков проблемы.
- **Сборка:** `./gradlew --offline :app:assembleDebug` — проходит на текущем коде.
- **Устройство:** тестовое, вне репозитория. На нём ничего не запускать без отдельной просьбы.

## 2. Что изменено в последней итерации (в фокусе ревью)

| Файл | Что изменено |
|---|---|
| `app/src/main/java/com/neorbit/ui/UiHelper.java` | `createModuleCard`: радиус 6→4dp; ON/OFF-метка рядом с переключателем; новый приватный метод `bindStateTag`; слушатель переключателя теперь всегда установлен и вызывает исходный `onSwitchChange` |
| `app/src/main/java/com/neorbit/MainActivity.java` | `updateBottomNavTabs`: активная вкладка — белый текст/иконка и 2px-линия сверху через `bg_nav_indicator`; `setBackground` на вкладках |
| `app/src/main/res/drawable/bg_nav_indicator.xml` | новый `layer-list` с нижним inset 62dp (линия 2dp сверху 64dp-вкладки) |
| `app/src/main/res/drawable/bg_card*.xml`, `bg_pill_*.xml` | радиусы: карточки 6→4dp, пилюли 4→2dp |
| `app/src/main/res/drawable/bg_circle_badge.xml` | был `oval`, стал `rectangle` + радиус 4dp (используется в ~11 экранах) |
| `app/src/main/res/drawable/bg_step_badge.xml` | был `oval`, стал `rectangle` + радиус 2dp |
| `app/src/main/java/com/neorbit/ui/Localization.java` | ключи `state_on`, `state_off`, `about_based_on` (ru/en/vi); строки `OriginOS 7`, `TG - Qoroxanov` |
| `app/src/main/java/com/neorbit/ui/screens/AboutScreen.java` | версия по умолчанию `1.0.0 alpha`; автор `TG - Qoroxanov`; новая строка «На базе NeOrigin» с ссылкой на GitHub исходного проекта |
| `app/src/main/java/com/neorbit/ui/screens/SettingsScreen.java` | заголовок `NeOrbit`, подзаголовок `OriginOS 7` |
| `app/src/main/java/com/neorbit/ui/screens/SystemFontScreen.java` | пример текста `NeOrbit System Font` |
| `app/src/main/java/com/neorbit/SoftRebootExecutor.java` | текст ошибки root: `NeOrbit root-доступ` |
| `app/src/main/java/com/neorbit/xposed/hooks/PowerMenuHook.java` | тост `NeOrbit: Запуск Soft Reboot...` |
| `app/src/main/java/com/neorbit/xposed/hooks/SystemEventsIslandHook.java` | заголовок уведомления `NeOrbit` |
| `app/src/main/AndroidManifest.xml`, `app/build.gradle` | `OriginOS 7` в meta-data; `versionName '1.0.0 alpha'` |

## 3. Что проверить (по приоритету)

### 3.1. Критичное
1. **Xposed-хуки и системные процессы.** `PowerMenuHook`, `SystemEventsIslandHook`, `ShadeBlurHook` и др. работают внутри SystemUI. Любое исключение без перехвата может уронить систему. Проверь, что изменённые строки не ломают поток и что ошибки перехвачены.
2. **Root-команды.** `SoftRebootExecutor.runAsRoot`, `DynamicIslandScreen` (строки ~1337–1366: `cp`, `chmod`, `chcon`, `rm -f`). Проверь инъекцию через путь (`dst.getAbsolutePath()`) и через пользовательские данные, а также кавычки.
3. **Пути и ключи настроек.** Ключи `neorigin_settings`, `/data/local/tmp/neorigin_system_font.ttf`, `/data/local/tmp/neorigin_island_bg.png` **намеренно не менялись**: это сохраняет настройки и файлы уже установленных пользователей. Не предлагай их переименовывать как баг. Проверь только, что нигде не появилось **рассогласование**: один и тот же путь/ключ в одном месте написан иначе.

### 3.2. Поведение нового UI
4. **`UiHelper.createModuleCard`**: слушатель переключателя теперь всегда установлен и обновляет метку. Проверь:
   - не ломается ли поведение, когда `onSwitchChange == null`;
   - не вызывается ли слушатель при программном `sw.setChecked(...)` (до установки слушателя — вызова нет, но проверь все пути, где карточка пересоздаётся);
   - нет ли утечки `tvState`/контекста Activity через лямбду;
   - корректно ли работает `enabled == false` (метка должна оставаться читаемой).
5. **`MainActivity.updateBottomNavTabs`**: установка `setBackground` на вкладки. Проверь, что:
   - нет NPE, если `mTabBottomHome`/`Modules`/`Settings` ещё не инициализированы (вызовы из `onCreate` до `initViews`);
   - `getDrawable(...)` не вызывается с неверным контекстом;
   - при смене языка (`onLanguageChanged`) индикатор не теряется.
6. **`bg_nav_indicator.xml`**: линия задаётся `android:bottom="62dp"` внутри `layer-list`. Проверь, что это совпадает с высотой вкладки (64dp в `activity_main.xml`). Если высота меняется, линия уедет — отметь как риск.
7. **`bg_circle_badge` / `bg_step_badge`**: форма изменена с `oval` на `rectangle`. Проверь все места использования (`grep -rn "bg_circle_badge\|bg_step_badge"`) и отметь экраны, где квадратная форма может выглядеть неуместно или обрезать содержимое.

### 3.3. Локализация
8. Ключи `state_on`, `state_off`, `about_based_on` должны быть во **всех трёх** картах (`ru`, `en`, `vi`). Проверь, что нет ключа, которого нет в одном из языков, и что `Localization.get` возвращает что-то осмысленное при отсутствии ключа (fallback).
9. **Нелокализованные строки, которые уже известны** (не новые баги, но проверь список полноты):
   - `MainActivity.pickImage`: «Выберите изображение» (захардкожено по-русски);
   - `MainActivity.pickFontFile`: «Выберите шрифт (.ttf / .otf)»;
   - `NeCustomizationScreen`: «Автор: …», «Версия: …» захардкожены;
   - `SystemFontScreen`: пример шрифта `NeOrbit System Font • 120 FPS Typography • 0123456789` — текст не локализован, это намеренно.
   Оцени, какие из них видны пользователю в разных языках.

### 3.4. Экран «О программе» (`AboutScreen`)
10. Ссылка `https://github.com/NeFaniZzz/NeOrigin` — это **намеренная атрибуция** исходного проекта (лицензия требует). Не предлагай удалять.
11. Строка `about_based_on` использует `Localization.get`, значение `NeOrigin · NeFaniZzz` — литерал. Проверь, что `openUrl` безопасно обрабатывает отсутствие браузера.
12. Версия: `getPackageInfo(...).versionName` может бросить исключение — есть `catch (Throwable ignored)`. Проверь, что fallback `1.0.0 alpha` совпадает с `build.gradle`.

### 3.5. Прочее
13. Поиск опечаток и мусора: двойные пробелы, `null` в строках, `%s` без аргументов (в `about_version_format`, `themes_author`, `themes_version`).
14. Поиск оставшихся пользовательских `NeOrigin`/`OriginOS 6`: `grep -rn "OriginOS 6\|NeOrigin" app/src/main/java app/src/main/res app/src/main/AndroidManifest.xml`. Допустимы: теги логов `TAG = "NeOrigin-..."`, комментарии, атрибуция. Всё остальное — баг.
15. `versionCode 67` не менялся при смене `versionName`. Отметь как замечание, не как баг.

## 4. Что **не** нужно репортить
- Упоминания NeOrigin/NeFaniZzz в `LICENSE`, `README*.md`, атрибуции в `AboutScreen`, теги логов `NeOrigin-*`.
- Ключи и пути `neorigin_*` (см. 3.1, пункт 3).
- `README` с «OriginOS 5 / 6» — там поддерживаются обе версии, это не ошибка.
- Незакоммиченные изменения переименования пакета в `git status` — это ожидаемо.
- Отсутствие визуальной проверки на устройстве — известно, не баг кода.

## 5. Ограничения для Codex
- **Не меняй код** без отдельного подтверждения. Цель — отчёт.
- **Не коммить и не пушь.**
- **Не запускай** adb-команды на устройстве, не устанавливай APK и не трогай `/data/local/tmp`.
- Сборка для проверки: `./gradlew --offline :app:assembleDebug`. Тесты/линт сейчас не настроены как обязательные.
- Не выноси в отчёт секреты и личные данные из репозитория.

## 6. Формат ответа

Для каждой находки:

```
[severity] файл:строка — короткое описание
Сценарий: что делает пользователь/система и что происходит не так.
Почему это баг: ссылка на код или поведение.
Предложение: минимальная правка (без реализации).
Уверенность: высокая / средняя / низкая.
```

Уровни: **critical** (падение SystemUI/приложения, потеря данных, root-уязвимость), **high** (неверное поведение UI/настроек), **medium** (локализация, визуальный дефект), **low** (стиль, мелочи).

В конце отчёта:
- сколько находок по уровням;
- что проверено и не найдено проблем;
- что **не удалось проверить** без устройства (визуал, поведение Xposed-хуков, индикатор навигации).

Если находок нет — так и написать, с перечнем проверенных пунктов.
