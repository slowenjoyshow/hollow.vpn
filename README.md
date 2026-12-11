<div align="center">

# hollow.vpn

**Android-клиент для VLESS, VMess, Trojan, Shadowsocks, SOCKS5 и AmneziaWG 2.0.**
Тактильный приборный интерфейс «Полый портал», 8 авторских тем, диагностика и управление сетью.

![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/release-v0.8.0-E6324B)
![License](https://img.shields.io/badge/license-Apache%202.0-blue)

</div>

## О проекте

`hollow.vpn` это лёгкий и быстрый VPN-клиент для Android, в котором не нужно вручную править конфиги. Вставляешь ссылку, подписку или файл, выбираешь сервер с минимальной задержкой и запускаешь туннель одним нажатием на диск «Полый портал».

Внутри работают проверенные открытые ядра: [Xray-core](https://github.com/XTLS/Xray-core), [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) и [amneziawg-android](https://github.com/amnezia-vpn/amneziawg-android).

## Что нового в 0.8.0

- **Новый знак «Hollow Prism» и полный комплект иконок**: архитектурная разомкнутая призма с полым каналом и малиновым ядром, растровые `mipmap-mdpi..xxxhdpi` (`ic_launcher` и `ic_launcher_round`), адаптивный вектор, монохром Android 13+, плитка шторки и статус-бар.
- **QR-сканер и генератор QR**: сканирование камерой или со скриншота из галереи, а также генерация QR-кода для передачи любого профиля на другое устройство.
- **Правила маршрутизации Xray**: пресеты «Обход сайтов и IP РФ» (`geoip:ru` + `geosite:category-ru`), «Блокировка рекламы» (`geosite:category-ads-all`) и списки своих прямых/заблокированных доменов.
- **Auto-Failover и тест скорости**: автоматическое переключение на живой резервный узел при обрыве туннеля и 3.5-секундный тест скорости загрузки прямо с главного экрана.
- **Виджет на рабочий стол (`2x1` / `4x1`) и квота подписок**: парсинг `subscription-userinfo` (`upload`, `download`, `total`, `expire`) с отображением остатка трафика и срока в списке серверов, на главном экране и в виджете.
- **LAN Proxy Share**: раздача VPN по локальной сети Wi-Fi (SOCKS5 `:10808` + HTTP `:10809` на `0.0.0.0`) с показом и копированием локального IP телефона.
- **Редактор профилей внутри приложения**: правка VLESS, VMess, SOCKS5, AmneziaWG `.conf` и Xray JSON (с валидацией синтаксиса) без переимпорта.
- **Резервная копия и массовый экспорт**: сохранение и восстановление всех профилей, подписок, маршрутизации и темы в `.json`, плюс массовый экспорт локальных профилей в буфер или `.txt`.
- **Импорт по системному Intent и выбор уведомления**: открытие ссылок (`vless://`, `vmess://`, `trojan://`, `ss://`, `socks5://`, `vpn://`) и файлов (`.conf`, `.vpn`, `.json`) прямо из Telegram, а также диалог выбора уведомления о статусе при первом запуске VPN.
- **Гибкий интерфейс**: 8 авторских палитр (`Hollow`, `Signal`, `Phosphor`, `Cobalt`, `Brass`, `Mono`, `Material You`, `Custom`), выбор модуля подключения (**Диск** или **Тумблер**), плотность (**Компактный** / **Стандарт**), быстрый переключатель тёмной/светлой темы в шапке и 3 текстуры фона.

## Возможности

### Протоколы

| Протокол | Детали |
|---|---|
| VLESS | Reality, TLS, транспорты tcp, ws, grpc, h2, httpupgrade, xhttp |
| VMess | tcp, ws, grpc, h2, TLS |
| Trojan | импорт по `trojan://` |
| Shadowsocks | импорт по `ss://` |
| SOCKS5 | подключение напрямую к своему прокси |
| AmneziaWG | включая 2.0 (диапазоны H1-H4, S3/S4, I1-I5) |
| Xray JSON | произвольный конфиг Xray целиком |

### Импорт и подписки

- Ссылки `vless://`, `vmess://`, `trojan://`, `ss://`, `socks5://`
- Конфиги Xray (JSON) и AmneziaWG (`[Interface]` / `[Peer]`)
- Ключи и файлы AmneziaVPN (`vpn://`, `.vpn`)
- Подписки по `https://`: base64, обычный список и JSON-массив
- Файлы `.conf`, `.json`, `.txt`, `.vpn`
- Группировка по подпискам, автообновление по `profile-update-interval`, выбор совместимого User-Agent (`hollow.vpn`, `Happ`, `v2rayNG`, `v2RayTun` или свой) и копирование HWID в одно касание

### Серверы, сеть и маршрутизация

- TCP-пинг до каждого сервера, сортировка по задержке, кнопка «Лучший» и замер реальной задержки через туннель
- Таймер сессии, счётчики входящего/исходящего трафика и 60-секундный график скорости
- Проверка внешнего IP через активный туннель
- Раздельное туннелирование по приложениям («Обход» или «Только») для всех протоколов, включая AmneziaWG
- Плитка быстрых настроек в шторке и живое уведомление с трафиком и кнопкой отключения

## Архитектура

```text
VLESS / VMess / Trojan / SS / Xray:
  телефон -> TUN -> hev-socks5-tunnel -> Xray (127.0.0.1:10808) -> сервер

SOCKS5:
  телефон -> TUN -> hev-socks5-tunnel -> твой SOCKS5-прокси

AmneziaWG:
  телефон -> amneziawg-android (встроенный VpnService) -> сервер
```

Xray запускается отдельным процессом из официального бинарника, исключая конфликт Go-рантаймов с AmneziaWG. Сам клиент исключён из туннеля, поэтому обновления подписок и TCP-пинг идут напрямую.

## Установка

Скачай готовый APK из раздела [Releases](https://github.com/slowenjoyshow/hollow.vpn/releases) и установи на устройство с Android 10+.

## Сборка из исходников

**Требования:** Android Studio Ladybug+ (или Gradle 8.9 + JDK 17), Android SDK, `curl`, `unzip`. Для AmneziaWG дополнительно `git`, `make`, `flock` и доступ в интернет.

```bash
git clone https://github.com/slowenjoyshow/hollow.vpn.git
cd hollow.vpn

# 1. hev-socks5-tunnel (AAR), Xray-core (arm64-v8a, x86_64), geoip.dat и geosite.dat
./scripts/fetch-natives.sh

# 2. AmneziaWG 2.0 (собирается один раз в app/libs/amneziawg-tunnel.aar)
./scripts/build-awg.sh

# 3. Релизная сборка (быстрее отладочной за счёт R8 и профилей Compose)
./gradlew assembleRelease
```

Поддерживаемые архитектуры: `arm64-v8a` и `x86_64`.

## Стек

- Kotlin 2.0, Jetpack Compose, Material 3
- ViewModel, Coroutines, DataStore, kotlinx.serialization
- `minSdk 29`, `targetSdk 35`

## Структура проекта

```text
app/src/main/java/hollow/rukiawaabw/
├── model/    парсеры, экспорт, QR, резервные копии, пинг, тест скорости, проверка IP, хранилище
├── ui/
│   ├── icons/   векторный набор HollowIcons (Hollow Prism)
│   ├── screens/ Туннель, Серверы, Редактор профиля, Настройки, Раздельное туннелирование
│   └── theme/   8 авторских палитр, токены прибора, поверхности
├── vpn/      AppVpnService (Auto-Failover, логи), движки (Xray, AmneziaWG, SOCKS5), плитка шторки
├── widget/   тактильный виджет рабочего стола HollowWidgetProvider (2x1 / 4x1)
└── MainActivity.kt
DESIGN.md     дизайн-система и обоснование решений
scripts/      загрузка и сборка нативных ядер
```

## Конфиденциальность

Приложение запрашивает только разрешения, необходимые VPN-клиенту: интернет, состояние сети, foreground-сервис и уведомления. Для списка приложений используется `<queries>` (без `QUERY_ALL_PACKAGES`), облачное резервное копирование отключено (`allowBackup=false`).

## Лицензия

[Apache 2.0](LICENSE).
