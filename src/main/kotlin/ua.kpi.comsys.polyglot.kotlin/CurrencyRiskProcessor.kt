package ua.kpi.comsys.polyglot.kotlin

import java.io.Closeable
import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

class CurrencyRiskProcessor(
    private val repository: JavaRateRepository
) : Closeable {

    private val virtualExecutor = Executors.newVirtualThreadPerTaskExecutor()
    private val loomDispatcher = virtualExecutor.asCoroutineDispatcher()
    private val processorScope = CoroutineScope(SupervisorJob() + loomDispatcher)

    suspend fun processBatchConversions(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal,
        clientTier: String = "STANDARD"
    ): List<BigDecimal> = coroutineScope {
        require(fallbackRate > BigDecimal.ZERO) { "Fallback rate must be positive" }

        val feePolicy = repository.getFeePolicy(clientTier)
        val feeMultiplier = BigDecimal.ONE.add(feePolicy.feePercent())

        requests.map { req ->
            async(loomDispatcher) {
                // JSpecify @Nullable BigDecimal? -> обробка через оператор Елвіса ?:
                val exchangeRate: BigDecimal = repository.findExchangeRate(
                    req.sourceCurrency(),
                    req.targetCurrency()
                ) ?: fallbackRate

                val baseAmount = req.amount().multiply(exchangeRate)
                baseAmount.multiply(feeMultiplier)
            }
        }.awaitAll()
    }

    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun convertBatchAsync(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal = BigDecimal.ONE,
        clientTier: String = "STANDARD"
    ): CompletableFuture<List<BigDecimal>> {
        require(fallbackRate > BigDecimal.ZERO) { "Fallback rate must be positive" }
        return processorScope.future {
            processBatchConversions(requests, fallbackRate, clientTier)
        }
    }

    override fun close() {
        processorScope.cancel()
        loomDispatcher.close()
        virtualExecutor.shutdown()
    }

    companion object {
        @JvmStatic
        fun withDefaultRepository(): CurrencyRiskProcessor =
            CurrencyRiskProcessor(JavaRateRepository())
    }
}