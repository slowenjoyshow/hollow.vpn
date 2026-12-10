<div align="center">

# hollow.vpn

**Android-клиент для VLESS, VMess, Trojan, Shadowsocks, SOCKS5 и AmneziaWG 2.0.**
Тактильный приборный интерфейс «Полый портал», 8 авторских тем, диагностика и управление сетью.

![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/release-v0.7.0-E6324B)
![License](https://img.shields.io/badge/license-Apache%202.0-blue)

</div>

## О проекте

`hollow.vpn` это лёгкий и быстрый VPN-клиент для Android, в котором не нужно вручную править конфиги. Вставляешь ссылку, подписку или файл, выбираешь сервер с минимальной задержкой и запускаешь туннель одним нажатием на диск «Полый портал».

Внутри работают проверенные открытые ядра: [Xray-core](https://github.com/XTLS/Xray-core), [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) и [amneziawg-android](https://github.com/amnezia-vpn/amneziawg-android).

## Что нового в 0.7.0

- **Новый интерфейс «Тактильный прибор»**: чёткие контуры `1dp`, табличный моноширинный шрифт (`tnum`) для телеметрии без дрожания цифр, диск подключения с 24 делениями и новая приборная нижняя панель.
- **Фирменные иконки «Полый портал»**: векторная адаптивная иконка лаунчера, монохромный слой Android 13+, плитка быстрых настроек, иконка уведомлений и собственный векторный набор `HollowIcons`.
- **8 авторских палитр**: `Hollow` (уголь + малиновый), `Signal` (оранжевый), `Phosphor` (осциллограф), `Cobalt` (телеметрия), `Brass` (латунь), `Mono` (графит), `Dynamic` (Material You) и `Custom` (свой оттенок). Полная поддержка тёмной, светлой и чистой AMOLED-темы, плюс 3 текстуры фона (`Чистый`, `Точки`, `Засвет`) и режим уменьшения анимаций.
- **Диагностика и телеметрия**: реальный журнал событий туннеля с копированием, локальная история завершённых сессий (сервер, длительность, трафик) и проверка внешнего IP с геолокацией через активный туннель.
- **Управление узлами**: поиск по имени и адресу, фильтры по протоколам, избранные серверы (закрепляются сверху), переименование, дублирование и экспорт обратно в ссылку или сырой конфиг.
- **Сеть и туннель**: выбор DNS-сервера (Cloudflare, Google, Quad9, AdGuard или свой), настройка MTU (`1280` / `1400` / `1500`), переключатели IPv6, обхода LAN и автопереподключения при смене узла.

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
app/src/main/java/app/glassvpn/
├── model/    парсеры ссылок и подписок, экспорт профилей, пинг, проверка IP, хранилище
├── ui/
│   ├── icons/   векторный набор HollowIcons
│   ├── screens/ Туннель, Серверы, Настройки, Раздельное туннелирование
│   └── theme/   8 авторских палитр, токены прибора, поверхности
├── vpn/      AppVpnService, движки (Xray, AmneziaWG, SOCKS5), логи, плитка шторки
└── MainActivity.kt
DESIGN.md     дизайн-система и обоснование решений
scripts/      загрузка и сборка нативных ядер
```

## Конфиденциальность

Приложение запрашивает только разрешения, необходимые VPN-клиенту: интернет, состояние сети, foreground-сервис и уведомления. Для списка приложений используется `<queries>` (без `QUERY_ALL_PACKAGES`), облачное резервное копирование отключено (`allowBackup=false`).

## Лицензия

[Apache 2.0](LICENSE).
