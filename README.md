# ArtishaVPN Engineer

Отдельное нативное Android-приложение — инженерный центр управления личным кабинетом Artisha VPN. Не является VPN-клиентом и не конфликтует с Artisha Connect / кабинетом:

- **Название:** ArtishaVPN Engineer
- **applicationId / namespace:** com.artisha.engineer
- **Версия:** 1.5.0 (versionCode 6)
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
- **Техподдержка (v1.5.0):** тикеты в личном кабинете сайта (описание, скриншот, точная дата и время), FAQ-бот, кнопка «Позови специалиста», анонимные ответы админов и раздел «Поддержка» в Engineer.

## S-UI синхронизация (v1.1.0)

- Экран админ-панели **S-UI** в Engineer и новая панель на сайте: живой снимок api/load — online, enabled/disabled, истёкшие, привязанные к сайту клиенты, трафик up/down, last_online, last_ip_count, лимит IP, автосброс, группа/описание.
- Поиск, фильтры (online / enabled / disabled / expired / linked / unlinked) и сортировка (трафик / имя / активность / ID).
- Действия над клиентом S-UI из обеих панелей: включить/выключить, сбросить трафик, изменить лимит IP и период автосброса. Все действия идут в аудит.
- Кнопка **«Синхронизировать с сайтом»** переносит volume/expiry из S-UI в поля plan_gb/plan_days/plan_expires_at пользователей; фоновая синхронизация — каждые 120 секунд. Результат: last sync, changed, total, online.
- Новые API: GET /api/admin/sui/snapshot, POST /api/admin/sui/sync, POST /api/admin/sui/clients/{id}/enable|reset-traffic|policy; /api/me key теперь отдаёт last_online, last_ip_count, limit_ip, ip_limit_mode, auto_reset, reset_days, next_reset.
- На сайте в профиле пользователя появилась строка S-UI активность / IP сейчас / лимит / автосброс.

## Уведомления и живые заявки (v1.2.0)

- Вкладка **«Уведомления»** с бейджем непрочитанных: новые заявки, одобрение, отказ, выдача кода, лимиты, перевыпуск ключа, приостановка/восстановление, роли и важные объявления.
- Глобальное большое окно новой заявки: **«Одобрить без кода»**, «Одобрить и выдать код», «Отклонить заявку». Работает из любого экрана, включая запуск приложения.
- Фоновая служба NotificationPollService (foreground service, specialUse) опрашивает /api/notifications каждые 1.5 с и показывает системные push-уведомления, когда приложение закрыто. В приложении опрос и проверка статуса анкеты — каждую секунду. Требуется разрешение Android 13+ POST_NOTIFICATIONS.
- Новые API: GET /api/notifications?after=, POST /api/notifications/{id}/read, POST /api/notifications/read-all, POST /api/admin/users/{id}/approve-direct, POST /api/admin/users/{id}/reject-request.
- Отказ сохраняет запись со статусом access_state=rejected (колонки rejected_at/rejected_by/rejection_reason) и отправляет пользователю уведомление; одобрение без кода сразу активирует аккаунт и выпускает VPN-ключ.
- Сайт v2.3.0: центр уведомлений (колокольчик), браузерные Notification API-уведомления, такое же окно заявки, кнопки «Одобрить без кода»/«Отклонить заявку» в списке, автоопрос /api/me каждую 1 секунду на экране ожидания.

## Конфиги S-UI и полный доступ к панели (v1.3.0)

- В снимке S-UI теперь приходят все inbound-конфиги: id, протокол, тег, порт, TLS, число клиентов. У клиента отображается, какие конфиги ему назначены.
- В админке Engineer и на сайте — окно **«Конфиги клиента»**: чекбоксы inbound-конфигов, быстрый выбор протокола, «Применить выбор» и подтверждение «Удалить все текущие конфиги». Пустой набор удаляет все конфиги клиента; можно создать новые с выбранным протоколом (VLESS/Trojan/Hysteria2/TUIC — те, что есть в S-UI).
- API: POST /api/admin/sui/clients/{id}/configs с {"inbound_ids":[4,2]} меняет конфиги клиента и сразу применяет их в S-UI.
- Сайт: кнопка «Открыть S-UI панель ↗» в админке (и в быстрых разделах) идёт на GET /admin/sui/launch. Сервер проверяет админ-сессию, создаёт свежую S-UI сессию, выставляет cookie s-ui для того же домена и редиректит в полную панель.
- Engineer: кнопка «Открыть S-UI панель» в панели разработчика вызывает GET /api/admin/sui/access, кладёт s-ui cookie в CookieManager WebView и открывает полную S-UI панель с автовходом внутри приложения (обновить/закрыть в шапке). Выход на сайте очищает cookie s-ui.
- Backend v2.4.0; UI изменён на обеих платформах.

## Бесшовное OTA-обновление (v1.4.0)

- Вместо выбора APK через FileProvider установка идёт через **PackageInstaller Session** — как в Discord: только системное подтверждение, без пути/местоположения файла.
- После нажатия «Обновить приложение» автоматически: скачивание → проверка SHA-256/подписи → передача в PackageInstaller → системное «Обновить». При отсутствии разрешения приложение открывает настройки и продолжает после возврата.
- `UpdateStatusService` (foreground, specialUse) показывает статус-бар: прогресс загрузки, проверка, установка, ожидание подтверждения.
- Временный APK после передачи в сессию удаляется. `FileProvider` и `update_file_paths.xml` удалены из обновления.
- `UpdateInstallReceiver` получает статусы сессии и ведёт состояние `INSTALLING → AWAITING_CONFIRMATION → INSTALLED / ERROR`.

## Техподдержка (v1.5.0, backend v2.5.1)

- В личном кабинете сайта — раздел **«Центр поддержки»**: список своих обращений, форма «Новое обращение» (тема, описание, скриншот PNG/JPG/WebP до 5 МБ), переписка, статусы и точные дата/время каждого сообщения (dd.MM.yyyy, HH:mm:ss).
- Вверху раздела — плашка: **«Система тикетов поддержки сейчас тестируется. Ответы на обращения не гарантируются.»**
- Первое обращение создаёт тикет и сразу отправляется администраторам (уведомление + строка в очереди) — без ожидания эскалации. Админ-раздел сайта и вкладка **«Поддержка»** в Engineer показывают очередь с первого сообщения.
- FAQ-бот отвечает первым: «Здравствуйте! Задайте вопрос, а я постараюсь на него дать ответы» и даёт методичный ответ по темам подключения, ключей/подписок, лимитов, скорости, входа, регистрации и т. п.
- После ответа бота доступна плашка **«Позови специалиста»** (также автоматически, если клиент написал «Позови оператора» / «Вопрос сложный»). Тикет помечается escalated, админам уходит отдельное уведомление.
- Ответы администраторов не раскрывают реальные имена/аватарки: author_name = **«Саша»** или **«Женя»**, author_role = **«Старший специалист»**. Публикуется анонимный цветной аватар-инициал.
- Engineer v1.5.0 (вкладка админки «Поддержка»): очередь тикетов, счётчики, просмотр скриншотов, поле ответа, закрытие/повторное открытие, автообновление каждые 7 секунд. Уведомления о тикетах открывают конкретный тикет.
- Автозакрытие: если тикет без ответа/активности **7 дней** (supportAutoCloseSeconds), фоновая задача закрывает его (status=closed, close_reason=auto_7d) и добавляет системное сообщение. Повторная запись в закрытый тикет не принимается — можно создать новое обращение.
- API: GET/POST /api/support/tickets, GET /api/support/tickets/{id}, POST .../{id}/messages, POST .../{id}/escalate, POST .../{id}/close, GET /api/support/messages/{id}/screenshot; админ: GET /api/admin/support/tickets, GET .../{id}, POST .../{id}/reply|close|reopen.
- Миграция БД: таблицы support_tickets и support_messages (screenshot BLOB, read_by_user/read_by_admin, escalated_at, closed_at, close_reason). Все запросы проверяют владельца тикета или роль администратора; скриншоты доступны только владельцу и админам.

## Сворачиваемые разделы админ-панели и галочка согласия (сайт v2.5.1)

- В панели разработчика каждый крупный блок получил кнопку **«Свернуть» / «Развернуть»** с анимированным шевроном и `aria-expanded`.
- Сворачиваются все блоки: «Сводка», Live-мониторинг, S-UI клиенты, «Важный баннер», «Мой доступ», приглашение, журнал событий, пользователи, приглашения и поддержка.
- Состояние каждого блока сохраняется в localStorage (artisha_admin_collapsed_v1) и переживает перезагрузку страницы. Свёрнутые разделы остаются компактными строками с заголовком и кнопкой «Развернуть».
- Чекбокс согласия в локальной регистрации теперь кастомный: градиентная галочка при включении, свечение, hover/focus-ring и подсветка всей строки; остаётся нативным `input[type=checkbox]` с required для доступности.

## OTA

Манифест: https://github.com/singularitypage/ArtishaVPN-Engineer/releases/latest/download/latest.json

```json
{
  "schema": 1,
  "versionName": "1.5.0",
  "versionCode": 6,
  "publishedAt": "2026-12-23T10:02:09Z",
  "notes": "• Поддержка в личном кабинете сайта: обращения, скриншот, точная дата и время каждого сообщения.\n• FAQ-бот отвечает на типовые вопросы; кнопка «Позови специалиста» передаёт тикет администраторам.\n• Engineer 1.5.0: раздел «Поддержка» в админке — очередь с первого сообщения, скриншоты, ответы, закрытие и повторное открытие.\n• Ответы специалистов анонимны: «Саша» или «Женя», «Старший специалист» — без настоящих имён и аватарок.\n• Тикеты без ответа 7 дней закрываются автоматически. Администраторы сразу получают уведомление о новом тикете и эскалации.",
  "apks": {
    "universal": {
      "url": "https://github.com/singularitypage/ArtishaVPN-Engineer/releases/download/v1.5.0/ArtishaVPN-Engineer-1.5.0.apk",
      "sha256": "9da8286571bcf7d907c03e4d85d5d3d6d1774cac133b34d7dde8c017f8f3bf86",
      "sizeBytes": 1762688
    }
  }
}
```

### Бесшовное обновление v1.4.0

1. При запуске (`AppState.bootstrap`) и вручную из «Профиль → Обновления приложения» запрашивает `latest.json` только по HTTPS (редиректы максимум 7 раз, лимит манифеста 64 КБ).
2. Сравнивает `versionCode` манифеста с `BuildConfig.VERSION_CODE`. Если версия не новее — состояние `UP_TO_DATE`.
3. Кнопка **«Обновить приложение»** запускает `downloadUpdate(autoInstall = true)`: загрузка идёт во внутреннюю папку, временный `.part` удаляется при ошибке.
4. `UpdateStatusService` показывает постоянное уведомление в статус-баре: прогресс скачивания, проверка SHA-256/подписи, установка и запрос системного подтверждения.
5. После скачивания проверяются размер, SHA-256, packageName, versionCode и пересечение сертификатов подписи.
6. Установка идёт через **PackageInstaller Session** (`MODE_FULL_INSTALL`): проверенный APK копируется в сессию `base.apk`, сессия коммитится с `PendingIntent`-приёмником статуса. Никакого `FileProvider`, `ACTION_VIEW` и выбора файла/пути нет.
7. Если Android требует разрешение «Установка неизвестных приложений» — открываются настройки, после возврата `MainActivity.onResume` продолжает установку автоматически.
8. При `STATUS_PENDING_USER_ACTION` показывается только обычное системное окно подтверждения «Обновить». После `STATUS_SUCCESS` приложение заменяется на месте. Временный APK удаляется сразу после передачи в сессию; установочных файлов для пользователя не остаётся.

**Как выпустить OTA-обновление:** поднять versionCode и versionName в `app/build.gradle.kts` → `assembleRelease` → посчитать SHA-256 APK → обновить `ota/latest.json` → создать GitHub Release с тегом (например v1.5.0), прикрепить APK и latest.json. URL «latest» всегда указывает на последний non-prerelease релиз.

## Сборка

Нужны JDK 17 и Android SDK 36. В `local.properties` укажите `sdk.dir`. В репозиторий не входят local.properties, keystore.properties и .jks — они остаются локально и игнорируются git.

```powershell
$env:GRADLE_USER_HOME="$PWD\..\.gradle-home"
.\gradlew.bat --offline --no-daemon assembleRelease
```

Результат: `app/build/outputs/apk/release/app-release.apk`. Готовый APK публикуется в GitHub Releases (см. ассеты релиза v1.5.0). Локальная копия для проверки — `dist/ArtishaVPN-Engineer-1.5.0.apk` (dist/ в .gitignore).

## Проверка

- Go backend v2.5.1: поддержка тикетов, бот, эскалация, autoclose, скриншоты; go test ./... и go vet ./...
- ApiClientLiveTest: реальный HTTPS (/api/status 2.5.1, auth methods, Telegram start/status, 401 без сессии).
- ApiClientSessionLiveTest: ticket → Set-Cookie → /api/me csrf → logout → 401.
- OtaManifestTest: валидный манифест, versionCode-сравнение, отказ для HTTP/bad SHA/пустого versionName, SHA-256 вектор.
- OtaLiveTest: живой GitHub latest.json → AVAILABLE при versionCode 0 и UP_TO_DATE при 6.
- CabinetScreensScreenshotTest + AdminSuiScreenshotTest + NotificationScreenshotTest + SupportAdminScreenshotTest: 13 Robolectric/Roborazzi скриншотов 412×915dp; docs/screenshots. SupportModelsTest: 2 теста. Всего 24 теста, 0 ошибок.
- assembleRelease, apksigner verify (v2), zipalign -c, aapt2 badging: package com.artisha.engineer, label ArtishaVPN Engineer.

APK SHA-256: 9da8286571bcf7d907c03e4d85d5d3d6d1774cac133b34d7dde8c017f8f3bf86 · 1 762 688 байт.

Скриншоты: [docs/screenshots](docs/screenshots) · новые: docs/screenshots/16-website-support-ticket.png, 17-website-support-escalation.png, 18-app-support-queue.png, 19-app-support-ticket.png, 20-admin-panels-collapsed.png, 21-onboarding-consent-checked.png.
