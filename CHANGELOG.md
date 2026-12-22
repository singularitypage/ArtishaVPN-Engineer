# Changelog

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
