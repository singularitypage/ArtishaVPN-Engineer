# ArtishaVPN Engineer

Отдельное нативное Android-приложение — инженерный центр управления личным кабинетом Artisha VPN. Не является VPN-клиентом и не конфликтует с Artisha Connect / кабинетом:

- **Название:** ArtishaVPN Engineer
- **applicationId / namespace:** com.artisha.engineer
- **Версия:** 1.1.0 (versionCode 2)
- **Минимальная ОС:** Android 7.0 (API 24) · target/compile SDK 36
- **Стек:** Kotlin 2.1.21, Jetpack Compose (BOM 2025.05.01), Material 3, Manrope
- **Репозиторий:** https://github.com/singularitypage/ArtishaVPN-Engineer
- **Подпись:** release-ключ ArtishaVPN (RSA-4096, APK Signature Scheme v2)
- **OTA:** GitHub Releases → latest.json → APK с проверкой размера, SHA-256, package, versionCode и сертификата

## Возможности

- Авторизация Google OAuth (системный браузер, deep link artishacabinet://auth, одноразовый ticket) и Telegram OTP через @artishavpn_bot.
- Онбординг: настоящее имя, согласие, одноразовый код активации; состояния awaiting/suspended.
- Кабинет: трафик, остаток, срок, прогресс, здоровье узла, S-UI ping и протоколы.
- Мой ключ: QR, ссылка подписки, VLESS/Trojan/TUIC/Hysteria2 URI, копирование, шеринг, перевыпуск.
- Профиль: аватар (центр-кроп 512×512), данные аккаунта, тариф, документы, поддержка, выход.
- Панель разработчика: сводка, пользователи (код, лимиты, роли, пауза, удаление, перевыпуск, ручное создание), приглашения, аудит, live-мониторинг S-UI и управление ядром, «Важный баннер».
- **OTA-обновления:** автопроверка при старте, ручная проверка, прогресс загрузки, проверка целостности и подписи, системный установщик Android.

## S-UI синхронизация (v1.1.0)

- Экран админ-панели **S-UI** в Engineer и новая панель на сайте: живой снимок api/load — online, enabled/disabled, истёкшие, привязанные к сайту клиенты, трафик up/down, last_online, last_ip_count, лимит IP, автосброс, группа/описание.
- Поиск, фильтры (online / enabled / disabled / expired / linked / unlinked) и сортировка (трафик / имя / активность / ID).
- Действия над клиентом S-UI из обеих панелей: включить/выключить, сбросить трафик, изменить лимит IP и период автосброса. Все действия идут в аудит.
- Кнопка **«Синхронизировать с сайтом»** переносит volume/expiry из S-UI в поля plan_gb/plan_days/plan_expires_at пользователей; фоновая синхронизация — каждые 120 секунд. Результат: last sync, changed, total, online.
- Новые API: GET /api/admin/sui/snapshot, POST /api/admin/sui/sync, POST /api/admin/sui/clients/{id}/enable|reset-traffic|policy; /api/me key теперь отдаёт last_online, last_ip_count, limit_ip, ip_limit_mode, auto_reset, reset_days, next_reset.
- На сайте в профиле пользователя появилась строка S-UI активность / IP сейчас / лимит / автосброс.

## OTA

Манифест: https://github.com/singularitypage/ArtishaVPN-Engineer/releases/latest/download/latest.json

```json
{
  "schema": 1,
  "versionName": "1.1.0",
  "versionCode": 2,
  "publishedAt": "2026-12-22T03:59:06Z",
  "notes": "• S-UI: живой снимок клиентов — online, трафик up/down, последняя активность, IP, лимит и автосброс.\n• Управление из Engineer: включить/выключить клиента, сбросить трафик, настроить лимит IP и автосброс.\n• Синхронизация S-UI с базой сайта: автоматически и по кнопке; в «Моём ключе» — активность и лимиты.\n• Сайт v2.2.1: новая админ-панель S-UI с поиском, фильтрами и действиями.",
  "apks": {
    "universal": {
      "url": "https://github.com/singularitypage/ArtishaVPN-Engineer/releases/download/v1.1.0/ArtishaVPN-Engineer-1.1.0.apk",
      "sha256": "dfb26d312a50432b50b1551c9f8148967f58a3e226b1c3b044c56a097fc5b3ff",
      "sizeBytes": 1657564
    }
  }
}
```

Алгоритм в `com.artisha.engineer.ota.AppUpdater`:

1. При запуске (`AppState.bootstrap`) и вручную из «Профиль → Обновления приложения» запрашивает latest.json только по HTTPS (редиректы максимум 7 раз, лимит манифеста 64 КБ).
2. Сравнивает versionCode манифеста с BuildConfig.VERSION_CODE. Если версия не новее — состояние UP_TO_DATE.
3. Скачивает APK во внутреннюю папку `filesDir/updates/` с прогрессом; временный `.part` удаляется при ошибке.
4. Проверяет размер, SHA-256, packageName, versionCode и пересечение сертификатов подписи с установленным приложением.
5. Состояние READY_TO_INSTALL. Установка — только через системный Package Installer (ACTION_VIEW + FileProvider), с запросом разрешения «Установка неизвестных приложений» на Android 8+. После возврата из настроек MainActivity.onResume продолжает установку.
6. Откат и молчаливая установка не выполняются. Пользователь всегда подтверждает установку в Android.

**Как выпустить OTA-обновление:** поднять versionCode и versionName в `app/build.gradle.kts` → `assembleRelease` → посчитать SHA-256 APK → обновить `ota/latest.json` → создать GitHub Release с тегом (например v1.0.1), прикрепить APK и latest.json. URL «latest» всегда указывает на последний non-prerelease релиз.

## Сборка

Нужны JDK 17 и Android SDK 36. В `local.properties` укажите `sdk.dir`. В репозиторий не входят local.properties, keystore.properties и .jks — они остаются локально и игнорируются git.

```powershell
$env:GRADLE_USER_HOME="$PWD\..\.gradle-home"
.\gradlew.bat --offline --no-daemon assembleRelease
```

Результат: `app/build/outputs/apk/release/app-release.apk`. Готовый APK публикуется в GitHub Releases (см. ассеты релиза v1.1.0). Локальная копия для проверки — `dist/ArtishaVPN-Engineer-1.1.0.apk` (dist/ в .gitignore).

## Проверка

- Go backend v2.2.1: мобильные auth endpoints и CSRF в production; go test ./... и go vet ./...
- ApiClientLiveTest: реальный HTTPS (status 2.2.1, auth methods, Telegram start/status, 401 без сессии).
- ApiClientSessionLiveTest: ticket → Set-Cookie → /api/me csrf → logout → 401.
- OtaManifestTest: валидный манифест, versionCode-сравнение, отказ для HTTP/bad SHA/пустого versionName, SHA-256 вектор.
- OtaLiveTest: живой GitHub latest.json → AVAILABLE при versionCode 0 и UP_TO_DATE при 2.
- CabinetScreensScreenshotTest + AdminSuiScreenshotTest: 9 Robolectric/Roborazzi скриншотов 412×915dp; docs/screenshots.
- assembleRelease, apksigner verify (v2), zipalign -c, aapt2 badging: package com.artisha.engineer, label ArtishaVPN Engineer.

APK SHA-256: `dfb26d312a50432b50b1551c9f8148967f58a3e226b1c3b044c56a097fc5b3ff` · 1 657 564 байт.

Скриншоты: [docs/screenshots](docs/screenshots) · сайт: docs/screenshots/10-website-sui-console.png.
