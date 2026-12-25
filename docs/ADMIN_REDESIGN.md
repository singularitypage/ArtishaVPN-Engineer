# Инженерное меню в стиле мобильного админа официального сайта

Дата: 25.12.2026. Версия приложения не менялась: **Engineer 1.10.0 (versionCode 15)**.

## Что изменилось

- **Верхняя панель**: фиксированная шапка 64dp в стиле `.site-head` — градиентный знак со щитом и терминалом, словесный логотип «Artisha СБП», кнопка обновления и круглый аватар.
- **Строка навигации**: «Администрирование / Artisha СБП» и secure-tag «Администратор · глобальный обзор» с тонкой линией снизу (`.app-topline`).
- **Hero**: kicker с ведущей чертой «Глобальная статистика», двухцветный заголовок «Панель разработчика.» (#84DCFF на второй части), подзаголовок и status-terminal (`.status-terminal`) с VPN-ядром, S-UI API, ролью, версией `BuildConfig.VERSION_NAME` и временем снимка.
- **Быстрая навигация**: `LazyRow` с тегом `admin-section-tabs` и `selectable`-ролью сохранены без изменений; пилюли оформлены как `.admin-quick-nav`, активная — градиентом `.btn-primary`. Логика авто-прокрутки и единственного выбранного таба осталась прежней.
- **Обзор**: шесть стеклянных stat-плиток 2×3 (`.stat-grid article` на мобильном брейкпоинте) и журнал «Последние действия» в панели с кодом `A2`.
- **Люди / Инвайты / Live / Баннер**: панели с `panel-kicker` и mono-кодом (`A3`, `A4`, `L0`, `L1`), заголовками 22sp, описаниями 12.5sp, стеклянными кнопками `.btn-glass`, primary-градиентом `.btn-primary` и danger-стилем `.btn-danger`. Все API-действия, подтверждения, валидации и тексты ошибок сохранены.
- **S-UI / Поддержка / Клиенты**: общие admin-токены подключены через `ProvideAdminSkin`; заголовки получили коды `L2`, `H1`, `L3`, счётчики-плитки и чипы фильтров переведены на общую палитру.
- **Диалоги** тарифа, тестовой подписки, лимитов, создания пользователя и приглашения используют `AdminDialogCard`; копирование секрета, маскирование ссылки и sensitive-clipboard не менялись.

Скин ограничен `CompositionLocal LocalAdminSkin`: ветки в общих примитивах (`GlassCard`, `MetricTile`,
`Pill`, `PrimaryButton`, `SecondaryButton`, `TinyIconButton`, `SectionLine`, `InfoBanner`, `AppField`,
`Eyebrow`) включаются только внутри `ProvideAdminSkin`. Экраны кабинета, ключа, уведомлений, профиля и
авторизации остались прежними — это подтверждается неизменившимися скриншотами вне админки.

## Источник стиля (только чтение)

- `artishavpn-go/templates/index.gohtml`: `.site-head`/`.brand`, `#view-admin` (`.app-topline`, `.cab-head`, `.admin-quick-nav`, `.stat-grid`, `.panel`, `.panel-top`, `.ops-tile`).
- `artishavpn-web/static/app.css`: `:root`-переменные; `.site-head`, `.kicker`, `.app-frame`, `.app-title`, `.status-terminal`, `.admin-quick-nav` (≤900/680px), `.stat-grid article` (≤680px: `1fr 1fr`, padding `15px 14px`, radius 16px, число 33px), `.panel` (radius 20px, padding `22px 18px`), `.btn-primary`, `.btn-glass`, `.btn-danger`, `.ops-tile`, `.sui-stat`, `.audit-row`.

## Токены

| Назначение | Значение |
|---|---|
| Фон приложения | `#07111F` (`Ab.bg`, совпадает с `--bg`) |
| Верхняя панель | `#07111F` @ 95%, нижняя линия `rgba(183,216,255,.13)` |
| Стекло панели/плитки | градиент `#132741`→`#0C1D31`, прозрачность 0.70–0.65 |
| Обводка | `rgba(183,216,255,.13)` / усиленная `.23` |
| Kicker | `#79D4FF`; panel-kicker `#7EABCA`; mono-код `#668EAB` |
| Акцент заголовка | `#84DCFF` |
| Числа статистики | `#81DCFF`, `#FFD07C`, `#B4B0FF`, `#7CEDBD` |
| Primary-градиент | `#5BC9FF` → `#4A8DFF`, текст `#061526` |
| Danger | фон `#431C2B`, обводка `#7E394A`, текст `#FFD4D9` |
| Радиусы | панель 20dp, плитка 16dp, пилюля 50%, кнопка 13–14dp, поле 12dp |

## Проверка

- `gradlew.bat :app:testDebugUnitTest --offline --console=plain`: **54 теста, 53 прошли, 1 падал и до изменений** — `OtaLiveTest.githubReleaseManifestIsLiveAndCompareWorks` (live-тест ждёт версию `1.9.1`, а GitHub отдаёт `1.10.0`; к UI-редизайну отношения не имеет).
- Целевые прогоны `AdminPanelUiTest`, `AdminPanelScreenshotTest`, `AdminSuiScreenshotTest`, `SupportAdminScreenshotTest`, `CabinetScreensScreenshotTest` — успешно.
- Новые тесты: `adminRootShowsOfficialSiteHeaderHeroAndStatusTerminal`, `adminOverviewAuditScreenshot`, `adminLiveTabScreenshot`, `adminOverviewOnNarrowPhoneScreenshot`.
- Скриншоты в `docs/screenshots`: обновлены `07-admin-overview.png`, `09-admin-sui.png`, `15-support-admin-queue.png`, `16-support-admin-detail.png`, `17-admin-users.png`, `18-admin-plan-dialog.png`, `19-admin-test-subscription.png`, `20-admin-tabs-banner.png`; добавлены `25-admin-overview-audit.png`, `26-admin-live.png`, `27-admin-overview-360dp.png` (проверка узкого экрана 360dp — заголовок переносится на две строки без обрезки).
