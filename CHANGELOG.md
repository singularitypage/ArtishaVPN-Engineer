# Changelog

## Backend 2.4.1 — 23.12.2026

- Исправлен favicon сайта: зелёный значок заменён на официальный сине-голубой градиент Artisha СБП; версия в query-string сбросила immutable-кеш браузеров (включая error/legal шаблоны).

## 1.4.0 — 22.12.2026

- Бесшовное обновление: одна кнопка «Обновить приложение» → загрузка → проверка → установка.
- PackageInstaller Session вместо FileProvider/ACTION_VIEW: системное окно подтверждения без пути к APK.
- Статус-бар-уведомление с прогрессом загрузки/проверки/установки (UpdateStatusService) и приёмник статусов установки.
- Временный APK удаляется после передачи в сессию; разрешение на установку обрабатывается с автопродолжением.

## 1.3.0 — 22.12.2026

- Новый значок приложения: фирменная A с янтарным бейджем-гаечным ключом (adaptive, monochrome, legacy).
- S-UI: управление конфигами клиента — удалить все текущие, быстро выбрать протокол, применить новый набор inbound-конфигов.
- S-UI snapshot отдаёт inbounds и назначения inbounds клиента; API POST /api/admin/sui/clients/{id}/configs.
- Полный удалённый доступ к S-UI: сайт-редирект /admin/sui/launch с авто-сессией, Engineer WebView через /api/admin/sui/access.
- Сайт v2.4.0. Кнопки «Открыть S-UI панель» на обеих платформах.

## 1.2.0 — 22.12.2026

- Push-уведомления: вкладка «Уведомления» с бейджем, foreground polling-служба, системные уведомления Android.
- Глобальное окно новой заявки: «Одобрить без кода», «Одобрить и выдать код», «Отклонить заявку».
- Новые события: access_request, access_approved, access_rejected, access_code_issued, limits_changed, key_rotated, account_suspended, access_restored, role_changed, maintenance.
- API /api/notifications + read/read-all; approve-direct и reject-request; access_state=rejected.
- Сайт v2.3.0: центр уведомлений, браузерные Notification API, окно заявки, автоопрос статуса анкеты каждую секунду.

## Backend 2.2.1 — 22.12.2026

- Исправлено создание ключа у новых пользователей: убран ручной Host-заголовок в SuiService, из-за которого Go cookie jar терял s-ui cookie после успешного login (VPN core API did not create a session). Добавлен регрессионный тест.

## 1.1.0 — 22.12.2026

- S-UI live-консоль в Engineer: снимок клиентов, online, трафик, last_online, IP, лимиты и автосброс.
- Действия: enable/disable, сброс трафика, политика лимита IP и автосброса; поиск, фильтры и сортировка.
- Синхронизация S-UI ↔ сайт: ручная кнопка и фоновый sync каждые 120 секунд (volume/expiry → plan_gb/plan_expires_at).
- /api/me расширен S-UI метаданными; сайт v2.2.0 получил admin-панель S-UI.
- OTA-манифест v1.1.0 (versionCode 2) и новый APK SHA-256.

## 1.0.0 — 22.12.2026

- Переименовано в **ArtishaVPN Engineer**, новый applicationId `com.artisha.engineer` и отдельный репозиторий.
- Полный личный кабинет и панель разработчика.
- Добавлены OTA-обновления: GitHub Releases latest.json, авто-проверка, прогресс, SHA-256, проверка подписи, FileProvider, запрос разрешения и установка через системный installer.
- Мобильная авторизация Google (одноразовый deep-link ticket) и Telegram OTP.
