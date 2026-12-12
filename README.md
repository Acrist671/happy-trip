# Happy Trip

Планировщик поездок с друзьями. Создай поездку, пригласи участников и собери общий план по дням.

## Что умеет приложение

- Создание и редактирование поездок, приглашения по ссылке и список участников.
- Идеи с описанием, ссылкой и примерной стоимостью, комментарии и голосование.
- Расписание в часовом поясе поездки с проверкой пересечений. Голосование за запланированную идею закрывается и снова открывается после удаления идеи из расписания.
- Отдельные мероприятия с приглашениями и необязательной точкой на карте.
- Выход из поездки и передача роли организатора. Если организатор остался один, он может удалить поездку.

## Стек

- Бэкенд — Java 21, Spring Boot, Spring Security и Spring Data JPA.
- База данных — PostgreSQL 17, миграции Flyway.
- Фронтенд — React, TypeScript и Vite.
- Тесты API — JUnit и MockMvc. Локальный запуск — Docker Compose и Nginx.

## Запуск через Docker Compose

Понадобится Docker с Compose. При первом запуске создай файл `.env` в корне проекта и задай параметры локальной базы. Для существующей базы используй её текущие учётные данные.

```dotenv
POSTGRES_USERNAME=happy_trip
POSTGRES_PASSWORD=happy_trip_local
POSTGRES_URL=jdbc:postgresql://postgres:5432/happy_trip
```

Из корня проекта запусти сборку и контейнеры.

```powershell
docker compose up -d --build
```

- Интерфейс — [http://localhost:3000](http://localhost:3000).
- Базовый адрес API для Postman — `http://localhost:8080/api/v1`.

Flyway применяет миграции при запуске Spring Boot. Ссылки-приглашения с `localhost` открываются на том компьютере, где запущено приложение.

## Карта мероприятия

Чтобы включить карту, укажи действующий браузерный ключ [Яндекс Tiles API](https://yandex.ru/maps-api/docs/tiles-api/quickstart.html) в переменной `VITE_YANDEX_TILES_API_KEY` в корневом `.env` и пересобери фронтенд командой `docker compose up -d --build frontend`. При запуске через Vite укажи переменную в `frontend/.env.local` и перезапусти Vite.

Бесплатный тариф Tiles API позволяет получать тайлы с активным ключом и поддерживает до 30 запросов в секунду. Ключ доступен браузеру. Если в настройках ключа доступно ограничение по HTTP Referer, можно указать хост без протокола и порта. Для `http://localhost:3000` это `localhost`. [Тариф Tiles API](https://yandex.ru/maps-api/products/tiles-api) · [Настройка ограничений](https://yandex.ru/maps-api/docs/tiles-api/limit.html)

Если карта отображает ошибку, а запрос к `tiles.api-maps.yandex.ru` возвращает `403`, проверь, что ключ активен и относится к продукту **Tiles API**. Активация нового ключа занимает до 15 минут. Если настроено ограничение по HTTP Referer, проверь разрешённый хост. При замене ключа в `.env` нужна пересборка фронтенда. [Быстрый старт](https://yandex.ru/maps-api/docs/tiles-api/quickstart.html) · [Коды ошибок](https://yandex.ru/maps-api/docs/tiles-api/response.html)

Без ключа мероприятия работают с текстовым полем «Место», а для ранее сохранённой точки доступна ссылка «Открыть в Яндекс Картах».

## Тесты бэкенда

Понадобятся JDK 21 и Docker. Запусти PostgreSQL из Compose и выполни тесты через Gradle Wrapper из корня проекта.

```powershell
docker compose up -d postgres
.\gradlew.bat test
```

На Linux и macOS используй `./gradlew test`. Сценарии API покрывают вход, поездки и права доступа, приглашения, идеи и расписание. HTML-отчёт после прогона находится в `build/reports/tests/test/index.html`.
