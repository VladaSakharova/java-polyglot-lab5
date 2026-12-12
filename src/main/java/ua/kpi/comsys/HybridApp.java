package ua.kpi.comsys.java;

import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.RateRepositoryExtensionsKt;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class HybridApp {

    public static void main(String[] args) {
        System.out.println("=== Java 25 <-> Kotlin Polyglot Interop Application ===");

        // 1. Ініціалізація Java-репозиторію
        var repo = new JavaRateRepository();

        // 2. Виклик Kotlin Extension-функції через згенерований клас *Kt
        String badge = RateRepositoryExtensionsKt.formattedHeader(repo);
        System.out.println("Extension Result: " + badge);

        // 3. Ініціалізація Kotlin-сервісу з використанням Java-репозиторію
        try (var service = new CurrencyRiskProcessor(repo)) {
            var requests = List.of(
                    new ConversionRequest("USD", "UAH", new BigDecimal("100.00")),
                    new ConversionRequest("EUR", "USD", new BigDecimal("250.00")),
                    // Невідома валютна пара -> спрацює fallbackRate = BigDecimal.ONE за замовчуванням
                    new ConversionRequest("JPY", "UAH", new BigDecimal("500.00"))
            );

            // 4. Виклик асинхронного Kotlin-фасаду з дефолтними аргументами (@JvmOverloads)
            CompletableFuture<List<BigDecimal>> future = service.convertBatchAsync(requests);
            var result = future.join();

            System.out.println("Processed result: " + result);
        }
    }
}