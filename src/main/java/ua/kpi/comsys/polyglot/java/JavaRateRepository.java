package ua.kpi.comsys.polyglot.java;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public class JavaRateRepository {

    public static final String MODULE_CODE = "FX-RISK-25";

    private final Map<String, BigDecimal> exchangeRates;
    private final int minDelayMs;
    private final int maxDelayMs;

    public JavaRateRepository() {
        this(150, 250);
    }

    public JavaRateRepository(int minDelayMs, int maxDelayMs) {
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.exchangeRates = Map.of(
                "USD->UAH", new BigDecimal("41.50"),
                "EUR->UAH", new BigDecimal("45.20"),
                "GBP->UAH", new BigDecimal("52.80"),
                "EUR->USD", new BigDecimal("1.09"),
                "USD->EUR", new BigDecimal("0.92"),
                "UAH->USD", new BigDecimal("0.024")
        );
    }

    public @Nullable BigDecimal findExchangeRate(String from, String to) {
        Objects.requireNonNull(from, "Source currency cannot be null");
        Objects.requireNonNull(to, "Target currency cannot be null");

        if (maxDelayMs > 0) {
            int delay = (minDelayMs == maxDelayMs)
                    ? minDelayMs
                    : ThreadLocalRandom.current().nextInt(minDelayMs, maxDelayMs + 1);
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Repository lookup interrupted", e);
            }
        }

        if (from.equalsIgnoreCase(to)) {
            return BigDecimal.ONE;
        }

        String pairKey = from.toUpperCase() + "->" + to.toUpperCase();
        return exchangeRates.get(pairKey);
    }

    public RateFeePolicy getFeePolicy(String clientTier) {
        Objects.requireNonNull(clientTier, "Client tier cannot be null");
        return new RateFeePolicy(
                new BigDecimal("0.01"),
                "VIP".equalsIgnoreCase(clientTier)
        );
    }
}