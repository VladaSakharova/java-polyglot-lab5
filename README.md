# Лабораторна робота №5: Двосторонній бінарний та синтаксичний інтероп між мовами Java 25 LTS та Kotlin

## Опис проєкту
Мультимовний Gradle-модуль (`Java 25 LTS` + `Kotlin 2.3.0`), що реалізує мультивалютний банківський агрегатор та оцінку ризиків із двосторонньою бінарною сумісністю (ABI):
- **Java-шар (`ua.kpi.comsys.polyglot.java`):** незмінні моделі даних (`ConversionRequest`, `RateFeePolicy`) на базі Java `record` із компактними конструкторами валідації, контракт Null-Safety за стандартом **JSpecify** (`@NullMarked` на рівні пакета та `@Nullable` на методі пошуку курсу) та репозиторій `JavaRateRepository` з імітацією блокуючого I/O.
- **Kotlin-шар (`ua.kpi.comsys.polyglot.kotlin`):** Extension-функція `JavaRateRepository.formattedHeader()` та асинхронний процесор `CurrencyRiskProcessor`, що виконує паралельні корутини (`coroutineScope`, `async`, `awaitAll`) поверх диспатчера віртуальних потоків Java 25 (`Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`), безпечно обробляє `@Nullable` результати через оператор Елвіса `?:` та надає Java-friendly фасад (`@JvmOverloads`, `@Throws`, `@JvmStatic`, `CompletableFuture`).
- **Java-клієнт (`ua.kpi.comsys.java.HybridApp`):** демонструє ідіоматичний виклик Kotlin-коду та Extension-функції з Java 25.

## Розрахунок варіанта
- Мій номер у списку: `12`
- Формула з методички: $V = N \pmod 3 = 12 \pmod 3 = 0$
- Обраний варіант: **Варіант 0 (Мультивалютний банківський агрегатор та оцінка ризиків)**

## Інструкція із запуску тестів, додатка та перевірки байткоду
Запуск юніт-тестів (JUnit 5):
```bash
./gradlew test
```

Повна збірка проєкту:
```bash
./gradlew build
```

Запуск клієнтського додатка `HybridApp`:
```bash
./gradlew run
```

Верифікація версії байткоду Java 25 (`major version: 69`):
```bash
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep "major version"
```