# PHP Interview Coach

Офлайн Android-тренажёр собеседований на позицию **Senior PHP Full Stack Developer (Laravel + React)**: техника, английский для интервью и soft skills. Интерфейс на русском и английском.

План проекта: [docs/PLAN.md](docs/PLAN.md).

## Что уже есть (этапы 0–1)

- **167 вопросов** на двух языках в 9 темах: PHP, архитектура, Laravel, React/TypeScript, базы данных и Redis, API и безопасность, DevOps/тесты/system design, английский для интервью, поведенческие вопросы (STAR).
- Типы заданий:
  - открытый вопрос: эталонный ответ, ключевые пункты для самопроверки, поле для ответа на английском;
  - тест с вариантами;
  - «что выведет код?»;
  - «найди баг»: нужно нажать на строку с ошибкой.
- Интервальное повторение **FSRS-5**. Ежедневная сессия собирает вопросы к повторению и ограниченное число новых, перемешивая темы.
- Тренировка по отдельной теме.
- Прогресс: изучено и усвоено, точность, серия дней подряд, активность за 14 дней.
- Язык интерфейса (системный/EN/RU) и язык вопросов настраиваются отдельно. Кнопка «Перевод» во время сессии переключает язык вопроса.
- Подсветка синтаксиса PHP / TS / SQL / Dockerfile, светлая и тёмная темы.
- Полностью офлайн: в приложении нет разрешения `INTERNET`.

## Сборка

Нужны JDK 21 и Android SDK (platform `android-37.2`, build-tools 37).

```bash
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # тесты, валидация контента, UI smoke-тесты со скриншотами
python3 tools/verify_code_output.py   # сверяет ответы «что выведет код» с настоящими php/node
```

Release APK подписан debug-ключом и предназначен для личной установки: скачайте его из артефактов GitHub Actions (`php-interview-coach-apk`) и установите на телефон, разрешив установку из неизвестных источников.

Скриншоты, которые делают UI-тесты (Robolectric), сохраняются в `app/build/screenshots/`.

## Как добавлять вопросы

Вопросы лежат в `app/src/main/assets/content/*.json`, по одному файлу на тему. Каждому вопросу нужны поля `en` и `ru`. Если формат нарушен, тест `ContentValidationTest` упадёт в CI. Пример:

```json
{
  "id": "lar-042",
  "type": "card",
  "level": "senior",
  "prompt": { "en": "…", "ru": "…" },
  "answer": { "en": "…", "ru": "…" },
  "keyPoints": [{ "en": "…", "ru": "…" }]
}
```

Типы: `card`, `quiz` (`options`, `correct`), `code_output` (`code`, `lang`, `options`, `correct`), `find_bug` (`code`, `bugLines` — номера строк с 1). Для `quiz`, `code_output` и `find_bug` обязательно `explanation`.

## Структура кода

```
app/src/main/java/com/phptrainer/app/
  data/content    модель контента и загрузка JSON
  data/srs        алгоритм FSRS
  data/db         Room: состояние повторений и история ответов
  data/settings   DataStore: настройки
  data/           SessionPlanner (состав сессии), ProgressRepository
  ui/             экраны на Compose: home, topics, session, progress, settings
```
