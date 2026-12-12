package ua.kpi.comsys.polyglot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.RateRepositoryExtensionsKt;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class PolyglotInteropTest {

    @Test
    void conversionRequest_ValidationRules_EnforcedInCompactConstructor() {
        assertThrows(NullPointerException.class,
                () -> new ConversionRequest(null, "UAH", BigDecimal.TEN));
        assertThrows(NullPointerException.class,
                () -> new ConversionRequest("USD", null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "UAH", null));
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "UAH", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "UAH", new BigDecimal("-5.00")));
    }

    @Test
    void kotlinExtensionFunction_CalledStaticallyFromJava_ReturnsFormattedHeader() {
        var repo = new JavaRateRepository(0, 0);
        String header = RateRepositoryExtensionsKt.formattedHeader(repo);
        assertEquals("[PROVIDER: FX-RISK-25]", header);
    }

    @Test
    void currencyRiskProcessor_KnownAndNullRates_HandledWithElvisFallback() {
        var fastRepo = new JavaRateRepository(0, 0);
        try (var processor = new CurrencyRiskProcessor(fastRepo)) {
            var requests = List.of(
                    // Відомий курс: 100 * 41.50 * 1.01 = 4191.5000
                    new ConversionRequest("USD", "UAH", new BigDecimal("100.00")),
                    // Невідомий курс (репозиторій повертає @Nullable null): 200 * 2.50 * 1.01 = 505.0000
                    new ConversionRequest("CHF", "UAH", new BigDecimal("200.00"))
            );

            List<BigDecimal> results = processor
                    .convertBatchAsync(requests, new BigDecimal("2.50"), "VIP")
                    .join();

            assertEquals(2, results.size());
            assertEquals(0, new BigDecimal("4191.50").compareTo(results.get(0)));
            assertEquals(0, new BigDecimal("505.00").compareTo(results.get(1)));
        }
    }

    @Test
    void currencyRiskProcessor_JvmOverloadsAndInvalidFallback_WorkIdiomaticallyInJava() {
        var fastRepo = new JavaRateRepository(0, 0);
        try (var processor = new CurrencyRiskProcessor(fastRepo)) {
            var requests = List.of(new ConversionRequest("JPY", "UAH", new BigDecimal("100.00")));

            // Виклик перевантаженого методу лише з 1 аргументом (@JvmOverloads)
            List<BigDecimal> defaultOverloadResult = processor.convertBatchAsync(requests).join();
            assertEquals(0, new BigDecimal("101.00").compareTo(defaultOverloadResult.getFirst()));

            // Перевірка @Throws(IllegalArgumentException::class) при некоректному fallbackRate
            assertThrows(IllegalArgumentException.class,
                    () -> processor.convertBatchAsync(requests, BigDecimal.ZERO));

            // Перевірка @JvmStatic фабричного методу без звернення до .Companion
            try (var defaultProcessor = CurrencyRiskProcessor.withDefaultRepository()) {
                assertNotNull(defaultProcessor);
            }
        }
    }

    @Test
    @Timeout(value = 2, unit = TimeUnit.SECONDS)
    void currencyRiskProcessor_ExecutesBatchConcurrentlyOverVirtualThreads()
            throws ExecutionException, InterruptedException {
        // 10 запитів по 200 мс кожен мають виконатися паралельно (~200-400 мс), а не послідовно (2000+ мс)
        var delayedRepo = new JavaRateRepository(200, 200);
        try (var processor = new CurrencyRiskProcessor(delayedRepo)) {
            var requests = List.of(
                    new ConversionRequest("USD", "UAH", BigDecimal.TEN),
                    new ConversionRequest("EUR", "UAH", BigDecimal.TEN),
                    new ConversionRequest("GBP", "UAH", BigDecimal.TEN),
                    new ConversionRequest("EUR", "USD", BigDecimal.TEN),
                    new ConversionRequest("USD", "EUR", BigDecimal.TEN),
                    new ConversionRequest("UAH", "USD", BigDecimal.TEN),
                    new ConversionRequest("USD", "UAH", BigDecimal.TEN),
                    new ConversionRequest("EUR", "UAH", BigDecimal.TEN),
                    new ConversionRequest("GBP", "UAH", BigDecimal.TEN),
                    new ConversionRequest("EUR", "USD", BigDecimal.TEN)
            );

            long start = System.nanoTime();
            List<BigDecimal> results = processor.convertBatchAsync(requests).get();
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            assertEquals(10, results.size());
            assertTrue(elapsedMs < 800, "Expected concurrent execution under 800ms, took: " + elapsedMs + "ms");
        }
    }
}