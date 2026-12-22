# Vivo V2502DA: проверка установки APK

2026-12-08, по просьбе пользователя отключена системная проверка установки через ADB
(экран «Служба безопасности напоминает вам: Подождите...» при установке NeOrbit).

| Настройка | Было | Стало |
|---|---|---|
| `global verifier_verify_adb_installs` | `null` (не задано, по умолчанию включено) | `0` |
| `global package_verifier_enable` | `null` (не задано, по умолчанию включено) | `0` |

Вернуть как было:

```powershell
$adb = '$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe'
& $adb -s 10AG3D1GH1004PN shell settings delete global verifier_verify_adb_installs
& $adb -s 10AG3D1GH1004PN shell settings delete global package_verifier_enable
```

Если экран Vivo всё равно появляется, это собственная проверка «Службы безопасности»
(i Manager), её ключа в `settings` нет: отключается на телефоне в настройках безопасности
(проверка устанавливаемых приложений) и в параметрах разработчика («Проверять приложения при установке через USB»).
