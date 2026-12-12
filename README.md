<p align="center">
  <img src="docs/neorbit-logo.png" width="160" alt="NeOrbit">
</p>

# NeOrbit

**Язык:** Русский | [English](README_EN.md)

LSPosed-модуль для устройств на базе **OriginOS 5 / OriginOS 6**: расширяет возможности системы и добавляет кастомизацию интерфейса. Основан на [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) от **NeFaniZzz**.

> Статус: `0.1.0 beta` (некоторые экспериментальные функции помечены в приложении как нестабильные).

## Возможности

### Dynamic Island (Origin Island / SuperX)
- **Сторонние плееры**: музыка из сторонних плееров в Dynamic Island, на экране блокировки и AOD (`Spotify`, `Yandex Music`, `VK` и др.).
- **Лайк в Yandex Music**: кнопка «Нравится» в острове работает с Яндекс Музыкой и синхронизируется с состоянием лайка в приложении.
- **3D-переворот обложки**: анимация переворота обложки трека.
- **Прогресс загрузок**: загрузки из браузеров, Google Play и менеджеров загрузок.
- **Системные события**: фонарик с выключением в одно касание, FlashCharge, подключение TWS-наушников с уровнем заряда, индикаторы камеры и микрофона.
- **Уведомления в острове**: таймеры и секундомеры, VoIP-звонки, такси и доставка, SMS OTP-коды с копированием по тапу.
- **Визуальная кастомизация**: кольцо прогресса, свечение граней острова, фоновое переливание и фон развёрнутой карточки.

### Google Search и Circle to Search
- Запуск **Circle to Search** удержанием Home, нижней полосы жестов или плиткой в шторке.
- Разблокировка Live Translate в Circle to Search.
- Вызов **Google Assistant / Gemini** удержанием кнопки питания.

### Центр управления, шторка и меню питания
- **PowerMenu++**: расширенное меню питания с 4-м слайдером.
- **CenterMenu++**: быстрое переключение 144 Гц (в том числе через QS-тайл) и параметры сенсора / MEMC.
- **Шторка и статус-бар**: радиус размытия шторки и центра управления, секунды в часах статус-бара.

### Кастомизация системы
- **NeThemes**: установка локальных тем `.itz` / `.zip` с выборочными компонентами и историей тем.
- **Фоны приложений**: пользовательский фон в Настройках, Контактах, Звонилке, InCallUI и Сообщениях.
- **Шрифт системы**: замена из `.ttf` / `.otf` с предпросмотром и историей.
- **О телефоне**: кастомный баннер и подмена характеристик устройства.

### Root Actions
- **Soft Reboot** (перезапуск Android runtime без полной перезагрузки), перезапуск `SystemUI` и музыкального виджета.

## Установка и требования

### Что нужно

- Устройство Vivo / iQOO на **OriginOS 5** (Android 15) или **OriginOS 6** (Android 16). Модуль собран под системные приложения Vivo (`com.vivo.systemuiplugin`, `com.bbk.launcher2` и др.), на других прошивках работать не будет.
- **Root** с поддержкой Zygisk: Magisk (встроенный Zygisk) либо KernelSU / APatch с отдельным Zygisk-модулем (NeoZygisk, ReZygisk или Zygisk Next). Для root нужен разблокированный загрузчик.
- **Vector** (бывший JingMatrix/LSPosed) в качестве Xposed-фреймворка.

### Какой LSPosed выбрать

| Версия | Android | Статус |
|---|---|---|
| Оригинальный LSPosed (`LSPosed/LSPosed`) | 8.1 – 14 | Не поддерживается, последний релиз v1.9.2 (октябрь 2023). **Для OriginOS 5 и 6 не подходит.** |
| **Vector** (`JingMatrix/Vector`, бывший `JingMatrix/LSPosed`) | 8.1 – 17 | Развивается. Поддержка Android 16 заявлена с v1.10.2, Android 17 добавлена в v2.1. |

Отдельного «другого метода» для Android 15 и 16 нет: механизм тот же (Zygisk + Vector), нужна лишь актуальная сборка Vector. Riru-версии больше не используйте.

### Порядок установки

1. Разблокируйте загрузчик и получите root (Magisk, KernelSU или APatch).
2. Включите Zygisk: в Magisk это переключатель в настройках. В KernelSU / APatch установите NeoZygisk, ReZygisk или Zygisk Next. Не включайте две Zygisk-реализации одновременно.
3. Установите последний стабильный релиз **Vector** как Zygisk-модуль и перезагрузите телефон.
4. Установите APK NeOrbit и включите модуль в менеджере Vector.
5. В области применения (Scope) отметьте системные пакеты: `android`, `com.android.systemui`, `com.vivo.systemuiplugin`, `com.vivo.upslide`, `com.bbk.launcher2`, `com.vivo.musicwidgetmix`, `com.vivo.aod`, `com.android.settings`, `com.google.android.googlequicksearchbox` и др. Для системных приложений может понадобиться включить показ системных приложений.
6. Перезагрузите телефон или выполните Soft Reboot, затем откройте **NeOrbit** и настройте нужные модули.

Root также нужен для части функций: темы, 144 Гц, перезапуск системных сервисов. Если в KernelSU / BakaSU включено «Размонтировать модули», для модулей с хуками в приложениях (например, тексты песен Яндекс Музыки) его нужно выключить.

> Совместимость с конкретными сборками OriginOS 5 и 6 проверена не на всех устройствах: хуки используют внутренние классы Vivo, которые могут меняться между обновлениями. Если что-то не работает, откройте issue с логом LSPosed / Vector.

Языки интерфейса: русский, английский, вьетнамский.

## Сборка из исходников

Проект собирается как один APK-модуль (`:app`).

```bash
./gradlew assembleDebug
```

Нужны Android SDK (platform 37, build-tools 35) и JDK 17. Путь к SDK задаётся в `local.properties`: `sdk.dir=...`.

## Автор и происхождение

- **NeFaniZzz** — автор исходного проекта [NeOrigin](https://github.com/NeFaniZzz/NeOrigin), на базе которого сделан NeOrbit.
- **qoroxanov (Murodbek)** — автор NeOrbit: переработанный интерфейс, остров, Liquid Glass, навигация и транспорт СНГ, мессенджеры, тексты песен, живое стекло OriginOS 7.

## Благодарности

- **NeFaniZzz** — NeOrigin.
- **Kyant0** — [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) (Apache-2.0).
- **Автор OriginOS Studio** — спецификация «живого стекла» OriginOS 7 (виджеты и док). Использована только спецификация, код Студии не использовался.
- overrtech, NeFaniZzz, ProjectEVA02, ChihHreka, oosthemes, iqoofurry, a3xagon — помощь и идеи.
- Тестировщики: ChihHreka, Aromat4chai.

## Участие

См. [CONTRIBUTING.md](CONTRIBUTING.md). Сторонние компоненты — в [NOTICE](NOTICE).

## Лицензия

NeOrigin Non-Commercial License, см. [LICENSE](LICENSE). Производная работа обязана указывать NeOrigin и NeFaniZzz и не может использоваться в коммерческих целях. Название, товарные знаки vivo, OriginOS, Яндекс, 2ГИС и др. принадлежат их владельцам; проект неофициальный.

---

NeOrbit сделан на базе [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) от **NeFaniZzz**. Эффекты Liquid Glass — из [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) от **Kyant0** (Apache-2.0, [текст лицензии](third_party/AndroidLiquidGlass-LICENSE.txt)).
