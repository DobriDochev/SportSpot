# SportSpot backend

Backend приложението е Spring Boot модулен монолит, който се изгражда с Gradle Wrapper. Изисква JDK 22 и достъп до PostgreSQL. При първото изпълнение Gradle изтегля дистрибуцията и зависимостите.

## PostgreSQL

Създайте отделна база `sportspot` за локална разработка. Потребителят на приложението трябва да може да създава обекти в схемата и да изпълни Flyway миграциите. Първата миграция използва разширенията `pgcrypto` и `btree_gist`. Ако потребителят на приложението няма право да ги създаде, администраторът трябва предварително да ги активира в същата база.

Задайте следните променливи в PowerShell преди стартиране. Въведете паролата за локалната база при подканването.

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/sportspot"
$env:SPRING_DATASOURCE_USERNAME = "sportspot"
$env:SPRING_DATASOURCE_PASSWORD = [System.Net.NetworkCredential]::new("", (Read-Host "PostgreSQL password" -AsSecureString)).Password
```

JDBC адресът по подразбиране е `jdbc:postgresql://localhost:5432/sportspot`. Потребителят и паролата се подават отвън. За демонстрационна среда задайте `SPRING_PROFILES_ACTIVE=demo` и използвайте отделна база. Този профил добавя примерни обекти, спортове и акаунти. За заявка към съществуващия OpenWeatherMap адаптер задайте `WEATHER_API_KEY`.

## Компилация и стартиране

Изпълнете от основната директория на хранилището.

```powershell
.\gradlew.bat build
.\gradlew.bat bootRun
```

Под Linux или macOS задайте същите променливи чрез `export` и използвайте `sh ./gradlew build` и `sh ./gradlew bootRun`. При стартиране Flyway прилага миграциите, а Hibernate проверява схемата.

От втори терминал проверете приложението и връзката му с базата.

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

Очакваният статус е `UP`. При зададен `SERVER_PORT` използвайте същия порт и за проверката.

## Пакети

Пакетите са под `src/main/java/sportspot`.

| Пакет | Отговорност |
| --- | --- |
| `identity` | Потребители, роли и настройки на Spring Security |
| `catalog` | Спортове, спортни обекти и хранилища |
| `weather` | Метеорологичен API, интеграция и модели |
| `search` | Начален пакет за търсене и препоръки |
| `booking` | Начален пакет за резервации и календар |
| `events` | Начален пакет за събития и покани |
| `admin` | Начален пакет за сигнали и администрация |
| `config` | Обща конфигурация и начални данни за профила `demo` |

SQL миграциите са в `src/main/resources/db/migration`. Основната конфигурация е в `src/main/resources/application.properties`.

## Потребителски акаунти

| Метод и път | JSON заявка | Успешен отговор |
| --- | --- | --- |
| `POST /api/v1/auth/register` | `email`, `password`, `displayName` | `201` с `id`, `email`, `displayName` и роля `PLAYER` |
| `POST /api/v1/auth/login` | `email`, `password` | `200` с `accessToken`, `tokenType`, `expiresIn` в секунди и `account` с профила и ролята |

Паролата при регистрация трябва да има поне 8 символа и да заема до 72 байта в UTF-8. Имейлите се сравняват без разлика между главни и малки букви. Невалидна заявка връща `400`, зает имейл връща `409`, а грешен имейл или парола и деактивиран акаунт връщат `401`.

За защитени заявки подайте `Authorization: Bearer <accessToken>`. Токенът е валиден 15 минути. В споделена среда задайте `SPORTSPOT_AUTH_SIGNING_KEY` като Base64 стойност от поне 32 случайни байта и използвайте еднаква стойност за всички инстанции. По подразбиране приложението генерира ключ при стартиране и издадените токени изтичат при рестарт.
