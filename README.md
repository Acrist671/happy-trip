# Happy Trip

Планировщик поездок с друзьями. Создай поездку, пригласи участников и собери общий план по дням.

## Что умеет приложение

- Создание и редактирование поездок, приглашения по ссылке и список участников.
- Идеи с описанием, ссылкой и примерной стоимостью, комментарии и голосование.
- Расписание в часовом поясе поездки с проверкой пересечений. Голосование за запланированную идею закрывается и снова открывается после удаления идеи из расписания.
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

## Тесты бэкенда

Понадобятся JDK 21 и Docker. Запусти PostgreSQL из Compose и выполни тесты через Gradle Wrapper из корня проекта.

```powershell
docker compose up -d postgres
.\gradlew.bat test
```

На Linux и macOS используй `./gradlew test`. Сценарии API покрывают вход, поездки и права доступа, приглашения, идеи и расписание. HTML-отчёт после прогона находится в `build/reports/tests/test/index.html`.
